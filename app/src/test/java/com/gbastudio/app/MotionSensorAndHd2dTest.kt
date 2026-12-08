package com.gbastudio.app

import com.gbastudio.app.data.Hd2dPreset
import com.gbastudio.app.input.MotionCartridgeDetector
import com.gbastudio.app.input.MotionCartridgeType
import com.gbastudio.app.input.MotionTiltSolver
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class MotionSensorAndHd2dTest {

    @Test
    fun remapsSensorAxesAcrossAllDisplayRotations() {
        val solver = MotionTiltSolver()
        // ROTATION_0 -> identity
        assertArrayEquals(floatArrayOf(1f, 2f, 3f), solver.remapToScreen(1f, 2f, 3f, 0), 1e-5f)
        // ROTATION_90 -> (-y, x, z)
        assertArrayEquals(floatArrayOf(-2f, 1f, 3f), solver.remapToScreen(1f, 2f, 3f, 1), 1e-5f)
        // ROTATION_180 -> (-x, -y, z)
        assertArrayEquals(floatArrayOf(-1f, -2f, 3f), solver.remapToScreen(1f, 2f, 3f, 2), 1e-5f)
        // ROTATION_270 -> (y, -x, z)
        assertArrayEquals(floatArrayOf(2f, -1f, 3f), solver.remapToScreen(1f, 2f, 3f, 3), 1e-5f)
    }

    @Test
    fun computesWarioWareGyroZWithSensitivityClampAndInversion() {
        val solver = MotionTiltSolver()
        assertEquals(2.0f, solver.computeCoreGyroZ(2.0f, 1.0f, false), 1e-5f)
        assertEquals(-2.0f, solver.computeCoreGyroZ(2.0f, 1.0f, true), 1e-5f)
        // Lower clamp 0.4x
        assertEquals(0.8f, solver.computeCoreGyroZ(2.0f, 0.1f, false), 1e-5f)
        // Upper clamp 2.5x
        assertEquals(-5.0f, solver.computeCoreGyroZ(2.0f, 5.0f, true), 1e-5f)
    }

    @Test
    fun normalizesAccelerometerToGUnitsAndClamps() {
        val solver = MotionTiltSolver()
        val g = solver.computeCoreAccelG(0f, 9.80665f, -9.80665f)
        assertEquals(0f, g[0], 1e-4f)
        assertEquals(1f, g[1], 1e-4f)
        assertEquals(-1f, g[2], 1e-4f)

        val extreme = solver.computeCoreAccelG(100f, -100f, 0f)
        assertEquals(4f, extreme[0], 1e-4f)
        assertEquals(-4f, extreme[1], 1e-4f)
    }

    @Test
    fun integratesHd2dCameraSoftBoundsAndAutoRecenters() {
        val solver = MotionTiltSolver()
        // Sustained gyro motion should stay smoothly within [-1, 1]
        for (i in 0 until 60) {
            solver.updateFromGyro(screenGx = -3.0f, screenGy = 5.0f, dtSec = 0.016f, spinGameActive = false)
        }
        assertTrue(solver.smoothYaw in 0.2f..1.0f)
        assertTrue(solver.smoothPitch in 0.2f..1.0f)

        // Holding stationary causes spring auto-recenter back near 0
        for (i in 0 until 400) {
            solver.updateFromGyro(screenGx = 0f, screenGy = 0f, dtSec = 0.02f, spinGameActive = false)
        }
        assertTrue(abs(solver.smoothYaw) < 0.05f)
        assertTrue(abs(solver.smoothPitch) < 0.05f)

        // Instant recenter zeroes everything immediately
        solver.updateFromGyro(screenGx = 2.0f, screenGy = 2.0f, dtSec = 0.02f, spinGameActive = true)
        solver.recenter()
        assertEquals(0f, solver.smoothYaw, 1e-6f)
        assertEquals(0f, solver.smoothPitch, 1e-6f)
    }

    @Test
    fun supportsAccelerometerFallbackWhenGyroIsAbsent() {
        val solver = MotionTiltSolver()
        // First sample establishes neutral gravity posture
        solver.updateFromAccelFallback(0f, 9.80665f, 0f, 0.016f)
        assertEquals(0f, solver.smoothYaw, 1e-6f)

        // Tilt device so screenAx shifts
        for (i in 0 until 15) {
            solver.updateFromAccelFallback(-4.5f, 8.7f, 0f, 0.016f)
        }
        assertTrue(solver.smoothYaw > 0.1f)
        assertTrue(solver.smoothYaw <= 1.0f)
    }

    @Test
    fun detectsMotionAndRumbleCartridgesBySerialOrTitle() {
        assertEquals(
            MotionCartridgeType.GYRO_AND_RUMBLE,
            MotionCartridgeDetector.detect("AGB-RZWJ-JPN", "RZW", "まわるメイドインワリオ")
        )
        assertEquals(
            MotionCartridgeType.GYRO_AND_RUMBLE,
            MotionCartridgeDetector.detect("", "", "转转瓦力欧制造 (简中)")
        )
        assertEquals(
            MotionCartridgeType.TILT_ACCEL,
            MotionCartridgeDetector.detect("AGB-KYGJ-JPN", "KYG", "ヨッシーの万有引力")
        )
        assertEquals(
            MotionCartridgeType.RUMBLE_ONLY,
            MotionCartridgeDetector.detect("AGB-V49E-USA", "V49", "Drill Dozer")
        )
        assertEquals(
            MotionCartridgeType.NONE,
            MotionCartridgeDetector.detect("AGB-BPEE-USA", "BPE", "Pokemon Emerald")
        )
    }

    @Test
    fun verifiesHd2dPresetsAndParameters() {
        val off = Hd2dPreset.fromId("off")
        assertFalse(off.enabled)
        assertEquals(0f, off.parallax, 1e-6f)

        val std = Hd2dPreset.fromId("standard")
        assertTrue(std.enabled)
        assertTrue(std.parallax in 0f..1f)
        assertTrue(std.blur in 0f..1f)
        assertTrue(std.bloom in 0f..1f)
        assertTrue(std.lighting in 0f..1f)

        val fallback = Hd2dPreset.fromId("unknown_id")
        assertEquals(Hd2dPreset.STANDARD, fallback)
    }

    @Test
    fun gravityFusionHoldsTiltedViewingAngleInAnyPostureAndRecenters() {
        val solver = MotionTiltSolver()
        // Upright 45-degree resting posture (Y = +6.93, Z = +6.93)
        solver.recenter(0f, 6.93f, 6.93f)

        // Hold handheld tilted right edge down & top edge back continuously with gyro rate = 0
        for (i in 0 until 80) {
            solver.updateWithGravityFusion(
                screenGx = 0f,
                screenGy = 0f,
                screenAx = -3.4f,
                screenAy = 5.2f,
                screenAz = 7.7f,
                dtSec = 0.02f,
                spinGameActive = false
            )
        }
        assertTrue(solver.smoothYaw > 0.35f)
        assertTrue(solver.smoothPitch > 0.10f)

        // Flat tabletop resting posture (Y = 0, Z = +9.81) should also tilt cleanly on pitch
        solver.recenter(0f, 0f, 9.81f)
        for (i in 0 until 80) {
            solver.updateWithGravityFusion(
                screenGx = 0f,
                screenGy = 0f,
                screenAx = 0f,
                screenAy = -3.6f,
                screenAz = 9.1f,
                dtSec = 0.02f,
                spinGameActive = false
            )
        }
        assertTrue(solver.smoothPitch > 0.30f)

        solver.recenter(0f, 0f, 9.81f)
        assertEquals(0f, solver.smoothYaw, 1e-6f)
        assertEquals(0f, solver.smoothPitch, 1e-6f)
    }

    @Test
    fun synthesizesVirtualGyroZFromAccelerometerRotationWithWraparound() {
        val solver = MotionTiltSolver()
        // CCW rotation facing screen crossing the atan2(+/-PI) boundary: angle decreases from -2.6 through -PI to +2.x rad
        var lastGz = 0f
        for (i in 0..24) {
            val angle = (-2.6f - i * 0.08f)
            val ax = (9.81f * cos(angle.toDouble())).toFloat()
            val ay = (9.81f * sin(angle.toDouble())).toFloat()
            lastGz = solver.computeVirtualGyroZFromAccel(ax, ay, 0f, 0.016f)
        }
        assertTrue("Expected positive CCW virtual gyro Z, got $lastGz", lastGz > 1.5f)
        assertTrue("Expected bounded virtual gyro Z, got $lastGz", lastGz < 8.0f)

        // Reset and rotate CW (angle increases crossing +PI -> -PI wrap)
        solver.recenter()
        for (i in 0..24) {
            val angle = (2.7f + i * 0.08f)
            val ax = (9.81f * cos(angle.toDouble())).toFloat()
            val ay = (9.81f * sin(angle.toDouble())).toFloat()
            lastGz = solver.computeVirtualGyroZFromAccel(ax, ay, 0f, 0.016f)
        }
        assertTrue("Expected negative CW virtual gyro Z, got $lastGz", lastGz < -1.5f)
        assertTrue("Expected bounded CW virtual gyro Z, got $lastGz", lastGz > -8.0f)
    }

    @Test
    fun suppressesHandheldTremorAndButtonTapShockInAccelFallback() {
        val solver = MotionTiltSolver()
        // Comfortable KPA holding posture (~17 deg pitch)
        solver.recenter(0.4f, 2.9f, 9.48f)

        var maxAbsYaw = 0f
        var maxAbsPitch = 0f
        for (i in 0 until 100) {
            val tremorX = (0.18 * sin(i * 0.85)).toFloat()
            val tremorY = (0.15 * cos(i * 1.05)).toFloat()
            // Periodic +3.2 m/s^2 sharp tap shock every 15 samples (simulating button mashing)
            val tapShockZ = if (i % 15 in 1..2) 3.2f else 0f
            val tapShockX = if (i % 15 == 1) 1.4f else 0f
            solver.updateFromAccelFallback(
                0.4f + tremorX + tapShockX,
                2.9f + tremorY,
                9.48f + tapShockZ,
                0.02f
            )
            maxAbsYaw = maxOf(maxAbsYaw, abs(solver.smoothYaw))
            maxAbsPitch = maxOf(maxAbsPitch, abs(solver.smoothPitch))
        }
        assertTrue("Expected handheld tremor yaw < 0.03, got $maxAbsYaw", maxAbsYaw < 0.03f)
        assertTrue("Expected handheld tremor pitch < 0.03, got $maxAbsPitch", maxAbsPitch < 0.03f)
    }

    @Test
    fun respondsSmoothlyToDeliberateHandheldTiltAfterFiltering() {
        val solver = MotionTiltSolver()
        solver.recenter(0f, 3.0f, 9.34f)

        // Hold steady briefly then tilt ~25 deg right-edge down
        for (i in 0 until 10) {
            solver.updateFromAccelFallback(0f, 3.0f, 9.34f, 0.02f)
        }
        var prevYaw = solver.smoothYaw
        var signReversals = 0
        var prevDelta = 0f
        for (i in 0 until 35) {
            solver.updateFromAccelFallback(-4.15f, 2.72f, 8.46f, 0.02f)
            val cur = solver.smoothYaw
            val delta = cur - prevYaw
            if (delta < -0.005f && prevDelta > 0.005f) {
                signReversals++
            }
            prevDelta = delta
            prevYaw = cur
        }
        assertTrue("Expected deliberate tilt yaw > 0.35, got ${solver.smoothYaw}", solver.smoothYaw > 0.35f)
        assertTrue("Expected bounded yaw <= 1.0, got ${solver.smoothYaw}", solver.smoothYaw <= 1.0f)
        assertEquals("Expected monotonic smooth response without oscillation", 0, signReversals)
    }
}
