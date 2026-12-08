package com.gbastudio.app.data

import android.content.Context
import android.content.SharedPreferences
import com.gbastudio.app.engine.KpaProfileMode
import com.gbastudio.app.input.MotionTiltSolver
import com.gbastudio.app.ui.theme.LauncherThemeId

enum class LauncherViewMode(val id: Int, val label: String) {
    COVER_FLOW(0, "3D 封面流"),
    STAGE_3D(1, "3D 实体卡带展台"),
    TILT_GRID(2, "3D 海报墙"),
    CINEMA(3, "影院视频橱窗");

    companion object {
        fun fromId(id: Int): LauncherViewMode = entries.firstOrNull { it.id == id } ?: STAGE_3D
    }
}

enum class TouchOverlayMode(val id: String, val label: String) {
    AUTO_HIDE("auto_hide", "连手柄自动隐藏"),
    ALWAYS_ON("always_on", "始终显示虚拟按键"),
    OFF("off", "隐藏虚拟按键");

    companion object {
        fun fromId(id: String?): TouchOverlayMode = entries.firstOrNull { it.id == id } ?: AUTO_HIDE
    }
}

enum class Hd2dPreset(
    val id: String,
    val label: String,
    val enabled: Boolean,
    val parallax: Float,
    val blur: Float,
    val bloom: Float,
    val lighting: Float,
    val tilt: Float,
    val dynamicLights: Float,
    val waterFx: Float
) {
    OFF("off", "关闭·原生", false, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    STANDARD("standard", "标准 HD-2D", true, 0.65f, 0.42f, 0.42f, 0.50f, 0.22f, 0.72f, 0.75f),
    DIORAMA("diorama", "强透视沙盘", true, 0.95f, 0.68f, 0.52f, 0.65f, 0.45f, 0.90f, 0.85f),
    CINEMA("cinema", "柔和光影", true, 0.45f, 0.34f, 0.62f, 0.62f, 0.16f, 0.85f, 0.90f),
    CUSTOM("custom", "自定义", true, 0.65f, 0.42f, 0.42f, 0.50f, 0.22f, 0.72f, 0.75f);

    companion object {
        fun fromId(id: String?): Hd2dPreset = entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("gba_studio_prefs", Context.MODE_PRIVATE)

    var romFolderUri: String?
        get() = prefs.getString("rom_folder_uri", null)
        set(value) = prefs.edit().putString("rom_folder_uri", value).apply()

    var videoFolderUri: String?
        get() = prefs.getString("video_folder_uri", null)
        set(value) = prefs.edit().putString("video_folder_uri", value).apply()

    var defaultCoreId: String
        get() = prefs.getString("default_core", "mgba") ?: "mgba"
        set(value) = prefs.edit().putString("default_core", value).apply()

    var defaultShaderId: Int
        get() = prefs.getInt("default_shader", 1) // LCD-Grid v2
        set(value) = prefs.edit().putInt("default_shader", value).apply()

    var colorCorrectionId: Int
        get() = prefs.getInt("color_correction", 2) // AGS-101
        set(value) = prefs.edit().putInt("color_correction", value).apply()

    var interframeBlend: Float
        get() = prefs.getFloat("interframe_blend", 0.25f)
        set(value) = prefs.edit().putFloat("interframe_blend", value).apply()

    var scalingModeId: String
        get() = prefs.getString("scaling_mode", "auto_integer") ?: "auto_integer"
        set(value) = prefs.edit().putString("scaling_mode", value).apply()

    var defaultBezelId: Int
        get() = prefs.getInt("default_bezel", 1) // GBA Indigo
        set(value) = prefs.edit().putInt("default_bezel", value).apply()

    var customBezelPath: String?
        get() = prefs.getString("custom_bezel_path", null)
        set(value) = prefs.edit().putString("custom_bezel_path", value).apply()

    var autoApplyCheats: Boolean
        get() = prefs.getBoolean("auto_apply_cheats", true)
        set(value) = prefs.edit().putBoolean("auto_apply_cheats", value).apply()

    var autoSaveOnExit: Boolean
        get() = prefs.getBoolean("auto_save_on_exit", true)
        set(value) = prefs.edit().putBoolean("auto_save_on_exit", value).apply()

    var skipBios: Boolean
        get() = prefs.getBoolean("skip_bios", true)
        set(value) = prefs.edit().putBoolean("skip_bios", value).apply()

    var launcherViewMode: Int
        get() = prefs.getInt("launcher_view_mode", LauncherViewMode.STAGE_3D.id)
        set(value) = prefs.edit().putInt("launcher_view_mode", value).apply()

    var launcherThemeId: String
        get() = prefs.getString("launcher_theme_id", LauncherThemeId.POCKET_STAGE.id)
            ?: LauncherThemeId.POCKET_STAGE.id
        set(value) = prefs.edit().putString("launcher_theme_id", value).apply()

    var swapConfirmAB: Boolean
        get() = prefs.getBoolean("swap_confirm_ab", false)
        set(value) = prefs.edit().putBoolean("swap_confirm_ab", value).apply()

    var touchOverlayMode: String
        get() = prefs.getString("touch_overlay_mode", TouchOverlayMode.AUTO_HIDE.id) ?: TouchOverlayMode.AUTO_HIDE.id
        set(value) = prefs.edit().putString("touch_overlay_mode", value).apply()

    var hotkeyModifier: String
        get() = prefs.getString("hotkey_modifier", "SELECT") ?: "SELECT"
        set(value) = prefs.edit().putString("hotkey_modifier", value).apply()

    var kpaProfileMode: String
        get() = prefs.getString("kpa_profile_mode", KpaProfileMode.AUTO.id) ?: KpaProfileMode.AUTO.id
        set(value) = prefs.edit().putString("kpa_profile_mode", value).apply()

    var kpaProfileInitialized: Boolean
        get() = prefs.getBoolean("kpa_profile_initialized", false)
        set(value) = prefs.edit().putBoolean("kpa_profile_initialized", value).apply()

    var kpaDirectHotkeysEnabled: Boolean
        get() = prefs.getBoolean("kpa_direct_hotkeys", true)
        set(value) = prefs.edit().putBoolean("kpa_direct_hotkeys", value).apply()

    var turboXYEnabled: Boolean
        get() = prefs.getBoolean("turbo_xy_enabled", true)
        set(value) = prefs.edit().putBoolean("turbo_xy_enabled", value).apply()

    var keepSaveDataOnLoadState: Boolean
        get() = prefs.getBoolean("keep_sram_on_load_state", true)
        set(value) = prefs.edit().putBoolean("keep_sram_on_load_state", value).apply()

    var runAheadFrames: Int
        get() = prefs.getInt("run_ahead_frames", 0).coerceIn(0, 2)
        set(value) = prefs.edit().putInt("run_ahead_frames", value.coerceIn(0, 2)).apply()

    var rtcOffsetHours: Int
        get() = prefs.getInt("rtc_offset_hours", 0).coerceIn(-12, 12)
        set(value) = prefs.edit().putInt("rtc_offset_hours", value.coerceIn(-12, 12)).apply()

    var solarSensorLevel: Int
        get() = prefs.getInt("solar_sensor_level", 0).coerceIn(0, 10)
        set(value) = prefs.edit().putInt("solar_sensor_level", value.coerceIn(0, 10)).apply()

    var gyroEnabled: Boolean
        get() = prefs.getBoolean("gyro_enabled", true)
        set(value) = prefs.edit().putBoolean("gyro_enabled", value).apply()

    var gyroSensitivity: Float
        get() = prefs.getFloat("gyro_sensitivity", 1.0f).coerceIn(MotionTiltSolver.MIN_GYRO_SENSITIVITY, MotionTiltSolver.MAX_GYRO_SENSITIVITY)
        set(value) = prefs.edit().putFloat("gyro_sensitivity", value.coerceIn(MotionTiltSolver.MIN_GYRO_SENSITIVITY, MotionTiltSolver.MAX_GYRO_SENSITIVITY)).apply()

    var gyroInvertZ: Boolean
        get() = prefs.getBoolean("gyro_invert_z", false)
        set(value) = prefs.edit().putBoolean("gyro_invert_z", value).apply()

    var rumbleEnabled: Boolean
        get() = prefs.getBoolean("rumble_enabled", true)
        set(value) = prefs.edit().putBoolean("rumble_enabled", value).apply()

    var adaptiveHapticsEnabled: Boolean
        get() = prefs.getBoolean("adaptive_haptics_enabled", true)
        set(value) = prefs.edit().putBoolean("adaptive_haptics_enabled", value).apply()

    var adaptiveHapticsIntensity: Float
        get() = prefs.getFloat("adaptive_haptics_intensity", 0.65f).coerceIn(0.2f, 1.0f)
        set(value) = prefs.edit().putFloat("adaptive_haptics_intensity", value.coerceIn(0.2f, 1.0f)).apply()

    var hd2dEnabled: Boolean
        get() = prefs.getBoolean("hd2d_enabled", true)
        set(value) = prefs.edit().putBoolean("hd2d_enabled", value).apply()

    var hd2dPresetId: String
        get() = prefs.getString("hd2d_preset_id", Hd2dPreset.STANDARD.id) ?: Hd2dPreset.STANDARD.id
        set(value) = prefs.edit().putString("hd2d_preset_id", value).apply()

    var hd2dParallax: Float
        get() = prefs.getFloat("hd2d_parallax", Hd2dPreset.STANDARD.parallax).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat("hd2d_parallax", value.coerceIn(0f, 1f)).apply()

    var hd2dBlur: Float
        get() = prefs.getFloat("hd2d_blur", Hd2dPreset.STANDARD.blur).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat("hd2d_blur", value.coerceIn(0f, 1f)).apply()

    var hd2dBloom: Float
        get() = prefs.getFloat("hd2d_bloom", Hd2dPreset.STANDARD.bloom).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat("hd2d_bloom", value.coerceIn(0f, 1f)).apply()

    var hd2dLighting: Float
        get() = prefs.getFloat("hd2d_lighting", Hd2dPreset.STANDARD.lighting).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat("hd2d_lighting", value.coerceIn(0f, 1f)).apply()

    var hd2dDioramaTilt: Float
        get() = prefs.getFloat("hd2d_diorama_tilt", Hd2dPreset.STANDARD.tilt).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat("hd2d_diorama_tilt", value.coerceIn(0f, 1f)).apply()

    var hd2dDynamicLights: Float
        get() = prefs.getFloat("hd2d_dynamic_lights", Hd2dPreset.STANDARD.dynamicLights).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat("hd2d_dynamic_lights", value.coerceIn(0f, 1f)).apply()

    var hd2dWaterFx: Float
        get() = prefs.getFloat("hd2d_water_fx", Hd2dPreset.STANDARD.waterFx).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat("hd2d_water_fx", value.coerceIn(0f, 1f)).apply()

    fun applyHd2dPreset(preset: Hd2dPreset) {
        prefs.edit()
            .putString("hd2d_preset_id", preset.id)
            .putBoolean("hd2d_enabled", preset.enabled)
            .putFloat("hd2d_parallax", preset.parallax)
            .putFloat("hd2d_blur", preset.blur)
            .putFloat("hd2d_bloom", preset.bloom)
            .putFloat("hd2d_lighting", preset.lighting)
            .putFloat("hd2d_diorama_tilt", preset.tilt)
            .putFloat("hd2d_dynamic_lights", preset.dynamicLights)
            .putFloat("hd2d_water_fx", preset.waterFx)
            .apply()
    }

    var uiSfxEnabled: Boolean
        get() = prefs.getBoolean("ui_sfx_enabled", true)
        set(value) = prefs.edit().putBoolean("ui_sfx_enabled", value).apply()

    var previewVideoAudioEnabled: Boolean
        get() = prefs.getBoolean("preview_video_audio_enabled", false)
        set(value) = prefs.edit().putBoolean("preview_video_audio_enabled", value).apply()

    var pmImagesZipUri: String?
        get() = prefs.getString("pm_images_zip_uri", null)
        set(value) = prefs.edit().putString("pm_images_zip_uri", value).apply()

    var pmVideoZipUri: String?
        get() = prefs.getString("pm_video_zip_uri", null)
        set(value) = prefs.edit().putString("pm_video_zip_uri", value).apply()

    var mergeGameVersions: Boolean
        get() = prefs.getBoolean("merge_game_versions", true)
        set(value) = prefs.edit().putBoolean("merge_game_versions", value).apply()

    fun getPreferredGroupVersion(groupKey: String): String? {
        return prefs.getString("group_ver_$groupKey", null)
    }

    fun setPreferredGroupVersion(groupKey: String, romId: String) {
        prefs.edit().putString("group_ver_$groupKey", romId).apply()
    }

    fun getAllPreferredGroupVersions(): Map<String, String> {
        val result = HashMap<String, String>()
        prefs.all.forEach { (k, v) ->
            if (k.startsWith("group_ver_") && v is String && v.isNotBlank()) {
                result[k.removePrefix("group_ver_")] = v
            }
        }
        return result
    }

    fun getHotkeyBinding(actionKey: String, defaultTrigger: String): String {
        return prefs.getString("hk_$actionKey", defaultTrigger) ?: defaultTrigger
    }

    fun setHotkeyBinding(actionKey: String, trigger: String) {
        prefs.edit().putString("hk_$actionKey", trigger).apply()
    }

    fun getDirectHotkeyBinding(actionKey: String, defaultTrigger: String): String {
        return prefs.getString("dhk_$actionKey", defaultTrigger) ?: defaultTrigger
    }

    fun setDirectHotkeyBinding(actionKey: String, trigger: String) {
        prefs.edit().putString("dhk_$actionKey", trigger).apply()
    }

    fun applyKpaGoldenDefaults() {
        prefs.edit()
            .putInt("default_shader", 11) // LCD-4x KPA Golden Grid
            .putInt("color_correction", 2) // AGS-101 vivid backlight
            .putFloat("interframe_blend", 0.22f)
            .putString("scaling_mode", "auto_integer") // 960x640 -> exact 4x integer
            .putInt("default_bezel", 10) // KPA Navy Blue (when using 3x boxed mode)
            .putString("touch_overlay_mode", TouchOverlayMode.OFF.id)
            .putBoolean("kpa_direct_hotkeys", true)
            .putBoolean("turbo_xy_enabled", true)
            .putBoolean("kpa_profile_initialized", true)
            .apply()
    }
}
