package com.gbastudio.app.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.LruCache
import com.gbastudio.app.ui.showcase3d.VoxelModel
import com.gbastudio.app.ui.showcase3d.VoxelModelCatalog
import kotlin.math.abs

/**
 * 16-bit 像素美术封面生成器：
 * 全程在 IntArray 像素缓冲区内完成有序 2×2 Bayer 抖动、透视地格、1px 深色轮廓、
 * 体素正投影精灵及点阵装饰带绘制，仅单次 setPixels + 近邻 4× 放大至 320×320，
 * 实现零 JNI 卡顿的锐利 GBA 像素画盒装质感。
 */
object PixelCoverGenerator {

    private const val PIXEL_SIZE = 80
    private const val OUT_SIZE = 320

    private val cache = LruCache<String, Bitmap>(128)

    private val bayer2x2 = arrayOf(
        intArrayOf(0, 2),
        intArrayOf(3, 1)
    )

    fun clearCache() {
        cache.evictAll()
    }

    fun peekHallPixelCover(
        voxelKey: String,
        title: String,
        subtitle: String,
        accentArgb: Int
    ): Bitmap? {
        val cacheKey = "hall|$voxelKey|$title|$subtitle|$accentArgb"
        return cache.get(cacheKey)?.takeIf { !it.isRecycled }
    }

    fun getHallPixelCover(
        voxelKey: String,
        title: String,
        subtitle: String,
        accentArgb: Int
    ): Bitmap {
        val cacheKey = "hall|$voxelKey|$title|$subtitle|$accentArgb"
        cache.get(cacheKey)?.let { if (!it.isRecycled) return it }

        val pixels = IntArray(PIXEL_SIZE * PIXEL_SIZE)
        val topCol = darken(accentArgb, 0.36f)
        val botCol = 0xFF0A0D16.toInt()
        fillDitheredBackdrop(pixels, topCol, botCol, accentArgb)
        fillPixelFloor(pixels, accentArgb, 58, 74)

        val model = VoxelModelCatalog.getModel(voxelKey)
        drawProjectedVoxelSprite(pixels, model, centerX = 40, centerY = 39, scale = 3)

        // Top dark header ribbon & accent divider line
        fillRect(pixels, 0, 0, PIXEL_SIZE, 10, darken(accentArgb, 0.20f))
        fillRect(pixels, 0, 10, PIXEL_SIZE, 11, accentArgb)

        drawMiniPixelHeader(pixels, subtitle, accentArgb)

        // 2px obsidian outer border + bright 4-corner pixels
        val borderCol = 0xFF1E293B.toInt()
        fillRect(pixels, 0, 0, PIXEL_SIZE, 2, borderCol)
        fillRect(pixels, 0, PIXEL_SIZE - 2, PIXEL_SIZE, PIXEL_SIZE, borderCol)
        fillRect(pixels, 0, 0, 2, PIXEL_SIZE, borderCol)
        fillRect(pixels, PIXEL_SIZE - 2, 0, PIXEL_SIZE, PIXEL_SIZE, borderCol)

        val cornerCol = brighten(accentArgb, 1.35f)
        fillRect(pixels, 1, 1, 5, 3, cornerCol)
        fillRect(pixels, PIXEL_SIZE - 5, 1, PIXEL_SIZE - 1, 3, cornerCol)
        fillRect(pixels, 1, PIXEL_SIZE - 3, 5, PIXEL_SIZE - 1, cornerCol)
        fillRect(pixels, PIXEL_SIZE - 5, PIXEL_SIZE - 3, PIXEL_SIZE - 1, PIXEL_SIZE - 1, cornerCol)

        val small = Bitmap.createBitmap(PIXEL_SIZE, PIXEL_SIZE, Bitmap.Config.ARGB_8888)
        small.setPixels(pixels, 0, PIXEL_SIZE, 0, 0, PIXEL_SIZE, PIXEL_SIZE)
        val out = Bitmap.createScaledBitmap(small, OUT_SIZE, OUT_SIZE, false)
        small.recycle()
        cache.put(cacheKey, out)
        return out
    }

