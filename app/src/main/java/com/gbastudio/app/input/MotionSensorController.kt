package com.gbastudio.app.input

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import com.gbastudio.app.engine.NativeEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.tanh

enum class MotionCartridgeType(val label: String) {
    NONE("标准卡带"),
    GYRO_AND_RUMBLE("原生陀螺仪 + 震动卡带"),
    TILT_ACCEL("重力倾斜感应卡带"),
    RUMBLE_ONLY("内建震动马达卡带")
}

object MotionCartridgeDetector {
    fun detect(serial: String, baseSerial: String, title: String): MotionCartridgeType {
        val s1 = serial.trim().uppercase()
        val s2 = baseSerial.trim().uppercase()
        val t = title.trim().lowercase()

        if (s1.startsWith("RZW") || s2.startsWith("RZW") ||
            t.contains("转转瓦力欧") || t.contains("扭转瓦力欧") || t.contains("twisted") || t.contains("mawaru")
        ) {
            return MotionCartridgeType.GYRO_AND_RUMBLE
        }
        if (s1.startsWith("KYG") || s2.startsWith("KYG") ||
            t.contains("万有引力") || t.contains("topsy") || t.contains("universal gravitation")
        ) {
            return MotionCartridgeType.TILT_ACCEL
        }
        if (s1.startsWith("V49") || s2.startsWith("V49") ||
            t.contains("钻头小子") || t.contains("drill dozer")
        ) {
            return MotionCartridgeType.RUMBLE_ONLY
        }
        return MotionCartridgeType.NONE
    }
}

/**
 * Velocity-adaptive low-pass (1€) filter that holds steady rest near-zero jitter while still
 * tracking quick deliberate wrist tilts with low phase lag.
 */
private class OneEuroAxisFilter {
    private var initialized = false
    private var xPrev = 0f
    private var dxPrev = 0f

    fun filter(value: Float, dtSec: Float, minCutoffHz: Float, beta: Float, dCutoffHz: Float = 1.0f): Float {
        val dt = dtSec.coerceIn(0.002f, 0.08f)
        if (!initialized) {
            initialized = true
            xPrev = value
            dxPrev = 0f
            return value
        }
        val dx = (value - xPrev) / dt
        val edx = dxPrev + alpha(dCutoffHz, dt) * (dx - dxPrev)
        val cutoff = minCutoffHz + beta * abs(edx)
        val x = xPrev + alpha(cutoff, dt) * (value - xPrev)
        xPrev = x
        dxPrev = edx
        return x
    }

    fun reset() {
        initialized = false
        xPrev = 0f
        dxPrev = 0f
    }

    private fun alpha(cutoffHz: Float, dt: Float): Float {
        val r = 2f * PI.toFloat() * cutoffHz.coerceAtLeast(0.05f) * dt
        return r / (r + 1f)
    }
}

private data class FilteredGravity(
    val x: Float,
    val y: Float,
    val z: Float,
    val shockTrust: Float
)

/**
 * Pure Kotlin coordinate remapping, Libretro sensor math, and HD-2D gyro/tilt solver.
 */
class MotionTiltSolver {
    var rawYawAccum: Float = 0f
        private set
    var rawPitchAccum: Float = 0f
        private set
    var smoothYaw: Float = 0f
        private set
    var smoothPitch: Float = 0f
        private set

    private var hasAccelBaseline = false
    private var baseAx = 0f
    private var baseAy = 0f
    private var baseAz = 0f

    private var hasFilteredGravity = false
    private var filtGx = 0f
    private var filtGy = 0f
    private var filtGz = 0f

    private val yawFilter = OneEuroAxisFilter()
    private val pitchFilter = OneEuroAxisFilter()

    private var hasPrevAccelAngle = false
    private var prevAccelAngleRad = 0f
    private var smoothVirtualGyroZ = 0f

    fun remapToScreen(rawX: Float, rawY: Float, rawZ: Float, displayRotation: Int): FloatArray {
        return when (displayRotation) {
            Surface.ROTATION_90 -> floatArrayOf(-rawY, rawX, rawZ)
            Surface.ROTATION_180 -> floatArrayOf(-rawX, -rawY, rawZ)
            Surface.ROTATION_270 -> floatArrayOf(rawY, -rawX, rawZ)
            else -> floatArrayOf(rawX, rawY, rawZ)
        }
    }

