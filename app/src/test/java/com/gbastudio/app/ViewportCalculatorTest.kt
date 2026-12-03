package com.gbastudio.app

import com.gbastudio.app.engine.ScalingMode
import com.gbastudio.app.engine.ViewportCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewportCalculatorTest {
    @Test
    fun autoIntegerScalesMainstreamDevicesCorrectly() {
        val cases = listOf(
            Triple(1920, 1080, 6), // 1080 / 160 = 6.75 -> 6x (1440x960)
            Triple(1280, 720, 4),  // 720 / 160 = 4.5 -> 4x (960x640)
            Triple(1280, 960, 5),  // 1280/240=5.33, 960/160=6 -> 5x (1200x800)
            Triple(1620, 1080, 6), // 1620/240=6.75, 1080/160=6.75 -> 6x (1440x960)
            Triple(960, 640, 4),   // Exact 4x (960x640)
            Triple(2400, 1080, 6), // 1080/160 = 6.75 -> 6x
            Triple(640, 480, 2),   // 640/240=2.66 -> 2x (480x320)
            Triple(720, 480, 3),   // Exact 3x
            Triple(1920, 1200, 7), // 1200/160=7.5 -> 7x (1680x1120)
            Triple(2560, 1440, 9)  // 1440/160=9 -> 9x (2160x1440)
        )
        for ((w, h, expectedScale) in cases) {
            val vp = ViewportCalculator.calculate(w, h, ScalingMode.AUTO_INTEGER)
            assertTrue("Should be pixel-perfect for ${w}x${h}", vp.isPixelPerfect)
            assertEquals("Scale mismatch for ${w}x${h}", expectedScale, vp.scaleFactor)
            assertEquals(240 * expectedScale, vp.width)
            assertEquals(160 * expectedScale, vp.height)
            assertEquals((w - vp.width) / 2, vp.x)
            assertEquals((h - vp.height) / 2, vp.y)
        }
    }

    @Test
    fun manualScaleClampsToScreenBounds() {
        val vp = ViewportCalculator.calculate(1280, 720, ScalingMode.MANUAL_8X)
        assertTrue(vp.isPixelPerfect)
        assertEquals(4, vp.scaleFactor)
        assertEquals(960, vp.width)
        assertEquals(640, vp.height)
    }

    @Test
    fun sharp3To2PreservesAspect() {
        val vp = ViewportCalculator.calculate(1920, 1080, ScalingMode.SHARP_3_2)
        assertEquals(1080, vp.height)
        assertEquals(1620, vp.width)
        assertEquals(150, vp.x)
        assertEquals(0, vp.y)
    }

    @Test
    fun kpa960x640SupportsBoth4xFullScreenAnd3xBoxedBezel() {
        val full4x = ViewportCalculator.calculate(960, 640, ScalingMode.AUTO_INTEGER)
        assertTrue(full4x.isPixelPerfect)
        assertEquals(4, full4x.scaleFactor)
        assertEquals(0, full4x.x)
        assertEquals(0, full4x.y)
        assertEquals(960, full4x.width)
        assertEquals(640, full4x.height)

        val boxed3x = ViewportCalculator.calculate(960, 640, ScalingMode.MANUAL_3X)
        assertTrue(boxed3x.isPixelPerfect)
        assertEquals(3, boxed3x.scaleFactor)
        assertEquals(720, boxed3x.width)
        assertEquals(480, boxed3x.height)
        assertEquals(120, boxed3x.x)
        assertEquals(80, boxed3x.y)
    }
}
