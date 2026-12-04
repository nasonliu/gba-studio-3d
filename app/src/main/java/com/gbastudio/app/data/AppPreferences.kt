package com.gbastudio.app.data

import android.content.Context
import android.content.SharedPreferences
import com.gbastudio.app.engine.KpaProfileMode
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
