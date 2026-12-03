package com.gbastudio.app

import com.gbastudio.app.engine.DeviceProfileDetector
import com.gbastudio.app.engine.KpaProfileMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProfileTest {
    @Test
    fun detectsKonkrPocketAdvanceByHardwareSignatureAnd3GbRam() {
        val profile = DeviceProfileDetector.evaluate(
            manufacturer = "AYANEO",
            brand = "KONKR",
            model = "KONKR Pocket Advance",
            device = "kpa",
            product = "pocket_advance",
            screenWidthPx = 960,
            screenHeightPx = 640,
            totalRamMb = 3072,
            hasAnalogStick = false,
            overrideMode = KpaProfileMode.AUTO
        )
        assertTrue(profile.isKonkrPocketAdvance)
        assertTrue(profile.isCompact3To2)
        assertFalse(profile.hasAnalogSticks)
        assertEquals(20 * 1024, profile.recommendedCacheKb)
        assertEquals(80, profile.recommendedRewindSnapshots)
        assertEquals(11, profile.recommendedDefaultShaderId)
    }

    @Test
    fun detectsStickless960x640HandheldAsKpaAutomatically() {
        val profile = DeviceProfileDetector.evaluate(
            manufacturer = "Generic",
            brand = "Generic",
            model = "MTK Helio G90T",
            device = "handheld",
            product = "handheld",
            screenWidthPx = 960,
            screenHeightPx = 640,
            totalRamMb = 4096,
            hasAnalogStick = false,
            overrideMode = KpaProfileMode.AUTO
        )
        assertTrue(profile.isKonkrPocketAdvance)
        assertEquals(24 * 1024, profile.recommendedCacheKb)
        assertEquals(120, profile.recommendedRewindSnapshots)
    }

    @Test
    fun respectsForceOnAndOffOverrides() {
        val forced = DeviceProfileDetector.evaluate(
            manufacturer = "Google",
            brand = "Pixel",
            model = "Pixel 8",
            device = "shiba",
            product = "shiba",
            screenWidthPx = 2400,
            screenHeightPx = 1080,
            totalRamMb = 8192,
            hasAnalogStick = true,
            overrideMode = KpaProfileMode.FORCE_ON
        )
        assertTrue(forced.isKonkrPocketAdvance)
        assertEquals(11, forced.recommendedDefaultShaderId)

        val disabled = DeviceProfileDetector.evaluate(
            manufacturer = "AYANEO",
            brand = "KONKR",
            model = "KONKR Pocket Advance",
            device = "kpa",
            product = "pocket_advance",
            screenWidthPx = 960,
            screenHeightPx = 640,
            totalRamMb = 3072,
            hasAnalogStick = false,
            overrideMode = KpaProfileMode.OFF
        )
        assertFalse(disabled.isKonkrPocketAdvance)
        assertEquals(1, disabled.recommendedDefaultShaderId)
    }
}