    fun computeCoreGyroZ(screenGz: Float, sensitivity: Float, invertZ: Boolean): Float {
        val clampedSens = sensitivity.coerceIn(0.4f, 2.5f)
        val sign = if (invertZ) -1f else 1f
        return screenGz * clampedSens * sign
    }

    fun computeCoreAccelG(screenAx: Float, screenAy: Float, screenAz: Float): FloatArray {
        val g = 9.80665f
        return floatArrayOf(
            (screenAx / g).coerceIn(-4f, 4f),
            (screenAy / g).coerceIn(-4f, 4f),
            (screenAz / g).coerceIn(-4f, 4f)
        )
    }

    private fun filterGravity(screenAx: Float, screenAy: Float, screenAz: Float, dtSec: Float): FilteredGravity? {
        val mag = hypot(hypot(screenAx, screenAy), screenAz)
        if (mag < 2.0f) return null
        val dt = dtSec.coerceIn(0.002f, 0.08f)
        val accelDev = abs(mag - 9.80665f)
        // Down-weight updates during linear shocks (handheld taps, D-pad/button presses)
        val shockTrust = exp((-accelDev * 1.45f).toDouble()).toFloat().coerceIn(0.06f, 1.0f)
        if (!hasFilteredGravity) {
            hasFilteredGravity = true
            filtGx = screenAx
            filtGy = screenAy
            filtGz = screenAz
            return FilteredGravity(filtGx, filtGy, filtGz, shockTrust)
        }
        val fc = 2.1f * shockTrust
        val alphaG = (1.0 - exp((-2.0 * PI * fc * dt))).toFloat().coerceIn(0.01f, 0.5f)
        filtGx += (screenAx - filtGx) * alphaG
        filtGy += (screenAy - filtGy) * alphaG
        filtGz += (screenAz - filtGz) * alphaG
        return FilteredGravity(filtGx, filtGy, filtGz, shockTrust)
    }

    private fun applySoftDeadzone(v: Float, deadzone: Float, knee: Float): Float {
        val a = abs(v)
        if (a <= deadzone) return 0f
        val excess = a - deadzone
        val shaped = excess * (excess / (excess + knee))
        return if (v >= 0f) shaped else -shaped
    }

    private fun applyOutputFilter(
        targetYaw: Float,
        targetPitch: Float,
        dt: Float,
        minCutoffHz: Float,
        beta: Float,
        tauOut: Float
    ) {
        val oeYaw = yawFilter.filter(targetYaw, dt, minCutoffHz = minCutoffHz, beta = beta)
        val oePitch = pitchFilter.filter(targetPitch, dt, minCutoffHz = minCutoffHz, beta = beta)
        val alphaOut = (1.0 - exp((-dt / tauOut).toDouble())).toFloat().coerceIn(0.05f, 0.45f)
        smoothYaw += (oeYaw - smoothYaw) * alphaOut
        smoothPitch += (oePitch - smoothPitch) * alphaOut
        if (abs(targetYaw) < 0.001f && abs(smoothYaw) < 0.002f) smoothYaw = 0f
        if (abs(targetPitch) < 0.001f && abs(smoothPitch) < 0.002f) smoothPitch = 0f
    }

    fun updateFromGyro(screenGx: Float, screenGy: Float, dtSec: Float, spinGameActive: Boolean) {
        val dt = dtSec.coerceIn(0.001f, 0.08f)
        val recenterTau = if (spinGameActive) 1.05f else 1.85f
        val decay = exp((-dt / recenterTau).toDouble()).toFloat()

        // Gentle spring decay back to neutral so holding steady never drifts permanently,
        // with anti-windup clamp so full spins in WarioWare never wind up past recovery.
        rawYawAccum = (rawYawAccum * decay + screenGy * dt * 1.45f).coerceIn(-2.2f, 2.2f)
        rawPitchAccum = (rawPitchAccum * decay - screenGx * dt * 1.35f).coerceIn(-2.2f, 2.2f)

        val targetYaw = tanh(rawYawAccum.toDouble()).toFloat()
        val targetPitch = tanh(rawPitchAccum.toDouble()).toFloat()
        applyOutputFilter(targetYaw, targetPitch, dt, minCutoffHz = 0.90f, beta = 3.2f, tauOut = 0.020f)
    }