    fun generatePixelGameCover(
        title: String,
        serial: String,
        isHack: Boolean,
        seriesHint: String = "",
        genreHint: MuseumGenre? = null
    ): Bitmap {
        val cacheKey = "game|$title|$serial|$isHack|$seriesHint|${genreHint?.id ?: ""}"
        cache.get(cacheKey)?.let { if (!it.isRecycled) return it }

        val hash = abs((title + serial).hashCode())
        val themeColors = intArrayOf(
            0xFF38BDF8.toInt(),
            0xFFF59E0B.toInt(),
            0xFFEC4899.toInt(),
            0xFF10B981.toInt(),
            0xFF8B5CF6.toInt(),
            0xFFEF4444.toInt()
        )
        val accent = if (isHack) 0xFFF59E0B.toInt() else themeColors[hash % themeColors.size]
        val pixels = IntArray(PIXEL_SIZE * PIXEL_SIZE)

        fillDitheredBackdrop(pixels, darken(accent, 0.42f), 0xFF090C14.toInt(), accent)
        fillPixelFloor(pixels, accent, 55, 76)

        val voxelKey = when {
            seriesHint.isNotBlank() -> "series:$seriesHint"
            genreHint != null -> "genre:${genreHint.id}"
            else -> "studio:${serial.ifBlank { title }}"
        }
        val model = VoxelModelCatalog.getModel(voxelKey)
        drawProjectedVoxelSprite(pixels, model, centerX = 44, centerY = 39, scale = 3)

        // Left GBA pixel spine stripe
        fillRect(pixels, 0, 0, 9, PIXEL_SIZE, 0xFF0B0F1A.toInt())
        fillRect(pixels, 9, 0, 10, PIXEL_SIZE, accent)

        // Hack pixel tag
        if (isHack) {
            fillRect(pixels, 13, 4, 42, 11, 0xFFF59E0B.toInt())
        }

        // Pixel outer border
        val borderCol = 0xFF1E293B.toInt()
        fillRect(pixels, 0, 0, PIXEL_SIZE, 2, borderCol)
        fillRect(pixels, 0, PIXEL_SIZE - 2, PIXEL_SIZE, PIXEL_SIZE, borderCol)
        fillRect(pixels, 0, 0, 2, PIXEL_SIZE, borderCol)
        fillRect(pixels, PIXEL_SIZE - 2, 0, PIXEL_SIZE, PIXEL_SIZE, borderCol)

        val small = Bitmap.createBitmap(PIXEL_SIZE, PIXEL_SIZE, Bitmap.Config.ARGB_8888)
        small.setPixels(pixels, 0, PIXEL_SIZE, 0, 0, PIXEL_SIZE, PIXEL_SIZE)
        val out = Bitmap.createScaledBitmap(small, OUT_SIZE, OUT_SIZE, false)
        small.recycle()

        // Overlay crisp title & AGB serial on bottom dark box band
        val outCanvas = Canvas(out)
        val chipPaint = Paint().apply {
            isAntiAlias = false
            color = Color.argb(215, 10, 14, 24)
        }
        outCanvas.drawRect(44f, 248f, OUT_SIZE - 12f, OUT_SIZE - 12f, chipPaint)
        val linePaint = Paint().apply { color = accent }
        outCanvas.drawRect(44f, 248f, OUT_SIZE - 12f, 251f, linePaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            isFakeBoldText = true
            setShadowLayer(2f, 2f, 2f, Color.BLACK)
        }
        val displayLine = title.trim().ifBlank { "GBA EDITION" }.take(13)
        outCanvas.drawText(displayLine, 54f, 278f, textPaint)

        val serPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brighten(accent, 1.3f)
            textSize = 14f
            isFakeBoldText = true
        }
        val tag = if (isHack) "HACK · ${serial.ifBlank { "GBA" }}" else "AGB-${serial.ifBlank { "HOME" }}"
        outCanvas.drawText(tag, 54f, 298f, serPaint)

