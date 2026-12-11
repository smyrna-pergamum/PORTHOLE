package com.davidsakbulut.porthole.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.davidsakbulut.porthole.audio.MicRecorder
import com.davidsakbulut.porthole.audio.SpeakerPlayer
import com.davidsakbulut.porthole.camera.CameraController
import com.davidsakbulut.porthole.data.Settings
import com.davidsakbulut.porthole.data.SettingsStore
import com.davidsakbulut.porthole.model.InputEvent
import com.davidsakbulut.porthole.model.Notice
import com.davidsakbulut.porthole.pairing.Pairing
import com.davidsakbulut.porthole.transport.BluetoothBridge
import com.davidsakbulut.porthole.transport.ConnState
import com.davidsakbulut.porthole.transport.ConnectionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Projection modes, in the order of the Windows Win+P panel. */
enum class ProjectionMode(val wire: String, val title: String, val detail: String) {
    PC_ONLY("pc_only", "Yalnızca PC ekranı", "Telefon PC ekranını gösterir, ikinci ekran kapanır"),
    DUPLICATE("duplicate", "Çoğalt", "Tüm ekranlar aynı görüntüyü gösterir"),
    EXTEND("extend", "Genişlet", "Telefon masaüstünün devamı olur"),
    SECOND_ONLY("second_only", "Yalnızca ikinci ekran", "PC ekranı kapanır, görüntü ikinci ekranda"),
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val connection = ConnectionManager(BluetoothBridge(app))

    /** Emits when Bluetooth needs the runtime permission before connecting. */
    private val _permissionRequests = Channel<Unit>(Channel.CONFLATED)
    val permissionRequests: Flow<Unit> = _permissionRequests.receiveAsFlow()

    val connState: StateFlow<ConnState> = connection.state
    val snapshot = connection.snapshots
    val nowPlaying = connection.nowPlaying
    val pcStatus = connection.status
    val displayInfo = connection.display
    val frame = connection.frame

    private val _pairing = MutableStateFlow(store.loadPairing())
    val pairing: StateFlow<Pairing?> = _pairing.asStateFlow()

    private val _settings = MutableStateFlow(store.loadSettings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private val _projection = MutableStateFlow(ProjectionMode.EXTEND)
    val projection: StateFlow<ProjectionMode> = _projection.asStateFlow()

    private val _cpuHistory = MutableStateFlow<List<Float>>(emptyList())
    val cpuHistory: StateFlow<List<Float>> = _cpuHistory.asStateFlow()

    private val _memHistory = MutableStateFlow<List<Float>>(emptyList())
    val memHistory: StateFlow<List<Float>> = _memHistory.asStateFlow()

    private val toasts = Channel<Notice>(Channel.BUFFERED)
    val toastFlow: Flow<Notice> = toasts.receiveAsFlow()

    private var reconnectJob: Job? = null
    private var userDisconnected = false

    init {
        viewModelScope.launch {
            connection.snapshots.filterNotNull().collect { snap ->
                val memPct = if (snap.mem_total_mb > 0) snap.mem_used_mb * 100f / snap.mem_total_mb else 0f
                _cpuHistory.update { (it + snap.cpu_usage).takeLast(HISTORY) }
                _memHistory.update { (it + memPct).takeLast(HISTORY) }
            }
        }
        viewModelScope.launch { connection.notices.collect { toasts.trySend(it) } }
        viewModelScope.launch { connection.state.collect(::onStateChange) }
        _pairing.value?.let(::connectTo)
    }

    // ── Pairing & connection ────────────────────────────────────────────────

    /** Called with the text of a scanned QR code or a `porthole://pair` link. */
    fun pairFromQr(raw: String): Boolean {
        val p = Pairing.parse(raw) ?: run {
            toast("Bu bir PORTHOLE QR kodu değil", ok = false)
            return false
        }
        store.savePairing(p)
        _pairing.value = p
        userDisconnected = false
        connectTo(p)
        toast("${p.name} ile eşleşiliyor (${p.transportLabel})…")
        return true
    }

    fun reconnect() {
        val p = _pairing.value ?: return toast("Önce PC'deki QR kodu okutun", ok = false)
        userDisconnected = false
        connectTo(p)
    }

    private fun connectTo(p: Pairing) {
        if (p.isBluetooth && !hasBluetoothPermission()) {
            _permissionRequests.trySend(Unit)
            return
        }
        connection.connect(p)
    }

    private fun hasBluetoothPermission(): Boolean =
        android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S ||
            androidx.core.content.ContextCompat.checkSelfPermission(
                getApplication(), android.Manifest.permission.BLUETOOTH_CONNECT,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** Called by the activity once the user answered the Bluetooth permission prompt. */
    fun onBluetoothPermission(granted: Boolean) {
        if (granted) reconnect() else toast("Bluetooth izni olmadan bağlanılamaz", ok = false)
    }

    fun disconnect() {
        userDisconnected = true
        reconnectJob?.cancel()
        connection.disconnect()
    }

    fun forgetPairing() {
        userDisconnected = true
        reconnectJob?.cancel()
        store.clearPairing()
        _pairing.value = null
        connection.disconnect(unpaired = true)
        toast("Eşleşme silindi")
    }

    private fun onStateChange(state: ConnState) {
        when (state) {
            is ConnState.Connected -> {
                reconnectJob?.cancel()
                retries = 0
            }
            is ConnState.Failed -> scheduleReconnect(state)
            else -> Unit
        }
    }

    private var retries = 0

    /** Back-off retry (2 s → 30 s) unless the token was rejected or the user hung up. */
    private fun scheduleReconnect(state: ConnState.Failed) {
        if (state.unauthorized || userDisconnected || !_settings.value.autoReconnect) return
        reconnectJob?.cancel()
        reconnectJob = viewModelScope.launch {
            delay((2000L shl retries.coerceAtMost(4)).coerceAtMost(30_000L))
            retries++
            if (!userDisconnected) connectTo(state.pairing)
        }
    }

    // ── Sending ─────────────────────────────────────────────────────────────

    /** Sends an event; returns false (and tells the user) when there is no link. */
    fun send(event: InputEvent): Boolean {
        val sent = connection.send(event)
        if (!sent) notConnectedToast()
        return sent
    }

    private var lastOfflineToast = 0L

    /** Rate-limited so a trackpad drag doesn't flood the toast queue. */
    private fun notConnectedToast() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastOfflineToast < 2500) return
        lastOfflineToast = now
        toast("PC'ye bağlı değil", ok = false)
    }

