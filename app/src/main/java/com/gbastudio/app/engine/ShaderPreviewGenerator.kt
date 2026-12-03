package com.gbastudio.app.engine

import android.graphics.Bitmap
import android.graphics.Color
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 为设置面板和快捷菜单中的每种 Shader 生成实时 4× 放大像素对比缩略图（纯 CPU 合成，一次缓存）。
 */
object ShaderPreviewGenerator {
    private const val SRC_W = 40
    private const val SRC_H = 24
    private const val SCALE = 4 // Matches KPA 4x crisp integer inspection!
    private const val OUT_W = SRC_W * SCALE // 160
    private const val OUT_H = SRC_H * SCALE // 96

    private val cache = ConcurrentHashMap<Int, Bitmap>()
    private val samplePixels: IntArray by lazy { buildSampleScene() }

    fun getPreview(shaderId: Int): Bitmap {
        return cache.getOrPut(shaderId) { renderPreview(shaderId) }
    }

    private fun buildSampleScene(): IntArray {
        val px = IntArray(SRC_W * SRC_H)
        for (y in 0 until SRC_H) {
            for (x in 0 until SRC_W) {
                var c = when {
                    y < 14 -> Color.rgb(72 + y * 5, 160 + y * 4, 245) // GBA bright sky
                    y == 14 -> Color.rgb(66, 204, 92) // Grass highlight edge
                    y < 21 -> Color.rgb(42, 148 + (y % 2) * 14, 72) // Turf
                    else -> if (((x + y) % 2) == 0) Color.rgb(122, 86, 56) else Color.rgb(98, 66, 44) // Earth checker
                }
                // Warm golden sun top-right
                val sunDx = x - 33
                val sunDy = y - 4
                if (sunDx * sunDx + sunDy * sunDy <= 5) {
                    c = Color.rgb(255, 224, 74)
                }
                // Distant diagonal mountain ridge (great for xBR vs pixel test)
                if (y in 9..13 && x in (20 - (y - 9))..(28 + (y - 9))) {
                    c = Color.rgb(94, 118, 168)
                }
                // Pixel hero silhouette on left-center (x=10..15, y=8..14)
                if (x in 11..14 && y in 8..10) c = Color.rgb(255, 212, 168) // face
                if (x in 11..14 && y == 7) c = Color.rgb(232, 48, 56) // cap
                if (x in 10..15 && y in 11..13) c = Color.rgb(46, 102, 232) // tunic
                if ((x == 11 || x == 14) && y == 14) c = Color.rgb(72, 42, 24) // boots
                px[y * SRC_W + x] = c
            }
        }
        return px
    }

