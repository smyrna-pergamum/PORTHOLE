package com.davidsakbulut.porthole.transport

import android.os.SystemClock
import com.davidsakbulut.porthole.model.InputEvent
import com.davidsakbulut.porthole.model.NowPlaying
import com.davidsakbulut.porthole.model.ServerMessage
import com.davidsakbulut.porthole.model.SystemSnapshot
import com.davidsakbulut.porthole.model.toNowPlaying
import com.davidsakbulut.porthole.model.toSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

enum class TransportKind(val label: String) { USB("USB"), WIFI("WI-FI"), BLUETOOTH("BT HID") }

sealed class ConnState {
    data object Idle : ConnState()
    data class Connecting(val via: TransportKind, val host: String) : ConnState()
    data class Connected(val via: TransportKind, val host: String, val handshakeMs: Long) : ConnState()
    data class Failed(val via: TransportKind, val reason: String) : ConnState()
}

const val AGENT_PORT = 7437

private val json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }

/** Owns the single WebSocket link to the desktop agent and exposes its data as flows. */
class ConnectionManager {
    private val transport = WsTransport()

    private val _state = MutableStateFlow<ConnState>(ConnState.Idle)
    val state: StateFlow<ConnState> = _state.asStateFlow()

    private val _snapshots = MutableStateFlow<SystemSnapshot?>(null)
    val snapshots: StateFlow<SystemSnapshot?> = _snapshots.asStateFlow()

    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying.asStateFlow()

    /** USB uses `adb reverse tcp:7437 tcp:7437`, so the agent appears on localhost. */
    fun connectUsb() = connect(TransportKind.USB, "127.0.0.1")

    fun connectWifi(host: String) = connect(TransportKind.WIFI, host.trim())

    private fun connect(kind: TransportKind, host: String) {
        val authority = if (host.contains(':')) host else "$host:$AGENT_PORT"
        val started = SystemClock.elapsedRealtime()
        _state.value = ConnState.Connecting(kind, host)
        transport.connect("ws://$authority/ws", object : WsTransport.Listener {
            override fun onOpen() {
                _state.value = ConnState.Connected(kind, host, SystemClock.elapsedRealtime() - started)
            }

            override fun onMessage(text: String) = handleMessage(text)

            override fun onClosed(error: String?) {
                _snapshots.value = null
                _nowPlaying.value = null
                _state.value = ConnState.Failed(kind, failureReason(kind, host, error))
            }
        })
    }

    private fun failureReason(kind: TransportKind, host: String, error: String?): String = when {
        kind == TransportKind.USB -> "USB bağlantısı yok — PC'de: adb reverse tcp:$AGENT_PORT tcp:$AGENT_PORT"
        error == null -> "$host bağlantıyı kapattı"
        else -> "$host erişilemiyor ($error)"
    }

    private fun handleMessage(raw: String) {
        val msg = runCatching { json.decodeFromString<ServerMessage>(raw) }.getOrNull() ?: return
        when (msg.msg_type) {
            "snapshot" -> _snapshots.value = msg.toSnapshot()
            "now_playing" -> _nowPlaying.value = msg.toNowPlaying()
        }
    }

    fun send(event: InputEvent): Boolean =
        transport.send(json.encodeToString(InputEvent.serializer(), event))

    fun disconnect() {
        transport.close()
        _state.value = ConnState.Idle
        _snapshots.value = null
        _nowPlaying.value = null
    }
}