    fun button(action: String) = send(InputEvent.ButtonPress(action))

    fun typeText(text: String) {
        if (text.isNotEmpty() && send(InputEvent.TypeText(text))) toast("Metin gönderildi (${text.length} karakter)")
    }

    fun killProcess(pid: Int) = send(InputEvent.KillProcess(pid))
    fun setVolume(level: Int) = send(InputEvent.SetVolume(level.toFloat()))
    fun setBrightness(level: Int) = send(InputEvent.SetBrightness(level.toFloat()))
    fun requestStatus() = connection.send(InputEvent.RequestStatus)

    // ── Camera ──────────────────────────────────────────────────────────────

    private val cameraController = CameraController(app)
    private val micRecorder = MicRecorder()
    private val speakerPlayer = SpeakerPlayer()
    private var cameraJob: Job? = null
    private var micJob: Job? = null

    private val _cameraStreaming = MutableStateFlow(false)
    val cameraStreaming: StateFlow<Boolean> = _cameraStreaming.asStateFlow()

    fun startCamera(lifecycleOwner: LifecycleOwner) {
        if (_cameraStreaming.value) return
        send(InputEvent.CameraStart)
        cameraController.start(lifecycleOwner, viewModelScope)
        cameraJob = viewModelScope.launch {
            cameraController.frames.collect { jpeg ->
                connection.sendBinary(0x02, jpeg)
            }
        }
        speakerPlayer.start()
        viewModelScope.launch {
            connection.speakerPcm.collect { pcm -> speakerPlayer.write(pcm) }
        }
        _cameraStreaming.value = true
    }

    fun stopCamera() {
        if (!_cameraStreaming.value) return
        send(InputEvent.CameraStop)
        cameraJob?.cancel(); cameraJob = null
        cameraController.stop()
        speakerPlayer.stop()
        _cameraStreaming.value = false
    }

    fun startMic() {
        send(InputEvent.MicStart)
        micJob = viewModelScope.launch {
            micRecorder.start(this)
            micRecorder.frames.collect { pcm -> connection.sendBinary(0x04, pcm) }
        }
    }

    fun stopMic() {
        send(InputEvent.MicStop)
        micJob?.cancel(); micJob = null
        micRecorder.stop()
    }

    // ── Display ─────────────────────────────────────────────────────────────

    fun setProjection(mode: ProjectionMode) {
        _projection.value = mode
        if (displayInfo.value?.active == true) startDisplay()
    }

    fun startDisplay() = send(InputEvent.DisplayStart(_projection.value.wire))
    fun stopDisplay() = send(InputEvent.DisplayStop)

    // ── Settings ────────────────────────────────────────────────────────────

    fun updateSettings(change: (Settings) -> Settings) {
        val next = change(_settings.value)
        _settings.value = next
        store.saveSettings(next)
    }

    fun toast(message: String, ok: Boolean = true) {
        toasts.trySend(Notice(ok, message))
    }

    override fun onCleared() {
        super.onCleared()
        connection.disconnect()
    }

    private companion object {
        const val HISTORY = 30
    }
}
