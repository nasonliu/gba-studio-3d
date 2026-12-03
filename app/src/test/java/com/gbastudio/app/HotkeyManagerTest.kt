package com.gbastudio.app

import com.gbastudio.app.input.HotkeyAction
import com.gbastudio.app.input.HotkeyManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HotkeyManagerTest {
    @Test
    fun doesNotTriggerWithoutModifier() {
        val hm = HotkeyManager()
        val eval = hm.evaluate(setOf("R1", "L1", "A"))
        assertTrue(eval.triggeredOneShot.isEmpty())
        assertTrue(eval.activeHoldActions.isEmpty())
        assertFalse(eval.blockGameInput)
    }

    @Test
    fun oneShotDebouncesWhileHoldActionsStayActive() {
        val hm = HotkeyManager()
        val first = hm.evaluate(setOf("SELECT", "R1", "R2"))
        assertEquals(listOf(HotkeyAction.QUICK_SAVE), first.triggeredOneShot)
        assertTrue(first.activeHoldActions.contains(HotkeyAction.FAST_FORWARD))
        assertTrue(first.blockGameInput)

        // Next frame still held -> QUICK_SAVE must NOT fire again, FAST_FORWARD stays active
        val second = hm.evaluate(setOf("SELECT", "R1", "R2"))
        assertTrue(second.triggeredOneShot.isEmpty())
        assertTrue(second.activeHoldActions.contains(HotkeyAction.FAST_FORWARD))
        assertTrue(second.blockGameInput)

        // Release R1, keep SELECT -> unlatches R1
        hm.evaluate(setOf("SELECT"))
        val third = hm.evaluate(setOf("SELECT", "R1"))
        assertEquals(listOf(HotkeyAction.QUICK_SAVE), third.triggeredOneShot)
    }

    @Test
    fun kpaDirectHotkeysWorkWithoutBlockingGameplay() {
        val hm = HotkeyManager(directHotkeysEnabled = true)

        // Pressing R2 + RIGHT + A -> fast forward stays active without blocking D-pad/A!
        val ffEval = hm.evaluate(setOf("R2", "RIGHT", "A"))
        assertTrue(ffEval.activeHoldActions.contains(HotkeyAction.FAST_FORWARD))
        assertFalse(ffEval.blockGameInput)

        // Pressing LC triggers QUICK_SAVE once, debounces on next frame
        val lcFirst = hm.evaluate(setOf("LC"))
        assertEquals(listOf(HotkeyAction.QUICK_SAVE), lcFirst.triggeredOneShot)
        assertFalse(lcFirst.blockGameInput)

        val lcSecond = hm.evaluate(setOf("LC"))
        assertTrue(lcSecond.triggeredOneShot.isEmpty())

        // Pressing SELECT + R1 still takes precedence and suppresses gameplay input
        val combo = hm.evaluate(setOf("SELECT", "R1"))
        assertEquals(listOf(HotkeyAction.QUICK_SAVE), combo.triggeredOneShot)
        assertTrue(combo.blockGameInput)
    }
}
