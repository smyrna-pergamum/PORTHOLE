package com.davidsakbulut.porthole.transport

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.SystemClock
import com.davidsakbulut.porthole.model.DisplayInfo
import com.davidsakbulut.porthole.model.InputEvent
import com.davidsakbulut.porthole.model.Notice
import com.davidsakbulut.porthole.model.NowPlaying
import com.davidsakbulut.porthole.model.PcStatus
import com.davidsakbulut.porthole.model.ServerMessage
import com.davidsakbulut.porthole.model.SystemSnapshot
import com.davidsakbulut.porthole.model.toDisplayInfo
import com.davidsakbulut.porthole.model.toNotice
import com.davidsakbulut.porthole.model.toNowPlaying
import com.davidsakbulut.porthole.model.toSnapshot
import com.davidsakbulut.porthole.model.toStatus
import com.davidsakbulut.porthole.pairing.Pairing
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

sealed class ConnState {
    data object Unpaired : ConnState()
    data object Idle : ConnState()
    data class Connecting(val pairing: Pairing) : ConnState()
    data class Connected(val pairing: Pairing, val handshakeMs: Long) : ConnState()
    data class Failed(val pairing: Pairing, val reason: String, val unauthorized: Boolean) : ConnState()
}

private val json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }

/** Owns the single WebSocket link to the PC agent and exposes its data as flows. */
class ConnectionManager(private val bluetooth: BluetoothBridge) {
    private val transport = WsTransport()

    private val _state = MutableStateFlow<ConnState>(ConnState.Unpaired)
    val state: StateFlow<ConnState> = _state.asStateFlow()

    private val _snapshots = MutableStateFlow<SystemSnapshot?>(null)
    val snapshots: StateFlow<SystemSnapshot?> = _snapshots.asStateFlow()

    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying.asStateFlow()

    private val _status = MutableStateFlow<PcStatus?>(null)
    val status: StateFlow<PcStatus?> = _status.asStateFlow()

    private val _display = MutableStateFlow<DisplayInfo?>(null)
    val display: StateFlow<DisplayInfo?> = _display.asStateFlow()

    private val _frame = MutableStateFlow<Bitmap?>(null)
    val frame: StateFlow<Bitmap?> = _frame.asStateFlow()

    // 0x02 = camera JPEG from phone (sent to PC)
    // 0x03 = speaker PCM from PC (play on phone)
    // 0x04 = mic PCM from phone (sent to PC)
    private val _speakerPcm = MutableSharedFlow<ByteArray>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val speakerPcm: SharedFlow<ByteArray> = _speakerPcm

    private val _notices = MutableSharedFlow<Notice>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val notices: SharedFlow<Notice> = _notices

    fun connect(pairing: Pairing) {
        val started = SystemClock.elapsedRealtime()
        _state.value = ConnState.Connecting(pairing)
        val device = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        val bridgePort = if (pairing.isBluetooth) {
            runCatching { bluetooth.start(pairing.host) }.getOrElse { e ->
                _state.value = ConnState.Failed(pairing, e.message ?: "Bluetooth başlatılamadı", unauthorized = false)
                return
            }
        } else {
            bluetooth.stop()
            null
        }
        transport.connect(pairing.socketUrl(device, bridgePort), object : WsTransport.Listener {
            override fun onOpen() {
                _state.value = ConnState.Connected(pairing, SystemClock.elapsedRealtime() - started)
            }

            override fun onMessage(text: String) = handleMessage(text)

            override fun onBinary(bytes: ByteArray) {
                if (bytes.isEmpty()) return
                when (bytes[0]) {
                    0x01.toByte() -> BitmapFactory.decodeByteArray(bytes, 1, bytes.size - 1)?.let { _frame.value = it }
                    0x03.toByte() -> _speakerPcm.tryEmit(bytes.copyOfRange(1, bytes.size))
                    // 0x02 camera / 0x04 mic are phone→PC, should not arrive here
                }
            }

            override fun onClosed(error: String?, httpCode: Int?) {
                clearSession()
                val unauthorized = httpCode == 401
                _state.value = ConnState.Failed(pairing, failureReason(pairing, error, unauthorized), unauthorized)
            }
        })
    }

    private fun failureReason(p: Pairing, error: String?, unauthorized: Boolean): String = when {
        unauthorized -> "Eşleşme geçersiz — PC'deki QR kodu yeniden okutun"
        p.isBluetooth -> bluetooth.lastError ?: "Bluetooth bağlantısı koptu"
        p.isUsb -> "USB bağlantısı yok — PC ajanında USB'yi seçin ve kabloyu kontrol edin"
        error == null -> "${p.name} bağlantıyı kapattı"
        else -> "${p.name} erişilemiyor ($error)"
    }

    private fun handleMessage(raw: String) {
        val msg = runCatching { json.decodeFromString<ServerMessage>(raw) }.getOrNull() ?: return
        when (msg.msg_type) {
            "snapshot" -> _snapshots.value = msg.toSnapshot()
            "now_playing" -> _nowPlaying.value = msg.toNowPlaying()
            "status" -> _status.value = msg.toStatus()
            "notice" -> _notices.tryEmit(msg.toNotice())
            "display_info" -> {
                _display.value = msg.toDisplayInfo()
                if (!msg.active) _frame.value = null
            }
        }
    }

    fun send(event: InputEvent): Boolean =
        _state.value is ConnState.Connected && transport.send(json.encodeToString(InputEvent.serializer(), event))

    fun sendBinary(prefix: Byte, data: ByteArray): Boolean =
        _state.value is ConnState.Connected && transport.sendBinary(prefix, data)

    private fun clearSession() {
        _snapshots.value = null
        _nowPlaying.value = null
        _status.value = null
        _display.value = null
        _frame.value = null
    }

    fun disconnect(unpaired: Boolean = false) {
        transport.close()
        bluetooth.stop()
        clearSession()
        _state.value = if (unpaired) ConnState.Unpaired else ConnState.Idle
    }
}
