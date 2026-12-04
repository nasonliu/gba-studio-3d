package com.gbastudio.app.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Five KPA 960x640 (3:2)-native UI visual worlds, switchable live at runtime.
 */
enum class LauncherThemeId(
    val id: String,
    val displayName: String,
    val shortName: String,
    val tagline: String,
    val isLight: Boolean
) {
    POCKET_STAGE(
        id = "k1_pocket_stage",
        displayName = "K1 · 靛蓝舞台",
        shortName = "靛蓝舞台",
        tagline = "全屏 3:2 实机底幕 · 无框 3D 展台 · 5 卡大坞",
        isLight = false
    ),
    KYOTO_GALLERY(
        id = "k2_kyoto_gallery",
        displayName = "K2 · 京都画廊",
        shortName = "京都画廊",
        tagline = "暖棉纸浅色护眼 · 无底条大画框 · 美术馆铭牌",
        isLight = true
    ),
    POCKET_CAROUSEL(
        id = "k3_pocket_carousel",
        displayName = "K3 · 巨幕木马",
        shortName = "巨幕木马",
        tagline = "Switch 风中央 3D/实机巨卡 · 超大封面易读",
        isLight = false
    ),
    MINI_DECK(
        id = "k4_mini_deck",
        displayName = "K4 · 精密仪台",
        shortName = "精密仪台",
        tagline = "左侧 L1/R1 机械竖栏 · 安全橙焦点 · 工业遥测",
        isLight = false
    ),
    GBA_OS_LIST(
        id = "k5_gba_os_list",
        displayName = "K5 · 像素清单",
        shortName = "像素清单",
        tagline = "左 6 行高速十字键目录 · 右 3:2 实机与 3D 融合",
        isLight = false
    );

    companion object {
        fun fromId(id: String?): LauncherThemeId = entries.firstOrNull { it.id == id } ?: POCKET_STAGE
    }
}

/**
 * Semantic token palette for an entire Launcher UI surface, modals included.
 */
data class LauncherPalette(
    val bgCanvas: Color,
    val bgElevated: Color,
    val bgSubtle: Color,
    val bgDialog: Color,
    val borderSubtle: Color,
    val borderFocus: Color,
    val primary: Color,
    val onPrimary: Color,
    val ctaBg: Color,
    val onCta: Color,
    val secondaryAccent: Color,
    val tertiaryAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val keycapBg: Color,
    val keycapText: Color,
    val keycapBorder: Color,
    val cardRadiusDp: Int,
    val buttonRadiusDp: Int,
    val chipRadiusDp: Int,
    val isLight: Boolean,
    val usePixelDoubleBorder: Boolean,
    val useColoredAbxyCaps: Boolean,
    val displayFont: FontFamily
)