    private fun computePostureTiltDeltas(screenAx: Float, screenAy: Float, screenAz: Float): Pair<Float, Float>? {
        val mag = hypot(hypot(screenAx, screenAy), screenAz)
        if (mag < 2.0f) return null
        if (!hasAccelBaseline) {
            hasAccelBaseline = true
            baseAx = screenAx
            baseAy = screenAy
            baseAz = screenAz
            return 0f to 0f
        }
        val baseMag = hypot(hypot(baseAx, baseAy), baseAz)
        if (baseMag < 2.0f) return null

        val bx = baseAx / baseMag
        val by = baseAy / baseMag
        val bz = baseAz / baseMag
        val cx = screenAx / mag
        val cy = screenAy / mag
        val cz = screenAz / mag

        val dX = cx - bx
        val yzLen = hypot(by, bz)
        val pitchAxisY = if (yzLen > 1e-4f) (-bz / yzLen) else 0f
        val pitchAxisZ = if (yzLen > 1e-4f) (by / yzLen) else 1f
        val dPitch = (cy - by) * pitchAxisY + (cz - bz) * pitchAxisZ
        return dX to dPitch
    }

    /**
     * Synthesize angular velocity around screen +Z (rad/s) for accelerometer-only devices
     * such as KONKR Pocket Advance so WarioWare: Twisted! responds naturally to handheld rotation.
     */
    fun computeVirtualGyroZFromAccel(screenAx: Float, screenAy: Float, screenAz: Float, dtSec: Float): Float {
        val dt = dtSec.coerceIn(0.002f, 0.08f)
        val planeMag = hypot(screenAx, screenAy)
        if (planeMag >= 2.2f) {
            val angle = atan2(screenAy.toDouble(), screenAx.toDouble()).toFloat()
            if (!hasPrevAccelAngle) {
                hasPrevAccelAngle = true
                prevAccelAngleRad = angle
                return 0f
            }
            var dAngle = angle - prevAccelAngleRad
            val twoPi = (2.0 * PI).toFloat()
            val pi = PI.toFloat()
            while (dAngle > pi) dAngle -= twoPi
            while (dAngle < -pi) dAngle += twoPi
            prevAccelAngleRad = angle

            val rawGz = (-dAngle / dt).coerceIn(-12f, 12f)
            smoothVirtualGyroZ += (rawGz - smoothVirtualGyroZ) * 0.45f
        } else {
            hasPrevAccelAngle = false
            val targetRollGz = ((-screenAx / 9.80665f) * 4.5f).coerceIn(-6f, 6f)
            smoothVirtualGyroZ += (targetRollGz - smoothVirtualGyroZ) * 0.35f
        }
        return if (abs(smoothVirtualGyroZ) < 0.05f) 0f else smoothVirtualGyroZ
    }

    /**
     * Complementary fusion of gyroscope angular rate + normalized posture-invariant gravity tilt,
     * so holding the handheld tilted holds the 3D viewing angle stably in any sitting/lying posture.
     */
    fun updateWithGravityFusion(
        screenGx: Float,
        screenGy: Float,
        screenAx: Float,
        screenAy: Float,
        screenAz: Float,
        dtSec: Float,
        spinGameActive: Boolean
    ) {
        if (spinGameActive) {
            updateFromGyro(screenGx, screenGy, dtSec, spinGameActive = true)
            return
        }
        val fg = filterGravity(screenAx, screenAy, screenAz, dtSec)
        val deltas = fg?.let { computePostureTiltDeltas(it.x, it.y, it.z) }
        if (deltas == null) {
            updateFromGyro(screenGx, screenGy, dtSec, spinGameActive = false)
            return
        }

        val dt = dtSec.coerceIn(0.001f, 0.08f)
        val deadX = applySoftDeadzone(deltas.first, deadzone = 0.014f, knee = 0.010f)
        val deadPitch = applySoftDeadzone(deltas.second, deadzone = 0.014f, knee = 0.010f)
        val gravYaw = (-deadX * 2.8f).coerceIn(-2.2f, 2.2f)
        val gravPitch = (deadPitch * 2.6f).coerceIn(-2.2f, 2.2f)

        val compAlpha = (dt * 3.2f).coerceIn(0.02f, 0.14f)
        rawYawAccum = ((rawYawAccum + screenGy * dt * 1.45f) * (1f - compAlpha) + gravYaw * compAlpha)
            .coerceIn(-2.2f, 2.2f)
        rawPitchAccum = ((rawPitchAccum - screenGx * dt * 1.35f) * (1f - compAlpha) + gravPitch * compAlpha)
            .coerceIn(-2.2f, 2.2f)

        val targetYaw = tanh(rawYawAccum.toDouble()).toFloat()
        val targetPitch = tanh(rawPitchAccum.toDouble()).toFloat()
        applyOutputFilter(targetYaw, targetPitch, dt, minCutoffHz = 0.90f, beta = 3.2f, tauOut = 0.020f)
    }

