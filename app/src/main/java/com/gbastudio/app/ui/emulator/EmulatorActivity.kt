package com.gbastudio.app.ui.emulator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.gbastudio.app.GbaStudioApp
import com.gbastudio.app.data.Hd2dPreset
import com.gbastudio.app.data.TouchOverlayMode
import com.gbastudio.app.data.UserRomEntry
import com.gbastudio.app.engine.ColorCorrectionMode
import com.gbastudio.app.engine.GbaCoreType
import com.gbastudio.app.engine.NativeEngine
import com.gbastudio.app.engine.ScalingMode
import com.gbastudio.app.engine.ShaderCatalog
import com.gbastudio.app.engine.ViewportCalculator
import com.gbastudio.app.input.GamepadMapper
import com.gbastudio.app.input.HotkeyAction
import com.gbastudio.app.input.HotkeyManager
import com.gbastudio.app.input.MotionCartridgeDetector
import com.gbastudio.app.input.MotionCartridgeType
import com.gbastudio.app.input.MotionSensorController
import com.gbastudio.app.input.MotionTiltSolver
import com.gbastudio.app.input.RetroButton
import com.gbastudio.app.input.RumblePacketCodec
import java.io.File
import java.nio.ByteBuffer
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicBoolean

class EmulatorActivity : ComponentActivity() {
    companion object {
        const val EXTRA_ROM_ID = "extra_rom_id"
        const val EXTRA_LOAD_SLOT = "extra_load_slot"
    }

    private lateinit var app: GbaStudioApp
    private lateinit var romEntry: UserRomEntry
    private lateinit var glView: GbaGLSurfaceView
    private lateinit var gamepadMapper: GamepadMapper
    private lateinit var hotkeyManager: HotkeyManager
    private lateinit var motionController: MotionSensorController
    private var vibrator: Vibrator? = null
    private var motionCartType: MotionCartridgeType = MotionCartridgeType.NONE

    private var lastRumbleStrength = 0
    private var lastRumbleTriggerMs = 0L
    private var continuousRumbleActive = false

    private var playableRomFile: File? = null
    private var sessionStartMs = 0L

    private val emuRunning = AtomicBoolean(false)
    private var emuThread: Thread? = null
    @Volatile private var isRewinding = false
    @Volatile private var blockGameInput = false

    // Compose UI states
    private var quickMenuOpen by mutableStateOf(false)
    private var menuSection by mutableIntStateOf(0)
    private var menuCursor by mutableIntStateOf(0)
    private var menuRefreshTick by mutableIntStateOf(0)

    private var showTouchControls by mutableStateOf(true)
    private var currentSlot by mutableIntStateOf(0)
    private var shaderId by mutableIntStateOf(1)
    private var colorCorrId by mutableIntStateOf(2)
    private var interframeBlend by mutableFloatStateOf(0.25f)
    private var bezelId by mutableIntStateOf(1)
    private var scalingMode by mutableStateOf(ScalingMode.AUTO_INTEGER)
    private var coreType by mutableStateOf(GbaCoreType.MGBA)
    private var autoApplyCheats by mutableStateOf(true)
    private var keepSramOnLoad by mutableStateOf(true)
    private var runAheadFrames by mutableIntStateOf(0)
    private var rtcOffsetHours by mutableIntStateOf(0)
    private var solarSensorLevel by mutableIntStateOf(0)
    private var hd2dEnabled by mutableStateOf(true)
    private var hd2dPresetId by mutableStateOf(Hd2dPreset.STANDARD.id)
    private var hd2dParallax by mutableFloatStateOf(Hd2dPreset.STANDARD.parallax)
    private var hd2dBlur by mutableFloatStateOf(Hd2dPreset.STANDARD.blur)
    private var hd2dBloom by mutableFloatStateOf(Hd2dPreset.STANDARD.bloom)
    private var hd2dLighting by mutableFloatStateOf(Hd2dPreset.STANDARD.lighting)
    private var hd2dDioramaTilt by mutableFloatStateOf(Hd2dPreset.STANDARD.tilt)
    private var hd2dDynamicLights by mutableFloatStateOf(Hd2dPreset.STANDARD.dynamicLights)
    private var hd2dWaterFx by mutableFloatStateOf(Hd2dPreset.STANDARD.waterFx)
    private var hd2dMultiLayerActive by mutableStateOf(false)
    private var hd2dDebugSummary by mutableStateOf("")
    private var gyroEnabled by mutableStateOf(true)
    private var gyroSensitivity by mutableFloatStateOf(1.0f)
    private var gyroInvertZ by mutableStateOf(false)
    private var rumbleEnabled by mutableStateOf(true)
    private var adaptiveHapticsEnabled by mutableStateOf(true)
    private var adaptiveHapticsIntensity by mutableFloatStateOf(0.65f)
    private var viewportRect by mutableStateOf(ViewportCalculator.calculate(960, 640, ScalingMode.AUTO_INTEGER))
    private var osdText by mutableStateOf<String?>(null)
    private var osdSeq = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = application as GbaStudioApp

        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        val romId = intent.getStringExtra(EXTRA_ROM_ID)
        romEntry = romId?.let { app.userDb.getRom(it) } ?: app.romScanner.buildCalibrationEntry()

