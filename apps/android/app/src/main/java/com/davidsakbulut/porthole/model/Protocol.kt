package com.davidsakbulut.porthole.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ── PC → phone ───────────────────────────────────────────────────────────────

@Serializable
data class ProcessInfo(
    val pid: Int = 0,
    val name: String = "",
    val cpu: Float = 0f,
    val mem_mb: Long = 0,
)

@Serializable
data class SystemSnapshot(
    val cpu_usage: Float = 0f,
    val cpu_per_core: List<Float> = emptyList(),
    val mem_used_mb: Long = 0,
    val mem_total_mb: Long = 0,
    val swap_used_mb: Long = 0,
    val swap_total_mb: Long = 0,
    val uptime_secs: Long = 0,
    val disk_read_kb: Long = 0,
    val disk_write_kb: Long = 0,
    val disk_used_gb: Double = 0.0,
    val disk_total_gb: Double = 0.0,
    val net_rx_kb: Long = 0,
    val net_tx_kb: Long = 0,
    val processes: List<ProcessInfo> = emptyList(),
)

data class NowPlaying(
    val title: String = "",
    val artist: String = "",
    val is_playing: Boolean = false,
    val has_media: Boolean = false,
)

/** Audio / brightness state of the PC. Null fields could not be read. */
data class PcStatus(
    val volume: Int? = null,
    val muted: Boolean? = null,
    val brightness: Int? = null,
    val monitors: Int = 0,
    val host: String = "",
)

data class DisplayInfo(val active: Boolean, val mode: String, val width: Int, val height: Int)

data class Notice(val ok: Boolean, val text: String)

/**
 * Every JSON message from the agent, flattened; [msg_type] says which fields apply:
 * `snapshot`, `now_playing`, `status`, `notice`, `display_info`,
 * `camera_control`, `mic_control`.
 */
@Serializable
data class ServerMessage(
    val msg_type: String = "",
    // snapshot
    val cpu_usage: Float = 0f,
    val cpu_per_core: List<Float> = emptyList(),
    val mem_used_mb: Long = 0,
    val mem_total_mb: Long = 0,
    val swap_used_mb: Long = 0,
    val swap_total_mb: Long = 0,
    val uptime_secs: Long = 0,
    val disk_read_kb: Long = 0,
    val disk_write_kb: Long = 0,
    val disk_used_gb: Double = 0.0,
    val disk_total_gb: Double = 0.0,
    val net_rx_kb: Long = 0,
    val net_tx_kb: Long = 0,
    val processes: List<ProcessInfo> = emptyList(),
    // now_playing
    val title: String = "",
    val artist: String = "",
    val is_playing: Boolean = false,
    val has_media: Boolean = false,
    // status
    val volume: Int? = null,
    val muted: Boolean? = null,
    val brightness: Int? = null,
    val monitors: Int = 0,
    val host: String = "",
    // notice
    val ok: Boolean = false,
    val text: String = "",
    // display_info
    val active: Boolean = false,
    val mode: String = "",
    val width: Int = 0,
    val height: Int = 0,
    // camera_control / mic_control
    val action: String = "",
    val facing: String? = null,
)

/** A camera or microphone command sent from the PC agent. */
sealed class RemoteCommand {
    /** [action]: start · stop · switch; [facing]: front · back. */
    data class Camera(val action: String, val facing: String?) : RemoteCommand()
    /** [action]: start · stop */
    data class Mic(val action: String) : RemoteCommand()
}

fun ServerMessage.toSnapshot() = SystemSnapshot(
    cpu_usage = cpu_usage, cpu_per_core = cpu_per_core,
    mem_used_mb = mem_used_mb, mem_total_mb = mem_total_mb,
    swap_used_mb = swap_used_mb, swap_total_mb = swap_total_mb,
    uptime_secs = uptime_secs,
    disk_read_kb = disk_read_kb, disk_write_kb = disk_write_kb,
    disk_used_gb = disk_used_gb, disk_total_gb = disk_total_gb,
    net_rx_kb = net_rx_kb, net_tx_kb = net_tx_kb,
    processes = processes,
)

fun ServerMessage.toNowPlaying() = NowPlaying(title, artist, is_playing, has_media)
fun ServerMessage.toStatus() = PcStatus(volume, muted, brightness, monitors, host)
fun ServerMessage.toNotice() = Notice(ok, text)
fun ServerMessage.toDisplayInfo() = DisplayInfo(active, mode, width, height)

// ── Phone → PC (the agent reads the `type` field) ───────────────────────────

@Serializable
sealed class InputEvent {
    @Serializable @SerialName("mouse_move")
    data class MouseMove(val x: Float, val y: Float) : InputEvent()

    @Serializable @SerialName("mouse_click")
    data class MouseClick(val button: String = "left", val double_click: Boolean = false) : InputEvent()

    @Serializable @SerialName("mouse_scroll")
    data class MouseScroll(val delta_x: Float, val delta_y: Float) : InputEvent()

    @Serializable @SerialName("key_press")
    data class KeyPress(val key: String) : InputEvent()

    /** Windows virtual-key codes pressed together, e.g. [Shift, A]. */
    @Serializable @SerialName("key_combo")
    data class KeyCombo(val vks: List<Int>) : InputEvent()

    @Serializable @SerialName("type_text")
    data class TypeText(val text: String) : InputEvent()

    @Serializable @SerialName("button_press")
    data class ButtonPress(val action: String) : InputEvent()

    /** Touch on the streamed screen; [x], [y] are 0..1 of the frame. */
    @Serializable @SerialName("pointer_abs")
    data class PointerAbs(val x: Float, val y: Float, val action: String) : InputEvent()

    @Serializable @SerialName("kill_process")
    data class KillProcess(val pid: Int) : InputEvent()

    @Serializable @SerialName("set_volume")
    data class SetVolume(val level: Float) : InputEvent()

    @Serializable @SerialName("set_brightness")
    data class SetBrightness(val level: Float) : InputEvent()

    /** [mode]: pc_only · duplicate · extend · second_only */
    @Serializable @SerialName("display_start")
    data class DisplayStart(val mode: String) : InputEvent()

    @Serializable @SerialName("display_stop")
    data object DisplayStop : InputEvent()

    @Serializable @SerialName("request_status")
    data object RequestStatus : InputEvent()

    /** Tells the PC whether the camera streams and which lens it uses. */
    @Serializable @SerialName("camera_state")
    data class CameraState(val active: Boolean, val facing: String) : InputEvent()

    /** Tells the PC whether the microphone streams. */
    @Serializable @SerialName("mic_state")
    data class MicState(val active: Boolean) : InputEvent()
}
