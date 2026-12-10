package com.davidsakbulut.porthole.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.davidsakbulut.porthole.data.GithubCi
import com.davidsakbulut.porthole.data.WorkflowStatus
import com.davidsakbulut.porthole.model.InputEvent
import com.davidsakbulut.porthole.transport.ConnState
import com.davidsakbulut.porthole.transport.ConnectionManager
import com.davidsakbulut.porthole.transport.DiscoveredHost
import com.davidsakbulut.porthole.transport.NsdDiscovery
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DisplayMode { EXTEND, MIRROR }
enum class Codec(val label: String) { H264("H.264"), H265("H.265"), AV1("AV1") }

data class DisplayPrefs(
    val mode: DisplayMode = DisplayMode.EXTEND,
    val codec: Codec = Codec.H265,
    val penMode: Boolean = true,
)

data class DeckPrefs(
    val micMuted: Boolean = false,
    val masterVolume: Int = 50,
    val appVolumes: Map<String, Int> = mapOf("Browser" to 80, "Discord" to 95, "Spotify" to 45),
)

data class AutomationPrefs(val mqtt: Boolean = true, val homeAssistant: Boolean = true)

sealed class CiState {
    data object Loading : CiState()
    data class Loaded(val runs: List<WorkflowStatus>) : CiState()
    data class Error(val message: String) : CiState()
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val connection = ConnectionManager()
    private val discovery = NsdDiscovery(app)
    private val ci = GithubCi()

    val connState: StateFlow<ConnState> = connection.state
    val snapshot = connection.snapshots
    val nowPlaying = connection.nowPlaying
    val discoveredHosts: StateFlow<List<DiscoveredHost>> = discovery.hosts
    val scanning: StateFlow<Boolean> = discovery.scanning

    private val _cpuHistory = MutableStateFlow<List<Float>>(emptyList())
    val cpuHistory: StateFlow<List<Float>> = _cpuHistory.asStateFlow()

    private val _memHistory = MutableStateFlow<List<Float>>(emptyList())
    val memHistory: StateFlow<List<Float>> = _memHistory.asStateFlow()

    private val _display = MutableStateFlow(DisplayPrefs())
    val display: StateFlow<DisplayPrefs> = _display.asStateFlow()

    private val _deck = MutableStateFlow(DeckPrefs())
    val deck: StateFlow<DeckPrefs> = _deck.asStateFlow()

    private val _automation = MutableStateFlow(AutomationPrefs())
    val automation: StateFlow<AutomationPrefs> = _automation.asStateFlow()

    private val _ci = MutableStateFlow<CiState>(CiState.Loading)
    val ciState: StateFlow<CiState> = _ci.asStateFlow()

    private val _lastWifiHost = MutableStateFlow<String?>(null)
    val lastWifiHost: StateFlow<String?> = _lastWifiHost.asStateFlow()

    private val toasts = Channel<String>(Channel.BUFFERED)
    val toastFlow: Flow<String> = toasts.receiveAsFlow()

    init {
        viewModelScope.launch {
            connection.snapshots.filterNotNull().collect { snap ->
                val memPct = if (snap.mem_total_mb > 0) snap.mem_used_mb * 100f / snap.mem_total_mb else 0f
                _cpuHistory.update { (it + snap.cpu_usage).takeLast(HISTORY) }
                _memHistory.update { (it + memPct).takeLast(HISTORY) }
            }
        }
        refreshCi()
        connectUsb()
    }

    // ── Connection ──────────────────────────────────────────────────────────
    fun connectUsb() = connection.connectUsb()

    fun connectWifi(host: String) {
        if (host.isBlank()) return toast("Önce bir IP adresi girin")
        _lastWifiHost.value = host.trim()
        connection.connectWifi(host)
    }

    fun disconnect() = connection.disconnect()

    fun startDiscovery() = discovery.start()
    fun stopDiscovery() = discovery.stop()

    /** Sends an event; returns false (and tells the user) when there is no link. */
    fun send(event: InputEvent): Boolean {
        val sent = connState.value is ConnState.Connected && connection.send(event)
        if (!sent) notConnectedToast()
        return sent
    }

    private var lastOfflineToast = 0L

    /** Rate-limited so a trackpad drag doesn't flood the toast queue. */
    private fun notConnectedToast() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastOfflineToast < 2500) return
        lastOfflineToast = now
        toast("Masaüstü ajanına bağlı değil")
    }

    fun action(id: String, action: String, confirmation: String) {
        if (send(InputEvent.ButtonPress(id, action))) toast(confirmation)
    }

    fun typeText(text: String) {
        if (text.isEmpty()) return
        if (send(InputEvent.TypeText(text))) toast("Metin gönderildi (${text.length} karakter)")
    }

    // ── Local UI preferences ────────────────────────────────────────────────
    fun setDisplayMode(mode: DisplayMode) = _display.update { it.copy(mode = mode) }
    fun setCodec(codec: Codec) = _display.update { it.copy(codec = codec) }
    fun togglePen() = _display.update { it.copy(penMode = !it.penMode) }

    fun toggleMic() {
        val muted = !_deck.value.micMuted
        _deck.update { it.copy(micMuted = muted) }
        action("mic", "mic_toggle", if (muted) "Mikrofon kapatıldı" else "Mikrofon açıldı")
    }

    /** Master volume is driven by Windows volume keys (2 % per step). */
    fun setMasterVolume(target: Int) {
        val current = _deck.value.masterVolume
        val steps = (target - current) / 2
        if (steps == 0) return
        _deck.update { it.copy(masterVolume = current + steps * 2) }
        val key = if (steps > 0) "vol_up" else "vol_down"
        repeat(kotlin.math.abs(steps)) { connection.send(InputEvent.KeyPress(key)) }
    }

    fun setAppVolume(app: String, value: Int) =
        _deck.update { it.copy(appVolumes = it.appVolumes + (app to value)) }

    fun toggleMqtt() = _automation.update { it.copy(mqtt = !it.mqtt) }
        .also { toast(if (_automation.value.mqtt) "MQTT köprüsü açık" else "MQTT köprüsü kapalı") }

    fun toggleHomeAssistant() = _automation.update { it.copy(homeAssistant = !it.homeAssistant) }
        .also { toast(if (_automation.value.homeAssistant) "Home Assistant senkronu açık" else "Home Assistant senkronu kapalı") }

    fun refreshCi() {
        _ci.value = CiState.Loading
        viewModelScope.launch {
            _ci.value = ci.latest().fold(
                onSuccess = { CiState.Loaded(it) },
                onFailure = { CiState.Error(it.message ?: "Ağ hatası") },
            )
        }
    }

    fun toast(message: String) {
        toasts.trySend(message)
    }

    override fun onCleared() {
        super.onCleared()
        discovery.stop()
        connection.disconnect()
    }

    private companion object {
        const val HISTORY = 30
    }
}
