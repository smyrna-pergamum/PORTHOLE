package com.januam.companion.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
    val timestamp: Long = 0,
)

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
    DeckButton("1", "Prev", "⏮", "media_prev"),
    DeckButton("2", "Next", "⏭", "media_next"),
    DeckButton("3", "Vol −", "🔉", "vol_down"),
    DeckButton("4", "Mute", "🔇", "vol_mute"),
    DeckButton("5", "Vol +", "🔊", "vol_up"),
    DeckButton("6", "Screenshot", "📸", "screenshot"),
    DeckButton("7", "Lock", "🔒", "lock_screen"),
    DeckButton("8", "Terminal", ">_", "open_terminal", "accent"),
)