    fun updateFromAccelFallback(screenAx: Float, screenAy: Float, screenAz: Float, dtSec: Float) {
        val fg = filterGravity(screenAx, screenAy, screenAz, dtSec) ?: return
        val deltas = computePostureTiltDeltas(fg.x, fg.y, fg.z) ?: return
        val dt = dtSec.coerceIn(0.001f, 0.08f)

        // Adapt resting posture slowly only when not disturbed by linear tap/hand shocks
        if (fg.shockTrust > 0.55f) {
            val tiltMag = hypot(deltas.first, deltas.second)
            val tau = if (tiltMag < 0.08f) 12.0f else 28.0f
            val adapt = (dt / tau).coerceIn(0f, 0.008f)
            baseAx += (fg.x - baseAx) * adapt
            baseAy += (fg.y - baseAy) * adapt
            baseAz += (fg.z - baseAz) * adapt
        }

        val deadX = applySoftDeadzone(deltas.first, deadzone = 0.028f, knee = 0.018f)
        val deadPitch = applySoftDeadzone(deltas.second, deadzone = 0.028f, knee = 0.018f)
        val targetYaw = tanh((-deadX * 3.1f).toDouble()).toFloat()
        val targetPitch = tanh((deadPitch * 2.7f).toDouble()).toFloat()
        applyOutputFilter(targetYaw, targetPitch, dt, minCutoffHz = 0.55f, beta = 2.6f, tauOut = 0.036f)
    }

    fun recenter(currentScreenAx: Float? = null, currentScreenAy: Float? = null, currentScreenAz: Float? = null) {
        rawYawAccum = 0f
        rawPitchAccum = 0f
        smoothYaw = 0f
        smoothPitch = 0f
        yawFilter.reset()
        pitchFilter.reset()
        hasPrevAccelAngle = false
        smoothVirtualGyroZ = 0f
        if (currentScreenAx != null && currentScreenAy != null && currentScreenAz != null) {
            hasAccelBaseline = true
            baseAx = currentScreenAx
            baseAy = currentScreenAy
            baseAz = currentScreenAz
            hasFilteredGravity = true
            filtGx = currentScreenAx
            filtGy = currentScreenAy
            filtGz = currentScreenAz
        } else {
            hasAccelBaseline = false
            hasFilteredGravity = false
        }
    }
}

