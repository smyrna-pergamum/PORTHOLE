package com.januam.companion.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ── Server → Android ─────────────────────────────────────────────────────────

@Serializable
data class ProcessInfo(
    val pid: Int = 0,
    val name: String = "",
    val cpu: Float = 0f,
    val mem_mb: Long = 0,
)

@Serializable
data class SystemSnapshot(
    val type: String = "snapshot",
    val cpu_usage: Float = 0f,
    val cpu_per_core: List<Float> = emptyList(),
    val mem_used_mb: Long = 0,
    val mem_total_mb: Long = 0,
    val swap_used_mb: Long = 0,
    val swap_total_mb: Long = 0,
    val uptime_secs: Long = 0,
    // Disk
    val disk_read_kb: Long = 0,
    val disk_write_kb: Long = 0,
    val disk_used_gb: Double = 0.0,
    val disk_total_gb: Double = 0.0,
    // Network
    val net_rx_kb: Long = 0,
    val net_tx_kb: Long = 0,
    // Top processes
    val processes: List<ProcessInfo> = emptyList(),
)

@Serializable
data class NowPlaying(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val is_playing: Boolean = false,
    val has_media: Boolean = false,
)

/** Discriminated union for all server → client messages. */
@Serializable
data class ServerMessage(
    val msg_type: String = "",
    // snapshot fields (inlined for compatibility)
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
    // now_playing fields
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val is_playing: Boolean = false,
    val has_media: Boolean = false,
)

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

fun ServerMessage.toNowPlaying() = NowPlaying(
    title = title, artist = artist, album = album,
    is_playing = is_playing, has_media = has_media,
)

// ── Android → Server ─────────────────────────────────────────────────────────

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

    @Serializable @SerialName("button_press")
    data class ButtonPress(val id: String, val action: String) : InputEvent()
}

// ── Deck config ──────────────────────────────────────────────────────────────

@Serializable
data class DeckButton(
    val id: String,
    val label: String,
    val icon: String = "",
    val action: String = "",
    val color: String = "default",
)

val DEFAULT_DECK: List<DeckButton> = listOf(
    DeckButton("0", "Play/Pause", "▶", "media_play_pause"),
    DeckButton("1", "Prev",       "⏮", "media_prev"),
    DeckButton("2", "Next",       "⏭", "media_next"),
    DeckButton("3", "Vol −",      "🔉", "vol_down"),
    DeckButton("4", "Mute",       "🔇", "vol_mute"),
    DeckButton("5", "Vol +",      "🔊", "vol_up"),
    DeckButton("6", "Screenshot", "📸", "screenshot"),
    DeckButton("7", "Lock",       "🔒", "lock_screen"),
    DeckButton("8", "Terminal",   ">_", "open_terminal", "accent"),
)
