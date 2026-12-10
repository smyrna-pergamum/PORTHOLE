package com.davidsakbulut.porthole.keyboard

/**
 * Layout and behaviour of the on-screen keyboard, modelled on the Windows
 * On-Screen Keyboard: modifiers are sticky (tap Shift, then a key), Caps Lock
 * toggles, and every key is sent as Windows virtual-key codes so shortcuts
 * such as Win+E, Alt+F4 or Ctrl+Shift+Esc work like on a real keyboard.
 */
enum class Mod(val vk: Int) { SHIFT(0xA0), CTRL(0xA2), WIN(0x5B), ALT(0xA4) }

data class Key(
    val label: String,
    val vk: Int,
    val shifted: String? = null,
    val weight: Float = 1f,
    val mod: Mod? = null,
    val isCaps: Boolean = false,
) {
    val isLetter get() = label.length == 1 && label[0].isLetter()
}

private fun k(label: String, vk: Int, shifted: String? = null, weight: Float = 1f) = Key(label, vk, shifted, weight)
private fun letters(s: String) = s.map { Key(it.toString(), it.uppercaseChar().code) }

object OskLayout {
    val function = listOf(k("Esc", 0x1B, weight = 1.2f)) +
        (1..12).map { k("F$it", 0x6F + it) } +
        listOf(k("PrtSc", 0x2C, weight = 1.2f))

    val rows: List<List<Key>> = listOf(
        listOf(
            k("`", 0xC0, "~"), k("1", 0x31, "!"), k("2", 0x32, "@"), k("3", 0x33, "#"), k("4", 0x34, "$"),
            k("5", 0x35, "%"), k("6", 0x36, "^"), k("7", 0x37, "&"), k("8", 0x38, "*"), k("9", 0x39, "("),
            k("0", 0x30, ")"), k("-", 0xBD, "_"), k("=", 0xBB, "+"), k("⌫", 0x08, weight = 1.8f),
        ),
        listOf(k("Tab", 0x09, weight = 1.4f)) + letters("qwertyuiop") +
            listOf(k("[", 0xDB, "{"), k("]", 0xDD, "}"), k("\\", 0xDC, "|", 1.3f)),
        listOf(Key("Caps", 0x14, weight = 1.7f, isCaps = true)) + letters("asdfghjkl") +
            listOf(k(";", 0xBA, ":"), k("'", 0xDE, "\""), k("Enter", 0x0D, weight = 1.9f)),
        listOf(Key("Shift", Mod.SHIFT.vk, weight = 2.2f, mod = Mod.SHIFT)) + letters("zxcvbnm") +
            listOf(k(",", 0xBC, "<"), k(".", 0xBE, ">"), k("/", 0xBF, "?"), k("↑", 0x26, weight = 1.1f), k("Del", 0x2E, weight = 1.2f)),
        listOf(
            Key("Ctrl", Mod.CTRL.vk, weight = 1.4f, mod = Mod.CTRL),
            Key("Win", Mod.WIN.vk, weight = 1.2f, mod = Mod.WIN),
            Key("Alt", Mod.ALT.vk, weight = 1.2f, mod = Mod.ALT),
            k("Space", 0x20, weight = 5f),
            k("Menu", 0x5D, weight = 1.1f),
            k("←", 0x25, weight = 1.1f), k("↓", 0x28, weight = 1.1f), k("→", 0x27, weight = 1.1f),
        ),
    )

    val navigation = listOf(
        k("Ins", 0x2D), k("Home", 0x24), k("End", 0x23), k("PgUp", 0x21), k("PgDn", 0x22),
    )
}

/** Sticky-modifier state, kept immutable: every action returns a new state. */
data class OskState(val mods: Set<Mod> = emptySet(), val caps: Boolean = false) {
    val shift get() = Mod.SHIFT in mods

    /** What the key cap shows right now. */
    fun capLabel(key: Key): String = when {
        key.isLetter -> if (shift != caps) key.label.uppercase() else key.label
        shift && key.shifted != null -> key.shifted
        else -> key.label
    }

    /**
     * Result of tapping [key]: the virtual keys to send (empty for a modifier
     * that is only being latched) and the next state.
     */
    fun press(key: Key): Pair<List<Int>, OskState> {
        key.mod?.let { mod -> return emptyList<Int>() to copy(mods = if (mod in mods) mods - mod else mods + mod) }
        if (key.isCaps) return listOf(key.vk) to copy(caps = !caps)
        val combo = Mod.entries.filter { it in mods }.map { it.vk } + key.vk
        return combo to copy(mods = emptySet())
    }
}
