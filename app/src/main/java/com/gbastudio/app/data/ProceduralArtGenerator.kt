package com.gbastudio.app.data

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs

object ProceduralArtGenerator {
    private val palettes = listOf(
        intArrayOf(0xFF4F46E5.toInt(), 0xFF1E1B4B.toInt(), 0xFF22D3EE.toInt()),
        intArrayOf(0xFF059669.toInt(), 0xFF064E3B.toInt(), 0xFFA7F3D0.toInt()),
        intArrayOf(0xFFDC2626.toInt(), 0xFF450A0A.toInt(), 0xFFFCA5A5.toInt()),
        intArrayOf(0xFF7C3AED.toInt(), 0xFF2E1065.toInt(), 0xFFF472B6.toInt()),
        intArrayOf(0xFFD97706.toInt(), 0xFF451A03.toInt(), 0xFFFDE68A.toInt()),
        intArrayOf(0xFF0284C7.toInt(), 0xFF082F49.toInt(), 0xFF7DD3FC.toInt())
    )

    fun extractDominantAccent(bmp: Bitmap?, fallbackArgb: Int = 0xFF3B82F6.toInt()): Int {
        if (bmp == null || bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return fallbackArgb
        val w = bmp.width
        val h = bmp.height
        var bestScore = -1f
        var bestCol = fallbackArgb
        val hsv = FloatArray(3)
        for (gy in 1..9) {
            val y = (h * gy / 10).coerceIn(0, h - 1)
            for (gx in 1..9) {
                val x = (w * gx / 10).coerceIn(0, w - 1)
                val px = bmp.getPixel(x, y)
                if (Color.alpha(px) < 128) continue
                Color.colorToHSV(px, hsv)
                val sat = hsv[1]
                val valB = hsv[2]
                // Favor vibrant mid-bright cover hues over pitch black or pure white paper margins
                if (valB < 0.16f || valB > 0.96f && sat < 0.12f) continue
                val score = sat * 2.4f + (1f - abs(valB - 0.58f)) * 0.7f
                if (score > bestScore) {
                    bestScore = score
                    bestCol = px
                }
            }
        }
        return bestCol
    }

    /**
     * Clean, modern GBA retail-inspired fallback box art for unmatched homebrew or hacks (zero voxels).
     */
    fun generateCover(title: String, serial: String, isHack: Boolean): Bitmap {
        val size = 384
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val hash = abs((title + serial).hashCode())
        val pal = palettes[hash % palettes.size]
        val accent = if (isHack) 0xFFF59E0B.toInt() else pal[0]
        val highlight = if (isHack) 0xFFFDE68A.toInt() else pal[2]

        // Rich studio background
        canvas.drawColor(Color.rgb(13, 17, 29))
        val glow = Paint().apply {
            shader = RadialGradient(
                size * 0.62f, size * 0.38f, size * 0.56f,
                intArrayOf(
                    Color.argb(110, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    Color.rgb(16, 20, 34)
                ),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), glow)

        // Subtle diagonal studio graphic stripes
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, Color.red(highlight), Color.green(highlight), Color.blue(highlight))
        }
        for (i in 0 until 4) {
            val top = 56f + i * 28f
            canvas.drawRect(78f, top, size - 24f, top + 6f, stripePaint)
        }

        // Authentic left GBA spine trim bar
        val spineW = 46f
        canvas.drawRect(0f, 0f, spineW, size.toFloat(), Paint().apply { color = Color.rgb(24, 29, 48) })
        canvas.drawRect(spineW - 3f, 0f, spineW, size.toFloat(), Paint().apply { color = accent })

        val vPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 232, 238, 250)
            textSize = 15f
            letterSpacing = 0.16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.save()
        canvas.rotate(-90f, 29f, size - 28f)
        canvas.drawText("GAME BOY ADVANCE", 29f, size - 28f, vPaint)
        canvas.restore()

