package com.gbastudio.app.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ScalingMode(val id: String, val label: String, val description: String) {
    AUTO_INTEGER("auto_integer", "自动多倍点对点", "自动检测物理分辨率并居中取最大整数倍 (240×160 × N)，边缘由边框遮罩完美填充"),
    INTEGER_OVERSCAN("integer_overscan", "整数倍放大 (允许轻微裁边)", "如屏幕差少许像素即可达到更高整数倍，自动升一档并居中"),
    SHARP_3_2("sharp_3_2", "高清 3:2 撑满高度", "保持 GBA 原生 3:2 比例撑满高度并锐化像素边缘"),
    FULL_STRETCH("full_stretch", "全屏铺满", "拉伸至填满整个屏幕（不推荐，会改变 3:2 比例）"),
    MANUAL_1X("manual_1x", "手动 1× (240×160)", "原始 1:1 像素尺寸"),
    MANUAL_2X("manual_2x", "手动 2× (480×320)", "强制 2 倍整数点对点"),
    MANUAL_3X("manual_3x", "手动 3× (720×480)", "强制 3 倍整数点对点"),
    MANUAL_4X("manual_4x", "手动 4× (960×640)", "强制 4 倍整数点对点"),
    MANUAL_5X("manual_5x", "手动 5× (1200×800)", "强制 5 倍整数点对点"),
    MANUAL_6X("manual_6x", "手动 6× (1440×960)", "强制 6 倍整数点对点"),
    MANUAL_7X("manual_7x", "手动 7× (1680×1120)", "强制 7 倍整数点对点"),
    MANUAL_8X("manual_8x", "手动 8× (1920×1280)", "强制 8 倍整数点对点");

    companion object {
        fun fromId(id: String?): ScalingMode = entries.firstOrNull { it.id == id } ?: AUTO_INTEGER
    }
}

data class ViewportRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val scaleFactor: Int,
    val surfaceWidth: Int,
    val surfaceHeight: Int,
    val isPixelPerfect: Boolean,
    val summaryLabel: String
)

object ViewportCalculator {
    const val GBA_WIDTH = 240
    const val GBA_HEIGHT = 160

    fun calculate(surfaceWidth: Int, surfaceHeight: Int, mode: ScalingMode): ViewportRect {
        val sw = max(GBA_WIDTH, surfaceWidth)
        val sh = max(GBA_HEIGHT, surfaceHeight)

        val maxIntScale = max(1, min(sw / GBA_WIDTH, sh / GBA_HEIGHT))

        return when (mode) {
            ScalingMode.AUTO_INTEGER -> {
                buildIntegerRect(sw, sh, maxIntScale, "自动 ${maxIntScale}× 点对点")
            }

            ScalingMode.INTEGER_OVERSCAN -> {
                val nextScale = maxIntScale + 1
                // Allow overscan if the next integer scale fits within ~12% overflow
                val useScale = if (GBA_WIDTH * nextScale <= sw * 1.12 && GBA_HEIGHT * nextScale <= sh * 1.12) {
                    nextScale
                } else {
                    maxIntScale
                }
                buildIntegerRect(sw, sh, useScale, "高倍 ${useScale}× 点对点")
            }

            ScalingMode.MANUAL_1X -> buildClampedManual(sw, sh, 1)
            ScalingMode.MANUAL_2X -> buildClampedManual(sw, sh, 2)
            ScalingMode.MANUAL_3X -> buildClampedManual(sw, sh, 3)
            ScalingMode.MANUAL_4X -> buildClampedManual(sw, sh, 4)
            ScalingMode.MANUAL_5X -> buildClampedManual(sw, sh, 5)
            ScalingMode.MANUAL_6X -> buildClampedManual(sw, sh, 6)
            ScalingMode.MANUAL_7X -> buildClampedManual(sw, sh, 7)
            ScalingMode.MANUAL_8X -> buildClampedManual(sw, sh, 8)

            ScalingMode.SHARP_3_2 -> {
                val targetRatio = 3.0 / 2.0
                val screenRatio = sw.toDouble() / sh.toDouble()
                val vw: Int
                val vh: Int
                if (screenRatio >= targetRatio) {
                    vh = sh
                    vw = (sh * targetRatio).roundToInt()
                } else {
                    vw = sw
                    vh = (sw / targetRatio).roundToInt()
                }
                val vx = (sw - vw) / 2
                val vy = (sh - vh) / 2
                val isExact = (vw % GBA_WIDTH == 0 && vh % GBA_HEIGHT == 0 && vw / GBA_WIDTH == vh / GBA_HEIGHT)
                ViewportRect(
                    x = vx,
                    y = vy,
                    width = vw,
                    height = vh,
                    scaleFactor = if (isExact) vw / GBA_WIDTH else maxIntScale,
                    surfaceWidth = sw,
                    surfaceHeight = sh,
                    isPixelPerfect = isExact,
                    summaryLabel = "${sw}×${sh} · 3:2 满高 (${vw}×${vh})"
                )
            }

            ScalingMode.FULL_STRETCH -> {
                ViewportRect(
                    x = 0,
                    y = 0,
                    width = sw,
                    height = sh,
                    scaleFactor = maxIntScale,
                    surfaceWidth = sw,
                    surfaceHeight = sh,
                    isPixelPerfect = (sw % GBA_WIDTH == 0 && sh % GBA_HEIGHT == 0 && sw / GBA_WIDTH == sh / GBA_HEIGHT),
                    summaryLabel = "${sw}×${sh} · 全屏铺满"
                )
            }
        }
    }

    private fun buildClampedManual(sw: Int, sh: Int, requestedScale: Int): ViewportRect {
        val maxFit = max(1, min(sw / GBA_WIDTH, sh / GBA_HEIGHT))
        val effective = min(requestedScale, maxFit)
        return buildIntegerRect(sw, sh, effective, "手动 ${effective}× 点对点")
    }

    private fun buildIntegerRect(sw: Int, sh: Int, scale: Int, prefix: String): ViewportRect {
        val vw = GBA_WIDTH * scale
        val vh = GBA_HEIGHT * scale
        val vx = (sw - vw) / 2
        val vy = (sh - vh) / 2
        return ViewportRect(
            x = vx,
            y = vy,
            width = vw,
            height = vh,
            scaleFactor = scale,
            surfaceWidth = sw,
            surfaceHeight = sh,
            isPixelPerfect = true,
            summaryLabel = "${sw}×${sh} · ${prefix} (${vw}×${vh})"
        )
    }
}
