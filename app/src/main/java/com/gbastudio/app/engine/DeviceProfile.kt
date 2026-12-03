package com.gbastudio.app.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.view.InputDevice
import android.view.WindowManager

enum class KpaProfileMode(val id: String, val label: String) {
    AUTO("auto", "自动检测设备"),
    FORCE_ON("force_on", "强制开启 KPA 专属优化"),
    OFF("off", "关闭 KPA 专属优化");

    companion object {
        fun fromId(id: String?): KpaProfileMode = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class DeviceProfile(
    val isKonkrPocketAdvance: Boolean,
    val isCompact3To2: Boolean,
    val hasAnalogSticks: Boolean,
    val totalRamMb: Int,
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val modelSummary: String,
    val recommendedCacheKb: Int,
    val recommendedRewindSnapshots: Int,
    val recommendedDefaultShaderId: Int
)

object DeviceProfileDetector {
    fun evaluate(
        manufacturer: String,
        brand: String,
        model: String,
        device: String,
        product: String,
        screenWidthPx: Int,
        screenHeightPx: Int,
        totalRamMb: Int,
        hasAnalogStick: Boolean,
        overrideMode: KpaProfileMode
    ): DeviceProfile {
        val longEdge = maxOf(screenWidthPx, screenHeightPx)
        val shortEdge = minOf(screenWidthPx, screenHeightPx)
        val isExactly960x640 = (longEdge == 960 && shortEdge == 640)
        val isRatio3To2 = shortEdge > 0 && kotlin.math.abs((longEdge.toFloat() / shortEdge.toFloat()) - 1.5f) < 0.06f

        val sig = "$manufacturer $brand $model $device $product".uppercase()
        val matchedByHardwareId = sig.contains("KONKR") ||
            sig.contains("POCKET ADVANCE") ||
            sig.contains("POCKET_ADVANCE") ||
            sig.contains("KPA")

        val isKpa = when (overrideMode) {
            KpaProfileMode.FORCE_ON -> true
            KpaProfileMode.OFF -> false
            KpaProfileMode.AUTO -> matchedByHardwareId || (isExactly960x640 && !hasAnalogStick)
        }

        val isCompact3To2 = isKpa || (isRatio3To2 && longEdge <= 1080)
        val cacheKb = if (totalRamMb in 1..3500) 20 * 1024 else if (isKpa) 24 * 1024 else 48 * 1024
        val rewindCap = if (totalRamMb in 1..3500) 80 else 120
        val defaultShader = if (isKpa) 11 else 1 // 11 = LCD-4x KPA Golden Grid, 1 = LCD-Grid v2

        val label = buildString {
            if (isKpa) append("KONKR Pocket Advance") else append(model.ifBlank { "Android Device" })
            append(" (${longEdge}×${shortEdge}")
            if (totalRamMb > 0) append(", ${totalRamMb / 1024.0}".let { s ->
                val gb = ((totalRamMb + 512) / 1024)
                ", ${gb}GB RAM"
            })
            append(")")
        }

        return DeviceProfile(
            isKonkrPocketAdvance = isKpa,
            isCompact3To2 = isCompact3To2,
            hasAnalogSticks = hasAnalogStick && !isKpa,
            totalRamMb = totalRamMb,
            screenWidthPx = longEdge,
            screenHeightPx = shortEdge,
            modelSummary = label,
            recommendedCacheKb = cacheKb,
            recommendedRewindSnapshots = rewindCap,
            recommendedDefaultShaderId = defaultShader
        )
    }

    fun detectFromContext(context: Context, overrideMode: KpaProfileMode): DeviceProfile {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            wm.maximumWindowMetrics.bounds
        } else {
            val dm = context.resources.displayMetrics
            android.graphics.Rect(0, 0, dm.widthPixels, dm.heightPixels)
        }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val ramMb = (memInfo.totalMem / (1024L * 1024L)).toInt()

        var hasAnalog = false
        for (id in InputDevice.getDeviceIds()) {
            val dev = InputDevice.getDevice(id) ?: continue
            val isGamepad = (dev.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (dev.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (isGamepad && dev.getMotionRange(android.view.MotionEvent.AXIS_Z) != null) {
                hasAnalog = true
                break
            }
        }

        return evaluate(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            model = Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            product = Build.PRODUCT.orEmpty(),
            screenWidthPx = bounds.width(),
            screenHeightPx = bounds.height(),
            totalRamMb = ramMb,
            hasAnalogStick = hasAnalog,
            overrideMode = overrideMode
        )
    }
}