    private fun renderPreview(shaderId: Int): Bitmap {
        val out = IntArray(OUT_W * OUT_H)
        val src = samplePixels

        for (oy in 0 until OUT_H) {
            val fy = oy.toFloat() / SCALE
            val sy = (oy / SCALE).coerceIn(0, SRC_H - 1)
            val subY = oy % SCALE // 0..3

            for (ox in 0 until OUT_W) {
                val fx = ox.toFloat() / SCALE
                val sx = (ox / SCALE).coerceIn(0, SRC_W - 1)
                val subX = ox % SCALE // 0..3

                val c = src[sy * SRC_W + sx]
                var r = Color.red(c) / 255f
                var g = Color.green(c) / 255f
                var b = Color.blue(c) / 255f

                when (shaderId) {
                    11 -> { // LCD-4x KPA Golden Grid
                        val edgeX = if (subX == 3) 0.72f else 1.04f
                        val edgeY = if (subY == 3) 0.70f else 1.04f
                        val tintR = if (subX == 0) 1.08f else 0.94f
                        val tintG = if (subX == 1) 1.08f else 0.94f
                        val tintB = if (subX == 2) 1.08f else 0.94f
                        r *= edgeX * edgeY * tintR
                        g *= edgeX * edgeY * tintG
                        b *= edgeX * edgeY * tintB
                    }
                    1, 3 -> { // LCD-Grid v2 / AGS-101
                        val gx = if (subX == 3) 0.78f else 1.02f
                        val gy = if (subY == 3) 0.78f else 1.02f
                        r *= gx * gy
                        g *= gx * gy
                        b *= gx * gy
                    }
                    2 -> { // LCD3x
                        val scan = if (subY == 3) 0.68f else 1.06f
                        r *= scan * if (subX == 0) 1.15f else 0.85f
                        g *= scan * if (subX == 1) 1.15f else 0.85f
                        b *= scan * if (subX == 2) 1.15f else 0.85f
                    }
                    4 -> { // AGB-001 muted reflective warm tint
                        val luma = r * 0.299f + g * 0.587f + b * 0.114f
                        r = (r * 0.68f + luma * 0.30f) * if (subX == 3 || subY == 3) 0.76f else 0.95f
                        g = (g * 0.70f + luma * 0.32f) * if (subX == 3 || subY == 3) 0.76f else 0.98f
                        b = (b * 0.58f + luma * 0.26f) * if (subX == 3 || subY == 3) 0.74f else 0.86f
                    }
                    5 -> { // Dot-Matrix round cells
                        val cx = (subX + 0.5f) / SCALE - 0.5f
                        val cy = (subY + 0.5f) / SCALE - 0.5f
                        val dist = max(0f, 1f - (cx * cx + cy * cy) * 2.2f)
                        val m = 0.55f + 0.55f * dist
                        r *= m; g *= m; b *= m
                    }
                    6, 7, 8 -> { // CRT Scanlines & Phosphor
                        val scan = 0.72f + 0.36f * cos((subY.toFloat() / SCALE) * Math.PI.toFloat() * 2f).let { (it + 1f) * 0.5f }
                        val triad = if (shaderId == 6) {
                            when (subX) {
                                0 -> floatArrayOf(1.12f, 0.90f, 0.90f)
                                1 -> floatArrayOf(0.90f, 1.12f, 0.90f)
                                2 -> floatArrayOf(0.90f, 0.90f, 1.12f)
                                else -> floatArrayOf(0.84f, 0.84f, 0.84f)
                            }
                        } else floatArrayOf(1f, 1f, 1f)
                        val vig = if (shaderId == 7) {
                            val nx = (ox.toFloat() / OUT_W - 0.5f) * 2f
                            val ny = (oy.toFloat() / OUT_H - 0.5f) * 2f
                            (1f - (nx * nx + ny * ny) * 0.22f).coerceIn(0.55f, 1f)
                        } else 1f
                        r *= scan * triad[0] * vig
                        g *= scan * triad[1] * vig
                        b *= scan * triad[2] * vig
                    }
                    9, 10 -> { // Sharp-Bilinear / xBR smooth diagonals
                        val sx1 = min(SRC_W - 1, sx + 1)
                        val sy1 = min(SRC_H - 1, sy + 1)
                        val wx = ((fx - sx) - 0.5f).coerceIn(-0.5f, 0.5f) + 0.5f
                        val wy = ((fy - sy) - 0.5f).coerceIn(-0.5f, 0.5f) + 0.5f
                        val sharpPow = if (shaderId == 10) 1.3f else 4.0f
                        val tx = if (wx < 0.5f) 0.5f * (2f * wx).pow(sharpPow) else 1f - 0.5f * (2f * (1f - wx)).pow(sharpPow)
                        val ty = if (wy < 0.5f) 0.5f * (2f * wy).pow(sharpPow) else 1f - 0.5f * (2f * (1f - wy)).pow(sharpPow)
                        val c00 = src[sy * SRC_W + sx]
                        val c10 = src[sy * SRC_W + sx1]
                        val c01 = src[sy1 * SRC_W + sx]
                        val c11 = src[sy1 * SRC_W + sx1]
                        r = bilerp(Color.red(c00), Color.red(c10), Color.red(c01), Color.red(c11), tx, ty) / 255f
                        g = bilerp(Color.green(c00), Color.green(c10), Color.green(c01), Color.green(c11), tx, ty) / 255f
                        b = bilerp(Color.blue(c00), Color.blue(c10), Color.blue(c01), Color.blue(c11), tx, ty) / 255f
                    }
                    else -> Unit // 0 Raw integer
                }

                out[oy * OUT_W + ox] = Color.rgb(
                    (r.coerceIn(0f, 1f) * 255f).toInt(),
                    (g.coerceIn(0f, 1f) * 255f).toInt(),
                    (b.coerceIn(0f, 1f) * 255f).toInt()
                )
            }
        }
        return Bitmap.createBitmap(out, OUT_W, OUT_H, Bitmap.Config.RGB_565)
    }

    private fun bilerp(c00: Int, c10: Int, c01: Int, c11: Int, tx: Float, ty: Float): Float {
        val top = c00 * (1f - tx) + c10 * tx
        val bot = c01 * (1f - tx) + c11 * tx
        return top * (1f - ty) + bot * ty
    }
}