        // Load user & per-game settings
        coreType = GbaCoreType.fromId(romEntry.coreOverride ?: app.prefs.defaultCoreId)
        shaderId = romEntry.shaderOverride ?: app.prefs.defaultShaderId
        bezelId = romEntry.bezelOverride ?: app.prefs.defaultBezelId
        colorCorrId = app.prefs.colorCorrectionId
        interframeBlend = app.prefs.interframeBlend
        scalingMode = ScalingMode.fromId(app.prefs.scalingModeId)
        autoApplyCheats = app.prefs.autoApplyCheats
        keepSramOnLoad = app.prefs.keepSaveDataOnLoadState
        runAheadFrames = app.prefs.runAheadFrames
        rtcOffsetHours = app.prefs.rtcOffsetHours
        solarSensorLevel = app.prefs.solarSensorLevel
        hd2dEnabled = app.prefs.hd2dEnabled
        hd2dPresetId = app.prefs.hd2dPresetId
        hd2dParallax = app.prefs.hd2dParallax
        hd2dBlur = app.prefs.hd2dBlur
        hd2dBloom = app.prefs.hd2dBloom
        hd2dLighting = app.prefs.hd2dLighting
        hd2dDioramaTilt = app.prefs.hd2dDioramaTilt
        hd2dDynamicLights = app.prefs.hd2dDynamicLights
        hd2dWaterFx = app.prefs.hd2dWaterFx
        gyroEnabled = app.prefs.gyroEnabled
        gyroSensitivity = app.prefs.gyroSensitivity
        gyroInvertZ = app.prefs.gyroInvertZ
        rumbleEnabled = app.prefs.rumbleEnabled
        adaptiveHapticsEnabled = app.prefs.adaptiveHapticsEnabled
        adaptiveHapticsIntensity = app.prefs.adaptiveHapticsIntensity

        motionCartType = MotionCartridgeDetector.detect(romEntry.serial, romEntry.baseSerial, romEntry.displayTitle)
        motionController = MotionSensorController(this)
        vibrator = resolveVibrator()
        syncMotionControllerConfig()

        val touchMode = TouchOverlayMode.fromId(app.prefs.touchOverlayMode)
        showTouchControls = when {
            app.deviceProfile.isKonkrPocketAdvance && touchMode == TouchOverlayMode.OFF -> false
            else -> touchMode == TouchOverlayMode.ALWAYS_ON || touchMode == TouchOverlayMode.AUTO_HIDE
        }

        val defaultDirect = HotkeyManager.defaultKpaDirectBindings()
        val directMap = HotkeyAction.entries.mapNotNull { act ->
            val tok = app.prefs.getDirectHotkeyBinding(act.key, defaultDirect[act].orEmpty())
            if (tok.isNotBlank()) act to tok else null
        }.toMap()

        gamepadMapper = GamepadMapper(swapAB = app.prefs.swapConfirmAB).apply {
            boundExtraTokens = directMap.values.toSet()
            onPhysicalGamepadActive = {
                if (TouchOverlayMode.fromId(app.prefs.touchOverlayMode) == TouchOverlayMode.AUTO_HIDE) {
                    runOnUiThread { showTouchControls = false }
                }
            }
        }

        val customBindings = HotkeyAction.entries.associateWith {
            app.prefs.getHotkeyBinding(it.key, it.defaultTrigger)
        }
        hotkeyManager = HotkeyManager(
            modifierToken = app.prefs.hotkeyModifier,
            bindings = customBindings,
            directHotkeysEnabled = app.prefs.kpaDirectHotkeysEnabled,
            directBindings = directMap
        )

        glView = GbaGLSurfaceView(this, scalingMode) { vp ->
            viewportRect = vp
            val bezelStr = if (vp.x == 0 && vp.y == 0 && vp.width == vp.surfaceWidth && vp.height == vp.surfaceHeight) {
                "满屏无边框"
            } else {
                "遮罩: ${ShaderCatalog.getBezel(bezelId).name}"
            }
            showOsd("${vp.summaryLabel} · $bezelStr")
        }

        // Initialize native engine and apply adaptive rewind buffer cap + SRAM/RunAhead/RTC/Solar enhancements
        NativeEngine.nativeInit(assets, app.saveManager.systemDir.absolutePath, app.saveManager.systemDir.absolutePath)
        NativeEngine.nativeSetRewindCapacity(app.deviceProfile.recommendedRewindSnapshots)
        NativeEngine.nativeSetKeepSramOnLoadState(keepSramOnLoad)
        NativeEngine.nativeSetRunAheadFrames(runAheadFrames)
        NativeEngine.nativeSetRtcOffsetHours(rtcOffsetHours, currentBaseTzOffsetMinutes())
        NativeEngine.nativeSetSolarSensorLevel(solarSensorLevel)
        NativeEngine.nativeSetShaderConfig(shaderId, colorCorrId, interframeBlend)
        NativeEngine.nativeSetHd2dConfig(
            hd2dEnabled,
            hd2dParallax,
            hd2dBlur,
            hd2dBloom,
            hd2dLighting,
            hd2dDioramaTilt,
            hd2dDynamicLights,
            hd2dWaterFx
        )
        syncAdaptiveHapticsConfig()
        NativeEngine.nativeSetBezelStyle(bezelId)
        loadCustomBezelIfPresent()

        sessionStartMs = System.currentTimeMillis()
        bootRomAndStartLoop(initialSlot = if (intent.hasExtra(EXTRA_LOAD_SLOT)) intent.getIntExtra(EXTRA_LOAD_SLOT, -1) else null)