class MotionSensorController(private val context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gyroSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    val hasGyroscope: Boolean get() = gyroSensor != null
    val hasAccelerometer: Boolean get() = accelSensor != null

    private val solver = MotionTiltSolver()
    private val lock = Any()

    @Volatile private var coreGyroEnabled = true
    @Volatile private var gyroSensitivity = 1.0f
    @Volatile private var gyroInvertZ = false
    @Volatile private var hd2dEnabled = true
    @Volatile private var isSpinGame = false

    private var registered = false
    private var lastGyroNs = 0L
    private var lastAccelNs = 0L

    private var latestAccelG = floatArrayOf(0f, 0f, 1f)
    private var latestGyroScreen = floatArrayOf(0f, 0f, 0f)
    private var latestScreenAccelRaw = floatArrayOf(0f, 9.80665f, 0f)

    fun setConfig(
        gyroEnabled: Boolean,
        sensitivity: Float,
        invertZ: Boolean,
        hd2dEnabled: Boolean,
        isSpinGame: Boolean
    ) {
        this.coreGyroEnabled = gyroEnabled
        this.gyroSensitivity = sensitivity.coerceIn(0.4f, 2.5f)
        this.gyroInvertZ = invertZ
        this.hd2dEnabled = hd2dEnabled
        this.isSpinGame = isSpinGame
    }

    fun start() {
        if (registered || sensorManager == null) return
        gyroSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        accelSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        registered = true
        lastGyroNs = 0L
        lastAccelNs = 0L
    }

    fun stop() {
        if (!registered || sensorManager == null) return
        sensorManager.unregisterListener(this)
        registered = false
    }

    fun recenter() {
        synchronized(lock) {
            solver.recenter(latestScreenAccelRaw[0], latestScreenAccelRaw[1], latestScreenAccelRaw[2])
        }
        NativeEngine.nativeSetHd2dCamera(0f, 0f)
    }

    fun currentCameraTilt(): Pair<Float, Float> {
        synchronized(lock) {
            return solver.smoothYaw to solver.smoothPitch
        }
    }

    fun pushToNativeEngine() {
        val ax: Float
        val ay: Float
        val az: Float
        val gx: Float
        val gy: Float
        val gz: Float
        val camYaw: Float
        val camPitch: Float

        synchronized(lock) {
            if (coreGyroEnabled) {
                ax = latestAccelG[0]
                ay = latestAccelG[1]
                az = latestAccelG[2]
                gx = solver.computeCoreGyroZ(latestGyroScreen[0], gyroSensitivity, gyroInvertZ)
                gy = solver.computeCoreGyroZ(latestGyroScreen[1], gyroSensitivity, gyroInvertZ)
                gz = solver.computeCoreGyroZ(latestGyroScreen[2], gyroSensitivity, gyroInvertZ)
            } else {
                ax = 0f; ay = 0f; az = 1f
                gx = 0f; gy = 0f; gz = 0f
            }
            if (hd2dEnabled) {
                camYaw = solver.smoothYaw
                camPitch = solver.smoothPitch
            } else {
                camYaw = 0f
                camPitch = 0f
            }
        }

        NativeEngine.nativeUpdateSensors(ax, ay, az, gx, gy, gz, 0.5f)
        NativeEngine.nativeSetHd2dCamera(camYaw, camPitch)
    }

    @Suppress("DEPRECATION")
    private fun currentDisplayRotation(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.display?.rotation }.getOrNull() ?: Surface.ROTATION_0
        } else {
            (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val rot = currentDisplayRotation()
        synchronized(lock) {
            when (event.sensor.type) {
                Sensor.TYPE_GYROSCOPE -> {
                    val remapped = solver.remapToScreen(event.values[0], event.values[1], event.values[2], rot)
                    latestGyroScreen = remapped
                    if (lastGyroNs != 0L && hd2dEnabled) {
                        val dt = (event.timestamp - lastGyroNs) * 1e-9f
                        if (hasAccelerometer) {
                            solver.updateWithGravityFusion(
                                remapped[0],
                                remapped[1],
                                latestScreenAccelRaw[0],
                                latestScreenAccelRaw[1],
                                latestScreenAccelRaw[2],
                                dt,
                                isSpinGame
                            )
                        } else {
                            solver.updateFromGyro(remapped[0], remapped[1], dt, isSpinGame)
                        }
                    }
                    lastGyroNs = event.timestamp
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    val remapped = solver.remapToScreen(event.values[0], event.values[1], event.values[2], rot)
                    latestScreenAccelRaw = remapped
                    latestAccelG = solver.computeCoreAccelG(remapped[0], remapped[1], remapped[2])
                    if (!hasGyroscope) {
                        val dt = if (lastAccelNs != 0L) (event.timestamp - lastAccelNs) * 1e-9f else 0.016f
                        val virtualGz = solver.computeVirtualGyroZFromAccel(remapped[0], remapped[1], remapped[2], dt)
                        latestGyroScreen = floatArrayOf(0f, 0f, virtualGz)
                        if (hd2dEnabled) {
                            if (isSpinGame) {
                                solver.updateFromGyro(0f, 0f, dt, spinGameActive = true)
                            } else {
                                solver.updateFromAccelFallback(remapped[0], remapped[1], remapped[2], dt)
                            }
                        }
                    }
                    lastAccelNs = event.timestamp
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