        // Title plate
        val cleanTitle = title.trim().ifBlank { "GBA EDITION" }
        val lines = cleanTitle.chunked(12).take(3)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, Color.argb(180, 0, 0, 0))
        }
        var ty = 175f
        for (ln in lines) {
            canvas.drawText(ln, 68f, ty, titlePaint)
            ty += 34f
        }

        // Bottom AGB product code pill & Seal hint
        val tag = if (isHack) "MOD EDITION · ${serial.ifBlank { "GBA" }}" else "AGB-${serial.take(4).ifBlank { "HOME" }}"
        val pillRect = RectF(68f, size - 62f, 224f, size - 28f)
        canvas.drawRoundRect(pillRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 8, 12, 22) })
        canvas.drawRoundRect(pillRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = accent
        })
        canvas.drawText(
            tag,
            80f,
            size - 40f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = highlight
                textSize = 13f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        )

        // Authentic oval Seal at bottom-right
        val sealRect = RectF(size - 92f, size - 62f, size - 24f, size - 28f)
        canvas.drawOval(sealRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(212, 175, 55) })
        canvas.drawOval(
            RectF(sealRect.left + 3f, sealRect.top + 3f, sealRect.right - 3f, sealRect.bottom - 3f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(24, 28, 42) }
        )
        canvas.drawText(
            "STUDIO",
            sealRect.centerX() - 18f,
            sealRect.centerY() + 4f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(245, 215, 110)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
        )
        return bmp
    }

    /**
     * Generates an authentic glossy Nintendo AGB-002 cartridge vinyl label from the real box front art
     * with bottom vignette, gold Seal of Quality emblem, and printed serial product code.
     */
    fun generateCartridgeLabel(
        frontCover: Bitmap,
        snap: Bitmap?,
        title: String,
        serial: String,
        publisher: String,
        isHack: Boolean
    ): Bitmap {
        val w = 512
        val h = 280
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val srcBmp = if (!frontCover.isRecycled && frontCover.width > 0 && frontCover.height > 0) {
            frontCover
        } else {
            snap ?: generateCover(title, serial, isHack)
        }

        // Center-crop official cover art with a slight upward bias so logos/faces stay framed inside the label
        val targetAspect = w.toFloat() / h.toFloat()
        val srcW = srcBmp.width.toFloat()
        val srcH = srcBmp.height.toFloat()
        val srcAspect = srcW / srcH.coerceAtLeast(1f)
        val cropRect = if (srcAspect < targetAspect) {
            val cropH = (srcW / targetAspect).coerceAtMost(srcH)
            val top = ((srcH - cropH) * 0.34f).coerceIn(0f, srcH - cropH)
            Rect(0, top.toInt(), srcW.toInt(), (top + cropH).toInt())
        } else {
            val cropW = (srcH * targetAspect).coerceAtMost(srcW)
            val left = ((srcW - cropW) * 0.5f).coerceIn(0f, srcW - cropW)
            Rect(left.toInt(), 0, (left + cropW).toInt(), srcH.toInt())
        }

        val artPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(srcBmp, cropRect, RectF(0f, 0f, w.toFloat(), h.toFloat()), artPaint)

        // Subtle bottom scrim strip for printed serial & official gold Seal
        val scrimPaint = Paint().apply {
            shader = LinearGradient(
                0f, h - 54f, 0f, h.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.argb(195, 10, 12, 18)),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, h - 54f, w.toFloat(), h.toFloat(), scrimPaint)

        // Left printed ESRB-like mini spec square
        val ratingRect = RectF(14f, h - 38f, 34f, h - 12f)
        canvas.drawRoundRect(ratingRect, 2f, 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 245, 245, 247) })
        canvas.drawText(
            if (isHack) "H" else "E",
            ratingRect.centerX() - 4.5f,
            ratingRect.centerY() + 5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(18, 20, 26)
                textSize = 14f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )

        // Gold oval Seal emblem bottom-left next to rating
        val sealRect = RectF(42f, h - 36f, 92f, h - 13f)
        canvas.drawOval(sealRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(218, 182, 68) })
        canvas.drawOval(
            RectF(sealRect.left + 2.5f, sealRect.top + 2.5f, sealRect.right - 2.5f, sealRect.bottom - 2.5f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(252, 248, 232) }
        )
        canvas.drawText(
            "SEAL",
            sealRect.centerX() - 12f,
            sealRect.centerY() + 3.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 106, 20)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
        )

        // Bottom-right authentic AGB cartridge serial code
        val cleanSer = serial.uppercase().trim().take(4).ifBlank { "GBA0" }
        val codeText = if (isHack) "HACK-$cleanSer" else "AGB-$cleanSer-USA"
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 242, 245, 250)
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            setShadowLayer(2f, 0f, 1f, Color.BLACK)
        }
        canvas.drawText(codeText, w - 16f, h - 16f, codePaint)

        // Subtle publisher credit above code if space
        if (publisher.isNotBlank()) {
            val pubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(190, 224, 230, 240)
                textSize = 9.5f
                typeface = Typeface.SANS_SERIF
                textAlign = Paint.Align.RIGHT
                setShadowLayer(2f, 0f, 1f, Color.BLACK)
            }
            canvas.drawText(publisher.take(18), w - 16f, h - 31f, pubPaint)
        }

        // Crisp 2px semi-gloss label perimeter highlight
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(72, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f), 12f, 12f, rim)
        return bmp
    }

    /**
     * Produces a smooth normal-slope + AO relief map for the cartridge's molded
     * "GAME BOY ADVANCE" header recess so OpenGL ES 3.0 can shade plastic emboss lettering
     * in the exact cartridge shell material color.
     */
    fun generateCartHeaderEmbossTexture(): Bitmap {
        val w = 512
        val h = 128
        val maskBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(maskBmp)
        c.drawColor(Color.BLACK)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(170, 170, 170)
            style = Paint.Style.STROKE
            strokeWidth = 4f
            maskFilter = BlurMaskFilter(2.5f, BlurMaskFilter.Blur.NORMAL)
        }
        c.drawRoundRect(RectF(14f, 12f, w - 14f, h - 12f), 50f, 50f, borderPaint)

        val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 37f
            textScaleX = 1.15f
            letterSpacing = 0.05f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            maskFilter = BlurMaskFilter(1.6f, BlurMaskFilter.Blur.NORMAL)
        }
        c.drawText("GAME BOY ADVANCE", w / 2f, h / 2f + 13f, letterPaint)

        val srcPx = IntArray(w * h)
        maskBmp.getPixels(srcPx, 0, w, 0, 0, w, h)
        val heightBuf = FloatArray(w * h) { i -> (srcPx[i] and 0xFF) / 255f }

        val outPx = IntArray(w * h)
        for (y in 0 until h) {
            val yUp = (y - 1).coerceAtLeast(0)
            val yDn = (y + 1).coerceAtMost(h - 1)
            for (x in 0 until w) {
                val xLf = (x - 1).coerceAtLeast(0)
                val xRt = (x + 1).coerceAtMost(w - 1)
                val hVal = heightBuf[y * w + x]
                val dx = (heightBuf[y * w + xRt] - heightBuf[y * w + xLf]) * 2.2f
                val dy = (heightBuf[yDn * w + x] - heightBuf[yUp * w + x]) * 2.2f
                val nx = ((-dx * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val ny = ((-dy * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val embossH = (hVal * 255f).toInt().coerceIn(0, 255)
                outPx[y * w + x] = Color.argb(255, nx, ny, embossH)
            }
        }
        maskBmp.recycle()
        return Bitmap.createBitmap(outPx, w, h, Bitmap.Config.ARGB_8888)
    }

    fun generateBoxSpine(
        title: String,
        serial: String,
        isHack: Boolean,
        coverBitmap: Bitmap? = null
    ): Bitmap {
        val w = 128
        val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val hash = abs((title + serial).hashCode())
        val pal = palettes[hash % palettes.size]
        val accent = if (isHack) 0xFFF59E0B.toInt() else extractDominantAccent(coverBitmap, pal[0])

        val spineBg = Paint().apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), 0f,
                intArrayOf(
                    Color.rgb(22, 26, 38),
                    Color.rgb(34, 40, 56),
                    Color.rgb(18, 21, 32)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), spineBg)

        // Matching left accent stripe & subtle paper crease highlight
        canvas.drawRect(0f, 0f, 16f, h.toFloat(), Paint().apply { color = accent })
        canvas.drawRect(16f, 0f, 18f, h.toFloat(), Paint().apply { color = Color.argb(75, 255, 255, 255) })
        canvas.drawRect(w - 2f, 0f, w.toFloat(), h.toFloat(), Paint().apply { color = Color.argb(50, 255, 255, 255) })

        // Top GBA retail header block
        canvas.drawRect(0f, 0f, w.toFloat(), 84f, Paint().apply { color = accent })
        canvas.drawText(
            serial.take(4).ifBlank { "GBA" },
            24f,
            34f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        )
        canvas.drawText(
            if (isHack) "MOD EDITION" else "ADVANCE",
            24f,
            58f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(225, 255, 255, 255)
                textSize = 11f
                letterSpacing = 0.08f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )

        // Rotated crisp title along spine length
        val gbaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(244, 247, 252)
            textSize = 23f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(2f, 1f, 1f, Color.BLACK)
        }
        canvas.save()
        canvas.rotate(-90f, 74f, h - 72f)
        val label = title.trim().ifEmpty { "GAME BOY ADVANCE" }.take(20)
        canvas.drawText(label, 74f, h - 72f, gbaPaint)
        canvas.restore()

        // Bottom seal foot
        canvas.drawRect(16f, h - 46f, w.toFloat(), h.toFloat(), Paint().apply { color = Color.rgb(15, 18, 28) })
        canvas.drawText(
            "AGB-PAK",
            26f,
            h - 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 195, 206, 228)
                textSize = 12f
                typeface = Typeface.MONOSPACE
            }
        )
        return bmp
    }

    fun generateRetailBack(
        title: String,
        englishTitle: String,
        developer: String,
        releaseYear: String,
        genre: String,
        description: String,
        snapBitmap: Bitmap?,
        coverBitmap: Bitmap? = null
    ): Bitmap {
        val w = 512
        val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        val canvas = Canvas(bmp)
        val hash = abs((title + englishTitle).hashCode())
        val pal = palettes[hash % palettes.size]
        val accent = extractDominantAccent(coverBitmap, pal[0])

        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                Color.rgb(22, 26, 40),
                Color.rgb(11, 14, 22),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Header bar harmonized with box accent
        canvas.drawRect(0f, 0f, w.toFloat(), 58f, Paint().apply { color = accent })
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(2f, 0f, 1f, Color.argb(140, 0, 0, 0))
        }
        canvas.drawText(title.take(22).ifBlank { "GBA EDITION" }, 22f, 38f, titlePaint)

        // Crisp 3:2 gameplay snapshot showcase window
        val snapOuter = RectF(26f, 76f, w - 26f, 316f)
        canvas.drawRoundRect(snapOuter, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(36, 44, 66) })
        canvas.drawRoundRect(
            snapOuter, 12f, 12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.argb(90, 255, 255, 255)
            }
        )
        if (snapBitmap != null && !snapBitmap.isRecycled) {
            val inner = RectF(32f, 82f, w - 32f, 310f)
            canvas.drawBitmap(snapBitmap, null, inner, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            canvas.drawText(
                "GAME BOY ADVANCE",
                148f,
                204f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(180, 198, 226)
                    textSize = 20f
                    typeface = Typeface.MONOSPACE
                }
            )
        }

        // Description copy
        val descPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 228, 242)
            textSize = 18f
        }
        val body = description.ifBlank { englishTitle }.trim().ifBlank { "Nintendo Game Boy Advance Retail Cartridge" }
        val lines = body.chunked(24).take(4)
        var y = 348f
        for (ln in lines) {
            canvas.drawText(ln, 26f, y, descPaint)
            y += 26f
        }

        // Authentic retail barcode + metadata footer
        val footTop = h - 60f
        canvas.drawRect(0f, footTop, w.toFloat(), h.toFloat(), Paint().apply { color = Color.rgb(18, 22, 34) })
        val barRect = RectF(24f, footTop + 10f, 126f, h - 10f)
        canvas.drawRoundRect(barRect, 3f, 3f, Paint().apply { color = Color.WHITE })
        val barPaint = Paint().apply { color = Color.BLACK }
        var bx = barRect.left + 8f
        var step = 0
        while (bx < barRect.right - 8f) {
            val bw = if ((hash + step * 7) % 3 == 0) 4f else 2f
            canvas.drawRect(bx, barRect.top + 5f, bx + bw, barRect.bottom - 5f, barPaint)
            bx += bw + if (step % 2 == 0) 3f else 2f
            step++
        }

        val meta = listOf(developer.take(16), releaseYear, genre.take(12))
            .filter { it.isNotBlank() }
            .joinToString(" | ")
            .ifBlank { "GAME BOY ADVANCE" }
        canvas.drawText(
            meta,
            142f,
            h - 24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(176, 194, 224)
                textSize = 16f
                typeface = Typeface.MONOSPACE
            }
        )
        return bmp
    }
}
