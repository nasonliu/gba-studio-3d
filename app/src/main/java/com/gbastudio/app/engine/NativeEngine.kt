package com.gbastudio.app.engine

import android.content.Context
import android.content.res.AssetManager

enum class GbaCoreType(val id: String, val displayName: String, val soFileName: String, val summary: String) {
    MGBA("mgba", "mGBA（推荐·精准高兼容）", "libmgba_libretro_android.so", "精确度最高，内置 HLE BIOS，完美兼容大多数正版、改版与汉化 ROM"),
    GPSP("gpsp", "gpSP（极速·低功耗）", "libgpsp_libretro_android.so", "动态重编译极速运行，适合低功耗长续航与百款大改版"),
    VBAM("vbam", "VBA-M（经典备选）", "libvbam_libretro_android.so", "经典 VisualBoyAdvance-M 核心，兼容特定老牌改版");

    companion object {
        fun fromId(id: String?): GbaCoreType = entries.firstOrNull { it.id == id } ?: MGBA
    }
}

object NativeEngine {
    init {
        System.loadLibrary("gbastudio_native")
    }

    fun resolveCoreSoPath(context: Context, coreType: GbaCoreType): String {
        return "${context.applicationInfo.nativeLibraryDir}/${coreType.soFileName}"
    }

    external fun nativeInit(assetManager: AssetManager, systemDir: String, saveDir: String)
    external fun nativeLoadCore(coreSoPath: String): Boolean
    external fun nativeLoadRom(romPath: String, srmPath: String, skipBios: Boolean): Boolean
    external fun nativeUnloadRom()
    external fun nativeResetGame()

    external fun nativeSetInputMask(mask: Int)
    external fun nativeSetPaused(paused: Boolean)
    external fun nativeSetFastForward(multiplier: Int)
    external fun nativeStepFrame(): Boolean

    external fun nativeSaveState(statePath: String): Boolean
    external fun nativeLoadState(statePath: String): Boolean
    external fun nativeCaptureFrameRgba(): ByteArray?

    external fun nativePushRewindSnapshot(): Boolean
    external fun nativeStepRewind(): Boolean
    external fun nativeClearRewind()
    external fun nativeGetRewindCount(): Int
    external fun nativeSetRewindCapacity(maxSnapshots: Int)

    external fun nativeApplyCheats(codes: Array<String>)
    external fun nativeSaveSrm()

    external fun nativeOnSurfaceCreated()
    external fun nativeOnSurfaceChanged(width: Int, height: Int)
    external fun nativeOnSurfaceDestroyed()
    external fun nativeRenderFrame(
        viewX: Int,
        viewY: Int,
        viewW: Int,
        viewH: Int,
        surfaceW: Int,
        surfaceH: Int
    )

    external fun nativeSetShaderConfig(shaderId: Int, colorCorrection: Int, interframeBlend: Float)
    external fun nativeSetBezelStyle(bezelStyle: Int)
    external fun nativeSetCustomBezelRgba(rgba: ByteArray?, width: Int, height: Int)
    external fun nativeGetTargetFps(): Double
    external fun nativeSetKeepSramOnLoadState(keep: Boolean)
    external fun nativeSetRunAheadFrames(frames: Int)
    external fun nativeSetRtcOffsetHours(offsetHours: Int, baseTzOffsetMinutes: Int)
    external fun nativeSetSolarSensorLevel(level: Int)
    external fun nativeUpdateSensors(
        ax: Float,
        ay: Float,
        az: Float,
        gx: Float,
        gy: Float,
        gz: Float,
        illuminance: Float
    )
    external fun nativeConsumeRumbleState(): Int
    external fun nativeSetAdaptiveHapticsConfig(enabled: Boolean, intensity: Float, suppressForNativeCart: Boolean)
    external fun nativeSetHd2dConfig(
        enabled: Boolean,
        parallax: Float,
        blur: Float,
        bloom: Float,
        lighting: Float,
        dioramaTilt: Float,
        dynamicLights: Float,
        waterFx: Float
    )
    external fun nativeSetHd2dCamera(yaw: Float, pitch: Float)
    external fun nativeIsHd2dMultiLayerActive(): Boolean
    external fun nativeGetHd2dDebugSummary(): String
    external fun nativeRelease()
}