fun paletteFor(theme: LauncherThemeId): LauncherPalette = when (theme) {
    LauncherThemeId.POCKET_STAGE -> LauncherPalette(
        bgCanvas = Color(0xFF101426),
        bgElevated = Color(0xFF191F38),
        bgSubtle = Color(0xFF232A4A),
        bgDialog = Color(0xFF13182E),
        borderSubtle = Color(0xFF313A63),
        borderFocus = Color(0xFF8C92FF),
        primary = Color(0xFF5B5FEF),
        onPrimary = Color(0xFFFFFFFF),
        ctaBg = Color(0xFFD6333B),
        onCta = Color(0xFFFFFFFF),
        secondaryAccent = Color(0xFF2EE59D),
        tertiaryAccent = Color(0xFF818CF8),
        textPrimary = Color(0xFFF4F5FA),
        textSecondary = Color(0xFFB4BEE2),
        textMuted = Color(0xFF808CB8),
        keycapBg = Color(0xFF262E52),
        keycapText = Color(0xFFF4F5FA),
        keycapBorder = Color(0xFF475285),
        cardRadiusDp = 12,
        buttonRadiusDp = 20,
        chipRadiusDp = 10,
        isLight = false,
        usePixelDoubleBorder = false,
        useColoredAbxyCaps = true,
        displayFont = FontFamily.SansSerif
    )

    LauncherThemeId.KYOTO_GALLERY -> LauncherPalette(
        bgCanvas = Color(0xFFF4F1EA),
        bgElevated = Color(0xFFEBE6DC),
        bgSubtle = Color(0xFFE1DBCE),
        bgDialog = Color(0xFFFAF8F3),
        borderSubtle = Color(0xFFCFC8BA),
        borderFocus = Color(0xFFD93829),
        primary = Color(0xFFD93829),
        onPrimary = Color(0xFFFFFFFF),
        ctaBg = Color(0xFFD93829),
        onCta = Color(0xFFFFFFFF),
        secondaryAccent = Color(0xFFA16207),
        tertiaryAccent = Color(0xFF0F766E),
        textPrimary = Color(0xFF18191D),
        textSecondary = Color(0xFF524E49),
        textMuted = Color(0xFF6B655D),
        keycapBg = Color(0xFFE2DDD2),
        keycapText = Color(0xFF18191D),
        keycapBorder = Color(0xFFBDB5A6),
        cardRadiusDp = 4,
        buttonRadiusDp = 4,
        chipRadiusDp = 4,
        isLight = true,
        usePixelDoubleBorder = false,
        useColoredAbxyCaps = false,
        displayFont = FontFamily.Serif
    )

    LauncherThemeId.POCKET_CAROUSEL -> LauncherPalette(
        bgCanvas = Color(0xFF11161F),
        bgElevated = Color(0xFF1A2230),
        bgSubtle = Color(0xFF242E42),
        bgDialog = Color(0xFF141A26),
        borderSubtle = Color(0xFF2E3A52),
        borderFocus = Color(0xFF29B6F6),
        primary = Color(0xFF29B6F6),
        onPrimary = Color(0xFF04131C),
        ctaBg = Color(0xFF29B6F6),
        onCta = Color(0xFF04131C),
        secondaryAccent = Color(0xFFFFC107),
        tertiaryAccent = Color(0xFF7DD3FC),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFA9BBD1),
        textMuted = Color(0xFF75879E),
        keycapBg = Color(0xFF242E42),
        keycapText = Color(0xFFF1F5F9),
        keycapBorder = Color(0xFF3E4F6B),
        cardRadiusDp = 14,
        buttonRadiusDp = 22,
        chipRadiusDp = 12,
        isLight = false,
        usePixelDoubleBorder = false,
        useColoredAbxyCaps = false,
        displayFont = FontFamily.SansSerif
    )

    LauncherThemeId.MINI_DECK -> LauncherPalette(
        bgCanvas = Color(0xFF141518),
        bgElevated = Color(0xFF1C1E23),
        bgSubtle = Color(0xFF262930),
        bgDialog = Color(0xFF16181D),
        borderSubtle = Color(0xFF333842),
        borderFocus = Color(0xFFFF5500),
        primary = Color(0xFFFF5500),
        onPrimary = Color(0xFF0E0F11),
        ctaBg = Color(0xFFFF5500),
        onCta = Color(0xFF0E0F11),
        secondaryAccent = Color(0xFFF5B700),
        tertiaryAccent = Color(0xFFE6E8EC),
        textPrimary = Color(0xFFF0F2F5),
        textSecondary = Color(0xFFA8AFB9),
        textMuted = Color(0xFF78808C),
        keycapBg = Color(0xFF24272E),
        keycapText = Color(0xFFF0F2F5),
        keycapBorder = Color(0xFF454B57),
        cardRadiusDp = 4,
        buttonRadiusDp = 4,
        chipRadiusDp = 3,
        isLight = false,
        usePixelDoubleBorder = false,
        useColoredAbxyCaps = false,
        displayFont = FontFamily.Monospace
    )

    LauncherThemeId.GBA_OS_LIST -> LauncherPalette(
        bgCanvas = Color(0xFF0E162B),
        bgElevated = Color(0xFF15213E),
        bgSubtle = Color(0xFF1E2E54),
        bgDialog = Color(0xFF101933),
        borderSubtle = Color(0xFF324A80),
        borderFocus = Color(0xFFFFB830),
        primary = Color(0xFFFFB830),
        onPrimary = Color(0xFF0E162B),
        ctaBg = Color(0xFF34D399),
        onCta = Color(0xFF061B14),
        secondaryAccent = Color(0xFFFFB830),
        tertiaryAccent = Color(0xFFF43F5E),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFADBEF0),
        textMuted = Color(0xFF7C92BF),
        keycapBg = Color(0xFF1C2B4F),
        keycapText = Color(0xFFF8FAFC),
        keycapBorder = Color(0xFF4260A1),
        cardRadiusDp = 4,
        buttonRadiusDp = 4,
        chipRadiusDp = 4,
        isLight = false,
        usePixelDoubleBorder = true,
        useColoredAbxyCaps = false,
        displayFont = FontFamily.Monospace
    )
}

val LocalLauncherThemeId = staticCompositionLocalOf { LauncherThemeId.POCKET_STAGE }
val LocalLauncherPalette = staticCompositionLocalOf { paletteFor(LauncherThemeId.POCKET_STAGE) }

private fun srgbChannel(v: Float): Double {
    val d = v.toDouble()
    return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
}

fun relativeLuminance(color: Color): Double {
    return 0.2126 * srgbChannel(color.red) +
        0.7152 * srgbChannel(color.green) +
        0.0722 * srgbChannel(color.blue)
}

fun contrastRatio(fg: Color, bg: Color): Double {
    val l1 = relativeLuminance(fg)
    val l2 = relativeLuminance(bg)
    val hi = max(l1, l2)
    val lo = min(l1, l2)
    return (hi + 0.05) / (lo + 0.05)
}