        setContent {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                AndroidView(factory = { glView }, modifier = Modifier.fillMaxSize())

                if (!quickMenuOpen) {
                    TouchControllerOverlay(
                        visible = showTouchControls,
                        onTouchMaskChanged = { mask ->
                            gamepadMapper.touchMask = mask
                            syncInputsAndHotkeys()
                        },
                        onOpenMenu = { toggleQuickMenu(true) },
                        onQuickSave = { performQuickSave(currentSlot) },
                        onQuickLoad = { performQuickLoad(currentSlot) }
                    )
                }

                if (quickMenuOpen) {
                    QuickMenuOverlay(
                        rom = romEntry,
                        viewportRect = viewportRect,
                        currentSlot = currentSlot,
                        shaderId = shaderId,
                        colorCorrectionId = colorCorrId,
                        interframeBlend = interframeBlend,
                        bezelId = bezelId,
                        scalingMode = scalingMode,
                        coreType = coreType,
                        autoApplyCheats = autoApplyCheats,
                        keepSramOnLoad = keepSramOnLoad,
                        runAheadFrames = runAheadFrames,
                        rtcOffsetHours = rtcOffsetHours,
                        solarSensorLevel = solarSensorLevel,
                        hd2dEnabled = hd2dEnabled,
                        hd2dPresetId = hd2dPresetId,
                        hd2dParallax = hd2dParallax,
                        hd2dBlur = hd2dBlur,
                        hd2dBloom = hd2dBloom,
                        hd2dLighting = hd2dLighting,
                        hd2dDioramaTilt = hd2dDioramaTilt,
                        hd2dDynamicLights = hd2dDynamicLights,
                        hd2dWaterFx = hd2dWaterFx,
                        hd2dMultiLayerActive = hd2dMultiLayerActive,
                        hd2dDebugSummary = hd2dDebugSummary,
                        liveCameraTilt = motionController.currentCameraTilt(),
                        motionCartType = motionCartType,
                        hasGyroscope = motionController.hasGyroscope,
                        hasAccelerometer = motionController.hasAccelerometer,
                        gyroEnabled = gyroEnabled,
                        gyroSensitivity = gyroSensitivity,
                        gyroInvertZ = gyroInvertZ,
                        rumbleEnabled = rumbleEnabled,
                        adaptiveHapticsEnabled = adaptiveHapticsEnabled,
                        adaptiveHapticsIntensity = adaptiveHapticsIntensity,
                        isKonkrPocketAdvance = app.deviceProfile.isKonkrPocketAdvance,
                        activeSection = menuSection,
                        menuCursor = menuCursor,
                        menuRefreshTick = menuRefreshTick,
                        onSectionChanged = {
                            app.uiSfx.playFocus()
                            menuSection = it
                            menuCursor = 0
                        },
                        onResume = { toggleQuickMenu(false) },
                        onSelectSlot = { slot ->
                            app.uiSfx.playFocus()
                            currentSlot = slot
                            showOsd("已选定存档槽位 ${slot + 1}")
                        },
                        onSaveSlot = { slot ->
                            performQuickSave(slot)
                            menuRefreshTick++
                        },
                        onLoadSlot = { slot ->
                            performQuickLoad(slot)
                            toggleQuickMenu(false)
                        },
                        onShaderChanged = { sid, cc, blend ->
                            app.uiSfx.playFocus()
                            applyShaderSettings(sid, cc, blend)
                            showOsd("滤镜: ${ShaderCatalog.getShader(sid).name}")
                        },
                        onBezelChanged = { bid ->
                            app.uiSfx.playFocus()
                            applyBezelSetting(bid)
                            showOsd("遮罩: ${ShaderCatalog.getBezel(bid).name}")
                        },
                        onScalingModeChanged = { mode ->
                            app.uiSfx.playConfirm()
                            scalingMode = mode
                            app.prefs.scalingModeId = mode.id
                            glView.updateScalingMode(mode)
                        },
                        onHd2dPresetSelected = { preset ->
                            app.uiSfx.playFocus()
                            applyHd2dPreset(preset)
                        },
                        onHd2dSlidersChanged = { par, blur, bloom, light, tilt, dynL, watFx ->
                            applyHd2dCustom(par, blur, bloom, light, tilt, dynL, watFx)
                        },
                        onGyroConfigChanged = { en, sens, invZ, rum ->
                            applyGyroConfig(en, sens, invZ, rum)
                        },
                        onAdaptiveHapticsChanged = { en, inten ->
                            applyAdaptiveHapticsConfig(en, inten)
                        },
                        onRecenterGyro = {
                            recenterGyroWithFeedback()
                        },
                        onAutoApplyCheatsChanged = { enabled ->
                            autoApplyCheats = enabled
                            app.prefs.autoApplyCheats = enabled
                            reapplyCheats(showFeedback = true)
                        },
                        onKeepSramChanged = { keep ->
                            keepSramOnLoad = keep
                            app.prefs.keepSaveDataOnLoadState = keep
                            NativeEngine.nativeSetKeepSramOnLoadState(keep)
                            showOsd(if (keep) "已开启读档保护游戏内存档" else "已关闭读档 SRAM 保护")
                        },
                        onRunAheadChanged = { frames ->
                            runAheadFrames = frames.coerceIn(0, 2)
                            app.prefs.runAheadFrames = runAheadFrames
                            NativeEngine.nativeSetRunAheadFrames(runAheadFrames)
                            showOsd(if (runAheadFrames > 0) "Run-Ahead: ${runAheadFrames} 帧预执行" else "Run-Ahead: 已关闭")
                        },
                        onRtcOffsetChanged = { hours ->
                            rtcOffsetHours = hours.coerceIn(-12, 12)
                            app.prefs.rtcOffsetHours = rtcOffsetHours
                            NativeEngine.nativeSetRtcOffsetHours(rtcOffsetHours, currentBaseTzOffsetMinutes())
                            val sign = if (rtcOffsetHours > 0) "+$rtcOffsetHours" else "$rtcOffsetHours"
                            showOsd("RTC 偏移: ${sign} 小时")
                        },
                        onSolarLevelChanged = { level ->
                            solarSensorLevel = level.coerceIn(0, 10)
                            app.prefs.solarSensorLevel = solarSensorLevel
                            NativeEngine.nativeSetSolarSensorLevel(solarSensorLevel)
                        },
                        onCheatsUpdated = {
                            menuRefreshTick++
                            reapplyCheats(showFeedback = true)
                        },
                        onSwitchCore = { newCore ->
                            coreType = newCore
                            app.prefs.defaultCoreId = newCore.id
                            toggleQuickMenu(false)
                            bootRomAndStartLoop(initialSlot = null)
                            showOsd("已切换核心: ${newCore.displayName}")
                        },
                        onResetGame = {
                            NativeEngine.nativeResetGame()
                            reapplyCheats(showFeedback = false)
                            toggleQuickMenu(false)
                            showOsd("游戏已重启")
                        },
                        onExitGame = {
                            finishAndSave()
                        }
                    )
                }

                // Top OSD Status Pill (visible in-game centered, or in right preview pane when QuickMenu is open)
                var renderedOsdText by remember { mutableStateOf("") }
                osdText?.let { renderedOsdText = it }
                AnimatedVisibility(
                    visible = osdText != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(if (quickMenuOpen) Alignment.TopEnd else Alignment.TopCenter)
                        .padding(top = 14.dp, end = if (quickMenuOpen) 16.dp else 0.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xCC0D1322))
                            .border(1.dp, Color(0x8838BDF8), RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(renderedOsdText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    private fun applyShaderSettings(sid: Int, cc: Int, blend: Float) {
        shaderId = sid
        colorCorrId = cc
        interframeBlend = blend
        app.prefs.defaultShaderId = sid
        app.prefs.colorCorrectionId = cc
        app.prefs.interframeBlend = blend
        NativeEngine.nativeSetShaderConfig(sid, cc, blend)
        glView.requestFrameRender()
    }

    private fun pushHd2dNativeConfig() {
        NativeEngine.nativeSetHd2dConfig(
            hd2dEnabled,
            hd2dParallax,
            hd2dBlur,
            hd2dBloom,
            hd2dLighting,
            hd2dDioramaTilt,
            hd2dDynamicLights,
            hd2dWaterFx
        )
        syncMotionControllerConfig()
        hd2dMultiLayerActive = NativeEngine.nativeIsHd2dMultiLayerActive()
        hd2dDebugSummary = NativeEngine.nativeGetHd2dDebugSummary()
        glView.requestFrameRender()
    }

    private fun applyHd2dPreset(preset: Hd2dPreset) {
        hd2dEnabled = preset.enabled
        hd2dPresetId = preset.id
        hd2dParallax = preset.parallax
        hd2dBlur = preset.blur
        hd2dBloom = preset.bloom
        hd2dLighting = preset.lighting
        hd2dDioramaTilt = preset.tilt
        hd2dDynamicLights = preset.dynamicLights
        hd2dWaterFx = preset.waterFx
        app.prefs.applyHd2dPreset(preset)
        pushHd2dNativeConfig()
        showOsd("HD-2D: ${preset.label}")
    }

    private fun applyHd2dCustom(
        par: Float,
        blur: Float,
        bloom: Float,
        light: Float,
        tilt: Float,
        dynLights: Float,
        waterFx: Float
    ) {
        val wasDisabled = !hd2dEnabled
        hd2dEnabled = true
        hd2dPresetId = Hd2dPreset.CUSTOM.id
        hd2dParallax = par.coerceIn(0f, 1f)
        hd2dBlur = blur.coerceIn(0f, 1f)
        hd2dBloom = bloom.coerceIn(0f, 1f)
        hd2dLighting = light.coerceIn(0f, 1f)
        hd2dDioramaTilt = tilt.coerceIn(0f, 1f)
        hd2dDynamicLights = dynLights.coerceIn(0f, 1f)
        hd2dWaterFx = waterFx.coerceIn(0f, 1f)
        app.prefs.hd2dEnabled = true
        app.prefs.hd2dPresetId = Hd2dPreset.CUSTOM.id
        app.prefs.hd2dParallax = hd2dParallax
        app.prefs.hd2dBlur = hd2dBlur
        app.prefs.hd2dBloom = hd2dBloom
        app.prefs.hd2dLighting = hd2dLighting
        app.prefs.hd2dDioramaTilt = hd2dDioramaTilt
        app.prefs.hd2dDynamicLights = hd2dDynamicLights
        app.prefs.hd2dWaterFx = hd2dWaterFx
        pushHd2dNativeConfig()
        if (wasDisabled) showOsd("已开启自定义 HD-2D 视差光效")
    }

    private fun applyGyroConfig(enabled: Boolean, sensitivity: Float, invertZ: Boolean, rumble: Boolean) {
        gyroEnabled = enabled
        gyroSensitivity = sensitivity.coerceIn(MotionTiltSolver.MIN_GYRO_SENSITIVITY, MotionTiltSolver.MAX_GYRO_SENSITIVITY)
        gyroInvertZ = invertZ
        rumbleEnabled = rumble
        app.prefs.gyroEnabled = gyroEnabled
        app.prefs.gyroSensitivity = gyroSensitivity
        app.prefs.gyroInvertZ = gyroInvertZ
        app.prefs.rumbleEnabled = rumbleEnabled
        if (!rumbleEnabled) {
            stopVibrator()
        }
        syncMotionControllerConfig()
    }

    private fun syncAdaptiveHapticsConfig() {
        val hasNativeRumbleCart = (motionCartType == MotionCartridgeType.GYRO_AND_RUMBLE ||
            motionCartType == MotionCartridgeType.RUMBLE_ONLY)
        NativeEngine.nativeSetAdaptiveHapticsConfig(
            enabled = rumbleEnabled && adaptiveHapticsEnabled,
            intensity = adaptiveHapticsIntensity,
            suppressForNativeCart = hasNativeRumbleCart
        )
    }

    private fun applyAdaptiveHapticsConfig(enabled: Boolean, intensity: Float) {
        adaptiveHapticsEnabled = enabled
        adaptiveHapticsIntensity = intensity.coerceIn(0.2f, 1.0f)
        app.prefs.adaptiveHapticsEnabled = adaptiveHapticsEnabled
        app.prefs.adaptiveHapticsIntensity = adaptiveHapticsIntensity
        syncAdaptiveHapticsConfig()
    }

    private fun syncMotionControllerConfig() {
        motionController.setConfig(
            gyroEnabled = gyroEnabled,
            sensitivity = gyroSensitivity,
            invertZ = gyroInvertZ,
            hd2dEnabled = hd2dEnabled,
            isSpinGame = (motionCartType == MotionCartridgeType.GYRO_AND_RUMBLE)
        )
    }

    private fun recenterGyroWithFeedback() {
        motionController.recenter()
        glView.requestFrameRender()
        showOsd("陀螺仪视角已居中校准")
    }

    @Suppress("DEPRECATION")
    private fun resolveVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun stopVibrator() {
        if (lastRumbleStrength > 0 || continuousRumbleActive) {
            vibrator?.cancel()
            lastRumbleStrength = 0
            continuousRumbleActive = false
        }
    }

    private fun processRumbleState(packed: Int) {
        if (!rumbleEnabled) {
            stopVibrator()
            return
        }
        val now = System.currentTimeMillis()
        val pkt = RumblePacketCodec.decode(packed)
        if (pkt != null) {
            val strength8 = pkt.maxStrength8
            if (pkt.isOneShot) {
                continuousRumbleActive = false
                if (strength8 > 0) {
                    triggerRumblePulse(strength8, pkt.durationMs, now, continuous = false)
                }
            } else {
                if (strength8 <= 0) {
                    stopVibrator()
                    return
                }
                if (!continuousRumbleActive || kotlin.math.abs(strength8 - lastRumbleStrength) > 32 || (now - lastRumbleTriggerMs) >= 120L) {
                    triggerRumblePulse(strength8, pkt.durationMs, now, continuous = true)
                }
            }
        } else if (continuousRumbleActive && lastRumbleStrength > 0 && (now - lastRumbleTriggerMs) >= 120L) {
            triggerRumblePulse(lastRumbleStrength, 180L, now, continuous = true)
        }
    }

    private fun triggerRumblePulse(strength8: Int, durationMs: Long, nowMs: Long, continuous: Boolean) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val amp = if (v.hasAmplitudeControl()) {
            strength8.coerceIn(36, 255)
        } else {
            VibrationEffect.DEFAULT_AMPLITUDE
        }
        v.vibrate(VibrationEffect.createOneShot(durationMs.coerceIn(20L, 220L), amp))
        continuousRumbleActive = continuous
        lastRumbleStrength = if (continuous) strength8 else 0
        lastRumbleTriggerMs = nowMs
    }

    private fun applyBezelSetting(bid: Int) {
        bezelId = bid
        app.prefs.defaultBezelId = bid
        NativeEngine.nativeSetBezelStyle(bid)
        glView.requestFrameRender()
    }

    private fun loadCustomBezelIfPresent() {
        val path = app.prefs.customBezelPath ?: return
        val f = File(path)
        if (!f.exists()) return
        runCatching {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            val raw = BitmapFactory.decodeFile(path, opts) ?: return
            val bmp = if (raw.config == Bitmap.Config.ARGB_8888) raw else raw.copy(Bitmap.Config.ARGB_8888, false).also { raw.recycle() }
            val buf = ByteBuffer.allocate(bmp.byteCount)
            bmp.copyPixelsToBuffer(buf)
            NativeEngine.nativeSetCustomBezelRgba(buf.array(), bmp.width, bmp.height)
            bmp.recycle()
        }
    }

    private fun bootRomAndStartLoop(initialSlot: Int?) {
        stopEmuThread()
        Thread {
            runCatching {
                val romFile = playableRomFile ?: app.romScanner.preparePlayableRomFile(romEntry).also { playableRomFile = it }
                val soPath = NativeEngine.resolveCoreSoPath(this, coreType)
                val coreOk = NativeEngine.nativeLoadCore(soPath)
                if (!coreOk) {
                    runOnUiThread { showOsd("核心加载失败: ${coreType.displayName}") }
                    return@Thread
                }
                val srmPath = app.saveManager.getSrmPath(romEntry.romId)
                val romOk = NativeEngine.nativeLoadRom(romFile.absolutePath, srmPath, app.prefs.skipBios)
                if (!romOk) {
                    runOnUiThread { showOsd("ROM 加载失败: ${romEntry.fileName}") }
                    return@Thread
                }

                if (initialSlot != null) {
                    app.saveManager.loadSlot(romEntry.romId, initialSlot)
                }

                val applied = app.cheatManager.applyActiveCheatsToEngine(romEntry, autoApplyCheats)
                runOnUiThread {
                    val baseOsd = when {
                        motionCartType == MotionCartridgeType.GYRO_AND_RUMBLE && coreType == GbaCoreType.GPSP ->
                            "提示：转转瓦力欧请切换 mGBA 核心以启用原生陀螺仪"
                        motionCartType != MotionCartridgeType.NONE ->
                            "已激活${motionCartType.label} · ${viewportRect.summaryLabel}"
                        applied > 0 ->
                            "${viewportRect.summaryLabel} · 已自动应用 $applied 项金手指"
                        else ->
                            viewportRect.summaryLabel
                    }
                    showOsd(baseOsd)
                }
                glView.postDelayed({ motionController.recenter() }, 250L)
                startEmuThread()
            }.onFailure { err ->
                runOnUiThread { showOsd("启动出错: ${err.message}") }
            }
        }.start()
    }

    private fun startEmuThread() {
        if (emuRunning.get()) return
        emuRunning.set(true)
        emuThread = Thread {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY)
            val fps = NativeEngine.nativeGetTargetFps().takeIf { it > 10.0 } ?: 59.7275
            val frameNs = (1_000_000_000.0 / fps).toLong()
            var nextTick = System.nanoTime()
            var frameCount = 0

            while (emuRunning.get()) {
                if (quickMenuOpen) {
                    Thread.sleep(16)
                    nextTick = System.nanoTime()
                    continue
                }

                if (isRewinding) {
                    if (NativeEngine.nativeStepRewind()) {
                        glView.requestFrameRender()
                    }
                    Thread.sleep(55)
                    nextTick = System.nanoTime()
                    continue
                }

                // Compute final input mask including X/Y -> Turbo A/B when enabled
                val effectiveMask = if (blockGameInput) {
                    0
                } else {
                    var mask = gamepadMapper.currentLibretroMask()
                    if (app.prefs.turboXYEnabled && (frameCount % 6) < 3) {
                        if ((mask and RetroButton.X) != 0) mask = mask or RetroButton.A
                        if ((mask and RetroButton.Y) != 0) mask = mask or RetroButton.B
                    }
                    mask
                }
                NativeEngine.nativeSetInputMask(effectiveMask)
                motionController.pushToNativeEngine()

                NativeEngine.nativeStepFrame()
                processRumbleState(NativeEngine.nativeConsumeRumbleState())
                glView.requestFrameRender()
                frameCount++
                if (frameCount % 15 == 0) {
                    NativeEngine.nativePushRewindSnapshot()
                }

                nextTick += frameNs
                val sleepNs = nextTick - System.nanoTime()
                if (sleepNs > 1_000_000L) {
                    Thread.sleep(sleepNs / 1_000_000L, (sleepNs % 1_000_000L).toInt())
                } else if (sleepNs < -frameNs * 4) {
                    nextTick = System.nanoTime()
                }
            }
        }.apply {
            name = "GbaEmuLoop"
            start()
        }
    }

    private fun stopEmuThread() {
        emuRunning.set(false)
        emuThread?.join(500)
        emuThread = null
    }

    private fun toggleQuickMenu(open: Boolean) {
        if (open) app.uiSfx.playConfirm() else app.uiSfx.playBack()
        quickMenuOpen = open
        NativeEngine.nativeSetPaused(open)
        if (open) {
            stopVibrator()
            hd2dMultiLayerActive = NativeEngine.nativeIsHd2dMultiLayerActive()
            hd2dDebugSummary = NativeEngine.nativeGetHd2dDebugSummary()
            menuCursor = when (menuSection) {
                1 -> ShaderCatalog.shaders.indexOfFirst { it.id == shaderId }.coerceAtLeast(0)
                2 -> 0
                3 -> ShaderCatalog.bezels.indexOfFirst { it.id == bezelId }.coerceAtLeast(0)
                else -> 0
            }
            menuRefreshTick++
        } else {
            gamepadMapper.reset()
            hotkeyManager.reset()
            blockGameInput = false
        }
        glView.requestFrameRender()
    }

    private fun performQuickSave(slot: Int) {
        val ok = app.saveManager.saveSlot(romEntry.romId, slot)
        if (ok) app.uiSfx.playConfirm() else app.uiSfx.playBack()
        val label = if (slot < 0) "自动槽" else "槽位 ${slot + 1}"
        showOsd(if (ok) "已即时存档 [$label]" else "存档失败")
    }

    private fun performQuickLoad(slot: Int) {
        val label = if (slot < 0) "自动槽" else "槽位 ${slot + 1}"
        val ok = app.saveManager.loadSlot(romEntry.romId, slot)
        if (ok) {
            app.uiSfx.playConfirm()
            val count = app.cheatManager.applyActiveCheatsToEngine(romEntry, autoApplyCheats)
            val cheatSuffix = if (count > 0) " · 已续用 $count 项金手指" else ""
            showOsd("已读取 [$label]$cheatSuffix")
            menuRefreshTick++
            glView.requestFrameRender()
        } else {
            app.uiSfx.playBack()
            showOsd("[$label] 暂无存档或读档失败")
        }
    }

    private fun currentBaseTzOffsetMinutes(): Int {
        return TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000
    }

    private fun reapplyCheats(showFeedback: Boolean) {
        val count = app.cheatManager.applyActiveCheatsToEngine(romEntry, autoApplyCheats)
        if (showFeedback) {
            showOsd(if (count > 0) "已应用 $count 项金手指" else "已清空金手指注入")
        }
    }

    private fun showOsd(msg: String) {
        val mySeq = ++osdSeq
        osdText = msg
        glView.postDelayed({
            if (osdSeq == mySeq) osdText = null
        }, 2200)
    }

    private fun syncInputsAndHotkeys() {
        val tokens = gamepadMapper.currentAllPressedTokens()
        val eval = hotkeyManager.evaluate(tokens)

        eval.triggeredOneShot.forEach { action ->
            when (action) {
                HotkeyAction.QUICK_SAVE -> performQuickSave(currentSlot)
                HotkeyAction.QUICK_LOAD -> performQuickLoad(currentSlot)
                HotkeyAction.SLOT_NEXT -> {
                    currentSlot = (currentSlot + 1) % 10
                    showOsd("当前存档槽：槽位 ${currentSlot + 1}")
                }
                HotkeyAction.SLOT_PREV -> {
                    currentSlot = (currentSlot + 9) % 10
                    showOsd("当前存档槽：槽位 ${currentSlot + 1}")
                }
                HotkeyAction.NEXT_SHADER -> {
                    val idx = ShaderCatalog.shaders.indexOfFirst { it.id == shaderId }.coerceAtLeast(0)
                    val next = ShaderCatalog.shaders[(idx + 1) % ShaderCatalog.shaders.size]
                    applyShaderSettings(next.id, colorCorrId, interframeBlend)
                    showOsd("滤镜: ${next.name}")
                }
                HotkeyAction.PREV_SHADER -> {
                    val idx = ShaderCatalog.shaders.indexOfFirst { it.id == shaderId }.coerceAtLeast(0)
                    val prev = ShaderCatalog.shaders[(idx - 1 + ShaderCatalog.shaders.size) % ShaderCatalog.shaders.size]
                    applyShaderSettings(prev.id, colorCorrId, interframeBlend)
                    showOsd("滤镜: ${prev.name}")
                }
                HotkeyAction.NEXT_BEZEL -> {
                    val idx = ShaderCatalog.bezels.indexOfFirst { it.id == bezelId }.coerceAtLeast(0)
                    val next = ShaderCatalog.bezels[(idx + 1) % ShaderCatalog.bezels.size]
                    applyBezelSetting(next.id)
                    showOsd("边框遮罩: ${next.name}")
                }
                HotkeyAction.QUICK_MENU -> toggleQuickMenu(!quickMenuOpen)
                else -> {}
            }
        }

        val ff = eval.activeHoldActions.contains(HotkeyAction.FAST_FORWARD)
        val rew = eval.activeHoldActions.contains(HotkeyAction.REWIND)
        NativeEngine.nativeSetFastForward(if (ff) 3 else 1)
        isRewinding = rew
        blockGameInput = eval.blockGameInput || quickMenuOpen
        if (blockGameInput) {
            NativeEngine.nativeSetInputMask(0)
        }
    }

    private fun handleQuickMenuKeyDown(keyCode: Int): Boolean {
        val swapAB = app.prefs.swapConfirmAB
        val confirmKey = if (swapAB) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
        val cancelKey = if (swapAB) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
        val specialTok = GamepadMapper.mapSpecialHotkeyToken(keyCode) ?: "KEY_$keyCode"
        val rcMenuTok = app.prefs.getDirectHotkeyBinding(HotkeyAction.QUICK_MENU.key, "RC")

        if (keyCode == cancelKey || keyCode == KeyEvent.KEYCODE_BACK || specialTok == rcMenuTok) {
            toggleQuickMenu(false)
            return true
        }

        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_L1 -> {
                menuSection = (menuSection + 5) % 6
                menuCursor = 0
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R1 -> {
                menuSection = (menuSection + 1) % 6
                menuCursor = 0
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> { moveMenuCursor(-1); return true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { moveMenuCursor(1); return true }
            KeyEvent.KEYCODE_DPAD_LEFT -> { handleMenuLeftRight(-1); return true }
            KeyEvent.KEYCODE_DPAD_RIGHT -> { handleMenuLeftRight(1); return true }
            confirmKey, KeyEvent.KEYCODE_ENTER -> { handleMenuConfirm(); return true }
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y -> {
                if (menuSection == 0) {
                    performQuickLoad(currentSlot)
                    toggleQuickMenu(false)
                    return true
                }
            }
        }
        return false
    }

    private fun moveMenuCursor(delta: Int) {
        when (menuSection) {
            0 -> {
                currentSlot = (currentSlot + delta * 2 + 10) % 10
            }
            1 -> {
                val n = ShaderCatalog.shaders.size
                menuCursor = (menuCursor + delta + n) % n
                val s = ShaderCatalog.shaders[menuCursor]
                applyShaderSettings(s.id, colorCorrId, interframeBlend)
            }
            2 -> {
                menuCursor = (menuCursor + delta + 14) % 14
            }
            3 -> {
                val n = ShaderCatalog.bezels.size
                menuCursor = (menuCursor + delta + n) % n
                val b = ShaderCatalog.bezels[menuCursor]
                applyBezelSetting(b.id)
            }
            4 -> {
                val deck = app.cheatManager.loadCheatDeck(romEntry)
                val total = deck.customCheats.size + deck.builtInGroups.sumOf { it.second.size }
                if (total > 0) menuCursor = (menuCursor + delta + total) % total
            }
            5 -> {
                val n = GbaCoreType.entries.size
                menuCursor = (menuCursor + delta + n) % n
            }
        }
    }

    private fun handleMenuLeftRight(delta: Int) {
        when (menuSection) {
            0 -> {
                currentSlot = (currentSlot + delta + 10) % 10
            }
            1 -> {
                val modes = ColorCorrectionMode.entries
                val next = modes[(modes.indexOfFirst { it.id == colorCorrId }.coerceAtLeast(0) + delta + modes.size) % modes.size]
                applyShaderSettings(shaderId, next.id, interframeBlend)
            }
            2 -> {
                when (menuCursor) {
                    0 -> {
                        val list = listOf(Hd2dPreset.OFF, Hd2dPreset.STANDARD, Hd2dPreset.DIORAMA, Hd2dPreset.CINEMA)
                        val cur = if (!hd2dEnabled) Hd2dPreset.OFF else Hd2dPreset.fromId(hd2dPresetId)
                        val idx = list.indexOf(cur).coerceAtLeast(0)
                        applyHd2dPreset(list[(idx + delta + list.size) % list.size])
                    }
                    1 -> applyHd2dCustom((hd2dParallax + delta * 0.05f).coerceIn(0f, 1f), hd2dBlur, hd2dBloom, hd2dLighting, hd2dDioramaTilt, hd2dDynamicLights, hd2dWaterFx)
                    2 -> applyHd2dCustom(hd2dParallax, (hd2dBlur + delta * 0.05f).coerceIn(0f, 1f), hd2dBloom, hd2dLighting, hd2dDioramaTilt, hd2dDynamicLights, hd2dWaterFx)
                    3 -> applyHd2dCustom(hd2dParallax, hd2dBlur, (hd2dBloom + delta * 0.05f).coerceIn(0f, 1f), hd2dLighting, hd2dDioramaTilt, hd2dDynamicLights, hd2dWaterFx)
                    4 -> applyHd2dCustom(hd2dParallax, hd2dBlur, hd2dBloom, (hd2dLighting + delta * 0.05f).coerceIn(0f, 1f), hd2dDioramaTilt, hd2dDynamicLights, hd2dWaterFx)
                    5 -> applyHd2dCustom(hd2dParallax, hd2dBlur, hd2dBloom, hd2dLighting, hd2dDioramaTilt, (hd2dDynamicLights + delta * 0.05f).coerceIn(0f, 1f), hd2dWaterFx)
                    6 -> applyHd2dCustom(hd2dParallax, hd2dBlur, hd2dBloom, hd2dLighting, hd2dDioramaTilt, hd2dDynamicLights, (hd2dWaterFx + delta * 0.05f).coerceIn(0f, 1f))
                    7 -> applyHd2dCustom(hd2dParallax, hd2dBlur, hd2dBloom, hd2dLighting, (hd2dDioramaTilt + delta * 0.05f).coerceIn(0f, 1f), hd2dDynamicLights, hd2dWaterFx)
                    8 -> applyGyroConfig(!gyroEnabled, gyroSensitivity, gyroInvertZ, rumbleEnabled)
                    9 -> applyGyroConfig(gyroEnabled, (gyroSensitivity + delta * 0.05f).coerceIn(MotionTiltSolver.MIN_GYRO_SENSITIVITY, MotionTiltSolver.MAX_GYRO_SENSITIVITY), gyroInvertZ, rumbleEnabled)
                    10 -> applyGyroConfig(gyroEnabled, gyroSensitivity, !gyroInvertZ, rumbleEnabled)
                    11 -> applyGyroConfig(gyroEnabled, gyroSensitivity, gyroInvertZ, !rumbleEnabled)
                    12 -> applyAdaptiveHapticsConfig(!adaptiveHapticsEnabled, adaptiveHapticsIntensity)
                    13 -> applyAdaptiveHapticsConfig(adaptiveHapticsEnabled, (adaptiveHapticsIntensity + delta * 0.05f).coerceIn(0.2f, 1.0f))
                }
            }
            3 -> {
                val nextMode = if (scalingMode == ScalingMode.AUTO_INTEGER) ScalingMode.MANUAL_3X else ScalingMode.AUTO_INTEGER
                scalingMode = nextMode
                app.prefs.scalingModeId = nextMode.id
                glView.updateScalingMode(nextMode)
            }
        }
    }

    private fun handleMenuConfirm() {
        when (menuSection) {
            0 -> {
                performQuickSave(currentSlot)
                menuRefreshTick++
            }
            2 -> {
                when (menuCursor) {
                    0 -> handleMenuLeftRight(1)
                    8 -> applyGyroConfig(!gyroEnabled, gyroSensitivity, gyroInvertZ, rumbleEnabled)
                    10 -> applyGyroConfig(gyroEnabled, gyroSensitivity, !gyroInvertZ, rumbleEnabled)
                    11 -> applyGyroConfig(gyroEnabled, gyroSensitivity, gyroInvertZ, !rumbleEnabled)
                    12 -> applyAdaptiveHapticsConfig(!adaptiveHapticsEnabled, adaptiveHapticsIntensity)
                    else -> recenterGyroWithFeedback()
                }
            }
            4 -> {
                val deck = app.cheatManager.loadCheatDeck(romEntry)
                val flat = deck.customCheats + deck.builtInGroups.flatMap { it.second }
                val target = flat.getOrNull(menuCursor) ?: return
                app.cheatManager.setCheatEnabled(romEntry.romId, target, !target.enabled)
                menuRefreshTick++
                reapplyCheats(showFeedback = true)
            }
            5 -> {
                val newCore = GbaCoreType.entries.getOrNull(menuCursor) ?: return
                coreType = newCore
                app.prefs.defaultCoreId = newCore.id
                toggleQuickMenu(false)
                bootRomAndStartLoop(initialSlot = null)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (quickMenuOpen) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && handleQuickMenuKeyDown(event.keyCode)) {
                return true
            }
            return super.dispatchKeyEvent(event)
        }
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            toggleQuickMenu(true)
            return true
        }
        val handled = when (event.action) {
            KeyEvent.ACTION_DOWN -> gamepadMapper.handleKeyDown(event.keyCode, event)
            KeyEvent.ACTION_UP -> gamepadMapper.handleKeyUp(event.keyCode)
            else -> false
        }
        if (handled) {
            syncInputsAndHotkeys()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (quickMenuOpen) return super.dispatchGenericMotionEvent(ev)
        if (gamepadMapper.handleMotionEvent(ev)) {
            syncInputsAndHotkeys()
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    private fun finishAndSave() {
        stopEmuThread()
        if (app.prefs.autoSaveOnExit) {
            app.saveManager.saveSlot(romEntry.romId, -1)
        }
        NativeEngine.nativeSaveSrm()
        val elapsedSec = ((System.currentTimeMillis() - sessionStartMs) / 1000L).coerceAtLeast(0L)
        app.userDb.recordPlaySession(romEntry.romId, elapsedSec)
        NativeEngine.nativeSetRtcOffsetHours(0, 0)
        NativeEngine.nativeUnloadRom()
        finish()
    }

    override fun onPause() {
        super.onPause()
        motionController.stop()
        stopVibrator()
        NativeEngine.nativeSetPaused(true)
        NativeEngine.nativeSaveSrm()
        glView.onPause()
    }

    override fun onResume() {
        super.onResume()
        glView.onResume()
        motionController.start()
        NativeEngine.nativeSetPaused(quickMenuOpen)
        glView.requestFrameRender()
    }

    override fun onDestroy() {
        motionController.stop()
        stopVibrator()
        stopEmuThread()
        NativeEngine.nativeSetRtcOffsetHours(0, 0)
        NativeEngine.nativeRelease()
        super.onDestroy()
    }
}