        cache.put(cacheKey, out)
        return out
    }

    private fun fillRect(pixels: IntArray, x0: Int, y0: Int, x1: Int, y1: Int, col: Int) {
        val sx = x0.coerceIn(0, PIXEL_SIZE)
        val ex = x1.coerceIn(0, PIXEL_SIZE)
        val sy = y0.coerceIn(0, PIXEL_SIZE)
        val ey = y1.coerceIn(0, PIXEL_SIZE)
        for (y in sy until ey) {
            val rowOff = y * PIXEL_SIZE
            for (x in sx until ex) {
                pixels[rowOff + x] = col
            }
        }
    }

    private fun fillDitheredBackdrop(pixels: IntArray, topCol: Int, botCol: Int, accent: Int) {
        for (y in 0 until PIXEL_SIZE) {
            val t = y.toFloat() / (PIXEL_SIZE - 1).coerceAtLeast(1)
            val rowOff = y * PIXEL_SIZE
            for (x in 0 until PIXEL_SIZE) {
                val threshold = (bayer2x2[y and 1][x and 1] + 0.5f) / 4f
                val stepT = ((t * 5f + (threshold - 0.5f) * 0.45f).toInt().coerceIn(0, 5)) / 5f
                var col = lerpColor(topCol, botCol, stepT)
                if (y in 12..44 && ((x * 73 + y * 139) and 0x7F) == 17) {
                    col = lerpColor(col, brighten(accent, 1.5f), 0.72f)
                }
                pixels[rowOff + x] = col
            }
        }
    }

    private fun fillPixelFloor(pixels: IntArray, accent: Int, yStart: Int, yEnd: Int) {
        val lineCol = lerpColor(0xFF0A0D16.toInt(), accent, 0.38f)
        for (y in yStart until yEnd) {
            if ((y - yStart) % 4 == 0) {
                val rowOff = y * PIXEL_SIZE
                for (x in 2 until PIXEL_SIZE - 2) {
                    pixels[rowOff + x] = lineCol
                }
            }
        }
    }

    private fun drawProjectedVoxelSprite(
        pixels: IntArray,
        model: VoxelModel,
        centerX: Int,
        centerY: Int,
        scale: Int
    ) {
        val frontMost = HashMap<Long, Pair<Int, Int>>()
        for (c in model.cells) {
            val key = ((c.x + 64).toLong() shl 8) or (c.y + 64).toLong()
            val prev = frontMost[key]
            if (prev == null || c.z > prev.first) {
                frontMost[key] = c.z to c.colorArgb
            }
        }
        val outlineCol = 0xFF07090F.toInt()

        fun paintBlock(bx: Int, by: Int, col: Int, size: Int) {
            val px0 = centerX + bx * scale - size / 2
            val py0 = centerY - by * scale - size / 2
            for (dy in 0 until size) {
                val ty = py0 + dy
                if (ty !in 12 until PIXEL_SIZE - 1) continue
                val rowOff = ty * PIXEL_SIZE
                for (dx in 0 until size) {
                    val tx = px0 + dx
                    if (tx in 1 until PIXEL_SIZE - 1) {
                        pixels[rowOff + tx] = col
                    }
                }
            }
        }

        for ((k, _) in frontMost) {
            val vx = ((k shr 8) and 0xFF).toInt() - 64
            val vy = (k and 0xFF).toInt() - 64
            paintBlock(vx, vy, outlineCol, scale + 2)
        }
        for ((k, zCol) in frontMost) {
            val vx = ((k shr 8) and 0xFF).toInt() - 64
            val vy = (k and 0xFF).toInt() - 64
            paintBlock(vx, vy, zCol.second, scale)
        }
    }

    private fun drawMiniPixelHeader(pixels: IntArray, text: String, accent: Int) {
        val barCol = brighten(accent, 1.35f)
        val clean = text.trim().take(14)
        val totalW = clean.length * 4
        val startX = ((PIXEL_SIZE - totalW) / 2).coerceAtLeast(4)
        for (i in clean.indices) {
            val bx = startX + i * 4
            if (bx + 2 < PIXEL_SIZE - 3) {
                pixels[5 * PIXEL_SIZE + bx] = barCol
                pixels[4 * PIXEL_SIZE + bx + 1] = barCol
                pixels[6 * PIXEL_SIZE + bx + 1] = barCol
                pixels[5 * PIXEL_SIZE + bx + 2] = barCol
            }
        }
    }

    private fun lerpColor(a: Int, b: Int, t: Float): Int {
        val ar = (a shr 16) and 0xFF
        val ag = (a shr 8) and 0xFF
        val ab = a and 0xFF
        val br = (b shr 16) and 0xFF
        val bg = (b shr 8) and 0xFF
        val bb = b and 0xFF
        val r = (ar + (br - ar) * t).toInt().coerceIn(0, 255)
        val g = (ag + (bg - ag) * t).toInt().coerceIn(0, 255)
        val bl = (ab + (bb - ab) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }

    private fun darken(argb: Int, factor: Float): Int {
        val r = (((argb shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((argb shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun brighten(argb: Int, factor: Float): Int {
        val r = (((argb shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((argb shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
