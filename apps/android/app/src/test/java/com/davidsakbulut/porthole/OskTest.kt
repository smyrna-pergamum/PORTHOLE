package com.davidsakbulut.porthole

import com.davidsakbulut.porthole.keyboard.Key
import com.davidsakbulut.porthole.keyboard.Mod
import com.davidsakbulut.porthole.keyboard.OskLayout
import com.davidsakbulut.porthole.keyboard.OskState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OskTest {
    private fun key(label: String): Key =
        (OskLayout.rows.flatten() + OskLayout.function + OskLayout.navigation).first { it.label == label }

    @Test
    fun stickyModifiersCombineWithNextKey() {
        var s = OskState()
        val (latch, afterCtrl) = s.press(key("Ctrl"))
        assertTrue(latch.isEmpty())
        s = afterCtrl.press(key("Shift")).second
        val (vks, after) = s.press(key("Esc"))
        assertEquals(listOf(Mod.SHIFT.vk, Mod.CTRL.vk, 0x1B), vks)
        assertTrue(after.mods.isEmpty())
    }

    @Test
    fun capsAndShiftChangeLabels() {
        val a = key("a")
        assertEquals("a", OskState().capLabel(a))
        assertEquals("A", OskState(caps = true).capLabel(a))
        assertEquals("a", OskState(mods = setOf(Mod.SHIFT), caps = true).capLabel(a))
        assertEquals("!", OskState(mods = setOf(Mod.SHIFT)).capLabel(key("1")))
    }

    @Test
    fun capsLockIsSentAndToggled() {
        val (vks, s) = OskState().press(key("Caps"))
        assertEquals(listOf(0x14), vks)
        assertTrue(s.caps)
    }

    @Test
    fun letterSendsUppercaseVirtualKey() {
        assertEquals(listOf(0x51), OskState().press(key("q")).first)
    }
}
