package com.gbastudio.app

import com.gbastudio.app.data.Hd2dPreset
import com.gbastudio.app.input.MotionCartridgeDetector
import com.gbastudio.app.input.MotionCartridgeType
import com.gbastudio.app.input.MotionTiltSolver
import com.gbastudio.app.input.RumblePacketCodec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        // Micro-jitter / bias below soft deadzone is silenced completely
        assertEquals(0f, solver.computeCoreGyroZ(0.03f, 1.0f, false), 1e-6f)

        // Calibrated 1.0x scaling against mGBA's hardcoded -5.5e8f multiplier (~0.535 rad/s for 2.0 rad/s physical)
        val nominal = solver.computeCoreGyroZ(2.0f, 1.0f, false)
        assertEquals(0.5351f, nominal, 1e-3f)
        assertEquals(-nominal, solver.computeCoreGyroZ(2.0f, 1.0f, true), 1e-5f)

        // Lower clamp 0.2x
        assertEquals(nominal * 0.2f, solver.computeCoreGyroZ(2.0f, 0.05f, false), 1e-4f)
        // Upper clamp 2.5x
        assertEquals(-nominal * 2.5f, solver.computeCoreGyroZ(2.0f, 5.0f, true), 1e-4f)
        // Hard clamp inside mGBA's +/-3.904 int32 ADC linear range on extreme flicks
        assertEquals(3.6f, solver.computeCoreGyroZ(12.0f, 2.5f, false), 1e-5f)
        assertEquals(-3.6f, solver.computeCoreGyroZ(12.0f, 2.5f, true), 1e-5f)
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
        assertEquals(0f, off.dynamicLights, 1e-6f)
        assertEquals(0f, off.waterFx, 1e-6f)

        val std = Hd2dPreset.fromId("standard")
        assertTrue(std.enabled)
        assertTrue(std.parallax in 0f..1f)
        assertTrue(std.blur in 0f..1f)
        assertTrue(std.bloom in 0f..1f)
        assertTrue(std.lighting in 0f..1f)
        assertTrue(std.dynamicLights in 0.5f..1f)
        assertTrue(std.waterFx in 0.5f..1f)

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

    @Test
    fun decodesRumbleAndAdaptiveHapticsPacketsWithoutSignedOverflow() {
        assertNull(RumblePacketCodec.decode(-1))

        // Native cart full strong=255, weak=128 continuous rumble (packed stays non-negative)
        val nativeFull = (0 shl 24) or (180 shl 16) or (255 shl 8) or 128
        assertTrue(nativeFull >= 0)
        val decNative = RumblePacketCodec.decode(nativeFull)!!
        assertFalse(decNative.isOneShot)
        assertEquals(180L, decNative.durationMs)
        assertEquals(255, decNative.strong8)
        assertEquals(128, decNative.weak8)
        assertEquals(255, decNative.maxStrength8)

        // Adaptive one-shot hit pulse: 42ms, strength=190
        val adaptivePulse = (1 shl 24) or (42 shl 16) or (190 shl 8) or 190
        val decAdaptive = RumblePacketCodec.decode(adaptivePulse)!!
        assertTrue(decAdaptive.isOneShot)
        assertEquals(42L, decAdaptive.durationMs)
        assertEquals(190, decAdaptive.maxStrength8)
    }

    @Test
    fun suppressesVirtualGyroNoiseAndShockWhileStillOnAccelOnlyHandheld() {
        val solver = MotionTiltSolver()
        // KPA 50-deg comfortable holding posture with hand tremor + periodic button-mash shocks
        var maxCoreStill = 0f
        for (i in 0 until 100) {
            val tremorX = (0.18 * sin(i * 0.85)).toFloat()
            val tremorY = (0.15 * cos(i * 1.05)).toFloat()
            val tapShockZ = if (i % 15 in 1..2) 3.5f else 0f
            val tapShockX = if (i % 15 in 1..2) 1.5f else 0f
            val vgz = solver.computeVirtualGyroZFromAccel(
                tremorX + tapShockX,
                7.5f + tremorY,
                6.3f + tapShockZ,
                0.02f
            )
            maxCoreStill = maxOf(maxCoreStill, abs(solver.computeCoreGyroZ(vgz, 1.0f, false)))
        }
        assertTrue("Expected suppressed still/shock WarioWare output < 0.08, got $maxCoreStill", maxCoreStill < 0.08f)

        // Holding flat at steady 15-deg roll with hand tremor must never cause endless spinning
        solver.resetVirtualGyro()
        var maxFlatRaw = 0f
        var maxFlatCore = 0f
        for (i in 0 until 60) {
            val vgz = solver.computeVirtualGyroZFromAccel(
                (-2.5 + 0.1 * sin(i.toDouble())).toFloat(),
                0.2f,
                9.48f,
                0.02f
            )
            maxFlatRaw = maxOf(maxFlatRaw, abs(vgz))
            maxFlatCore = maxOf(maxFlatCore, abs(solver.computeCoreGyroZ(vgz, 1.0f, false)))
        }
        assertTrue("Expected near-zero raw spin when held flat steady, got $maxFlatRaw", maxFlatRaw < 0.01f)
        assertEquals("Expected exact zero core output when held flat steady", 0f, maxFlatCore, 1e-6f)
    }

    @Test
    fun keepsVirtualGyroLinearAndUnclippedForWarioWareTwists() {
        val solver = MotionTiltSolver()

        // 1. Gentle 20-deg micro-adjustment at 50-deg KPA posture
        var peakGentle = 0f
        var settledGentle = 0f
        for (i in 0 until 55) {
            val t = i * 0.02f
            val s = ((t - 0.10f) / 0.35f).coerceIn(0f, 1f)
            val phi = (20.0 * PI / 180.0) * (s * s * (3f - 2f * s))
            val ang = PI / 2.0 - phi
            val vgz = solver.computeVirtualGyroZFromAccel(
                (7.5 * cos(ang)).toFloat(),
                (7.5 * sin(ang)).toFloat(),
                6.3f,
                0.02f
            )
            val core = solver.computeCoreGyroZ(vgz, 1.0f, false)
            peakGentle = maxOf(peakGentle, core)
            if (i >= 45) settledGentle = maxOf(settledGentle, abs(core))
        }
        assertTrue("Expected gentle 20-deg peak in 0.08..0.45, got $peakGentle", peakGentle in 0.08f..0.45f)
        assertEquals("Expected gentle twist to settle cleanly to 0 after stopping", 0f, settledGentle, 1e-5f)

        // 2. Brisk 90-deg twist & fast 180-deg flick stay strictly below mGBA int32 saturation (< 3.6)
        solver.resetVirtualGyro()
        var peakFlick = 0f
        var settledFlick = 0f
        for (i in 0 until 60) {
            val t = i * 0.02f
            val s = ((t - 0.10f) / 0.30f).coerceIn(0f, 1f)
            val phi = PI * (s * s * (3f - 2f * s))
            val ang = PI / 2.0 - phi
            val vgz = solver.computeVirtualGyroZFromAccel(
                (7.5 * cos(ang)).toFloat(),
                (7.5 * sin(ang)).toFloat(),
                6.3f,
                0.02f
            )
            val core = solver.computeCoreGyroZ(vgz, 1.0f, false)
            peakFlick = maxOf(peakFlick, core)
            if (i >= 45) settledFlick = maxOf(settledFlick, abs(core))
        }
        assertTrue("Expected brisk 180-deg flick > 1.0, got $peakFlick", peakFlick > 1.0f)
        assertTrue("Expected unclipped core output < 3.6, got $peakFlick", peakFlick < 3.6f)
        assertEquals("Expected fast flick to settle cleanly to 0 after stopping", 0f, settledFlick, 1e-5f)

        // 3. Flat-in-lap 40-deg CCW (left edge down) roll responds while turning and stops when held still
        solver.resetVirtualGyro()
        var peakFlatRoll = 0f
        var heldFlatRoll = 0f
        for (i in 0 until 60) {
            val t = i * 0.02f
            val s = ((t - 0.10f) / 0.35f).coerceIn(0f, 1f)
            val r = (40.0 * PI / 180.0) * (s * s * (3f - 2f * s))
            val vgz = solver.computeVirtualGyroZFromAccel(
                (9.81 * sin(r)).toFloat(),
                0.2f,
                (9.81 * cos(r)).toFloat(),
                0.02f
            )
            val core = solver.computeCoreGyroZ(vgz, 1.0f, false)
            peakFlatRoll = maxOf(peakFlatRoll, core)
            if (i >= 45) heldFlatRoll = maxOf(heldFlatRoll, abs(core))
        }
        assertTrue("Expected flat-hold 40-deg CCW roll peak > 0.15, got $peakFlatRoll", peakFlatRoll > 0.15f)
        assertEquals("Expected flat-hold roll to stop once held steady", 0f, heldFlatRoll, 1e-5f)
    }
}
