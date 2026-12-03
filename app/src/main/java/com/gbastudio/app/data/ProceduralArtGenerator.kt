package com.gbastudio.app.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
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

    fun generateCover(title: String, serial: String, isHack: Boolean): Bitmap {
        val series = SeriesCatalog.detectSeries(title, title, "", serial)
        val genre = MuseumTaxonomy.classifyGenre("", title)
        return PixelCoverGenerator.generatePixelGameCover(
            title = title,
            serial = serial,
            isHack = isHack,
            seriesHint = series,
            genreHint = genre
        )
    }

    fun generateBoxSpine(title: String, serial: String, isHack: Boolean): Bitmap {
        val w = 64
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val hash = abs((title + serial).hashCode())
        val pal = palettes[hash % palettes.size]

        canvas.drawColor(Color.rgb(20, 24, 38))
        val stripPaint = Paint().apply { color = if (isHack) 0xFFFFB300.toInt() else pal[0] }
        canvas.drawRect(0f, 0f, 10f, h.toFloat(), stripPaint)

        val gbaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal[2]
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.save()
        canvas.rotate(-90f, 26f, h - 18f)
        val label = title.trim().ifEmpty { "GAME BOY ADVANCE" }.take(18)
        canvas.drawText(label, 26f, h - 18f, gbaPaint)
        canvas.restore()

        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(serial.take(4).ifBlank { "GBA" }, 14f, 22f, tagPaint)
        return bmp
    }

    fun generateRetailBack(
        title: String,
        englishTitle: String,
        developer: String,
        releaseYear: String,
        genre: String,
        description: String,
        snapBitmap: Bitmap?
    ): Bitmap {
        val w = 320
        val h = 320
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        val canvas = Canvas(bmp)
        val hash = abs((title + englishTitle).hashCode())
        val pal = palettes[hash % palettes.size]

        val bgPaint = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.rgb(18, 22, 36), Color.rgb(10, 12, 20), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Header bar
        val hdrPaint = Paint().apply { color = pal[0] }
        canvas.drawRect(0f, 0f, w.toFloat(), 36f, hdrPaint)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText(title.take(18).ifBlank { "GBA EDITION" }, 14f, 24f, titlePaint)

        // Screenshot window in upper half
        val snapRect = RectF(18f, 48f, w - 18f, 186f)
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(34, 42, 62) }
        canvas.drawRoundRect(snapRect, 8f, 8f, framePaint)
        if (snapBitmap != null && !snapBitmap.isRecycled) {
            val inner = RectF(22f, 52f, w - 22f, 182f)
            canvas.drawBitmap(snapBitmap, null, inner, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            val noSnapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pal[2]
                textSize = 13f
                typeface = Typeface.MONOSPACE
            }
            canvas.drawText("GAME BOY ADVANCE", 88f, 122f, noSnapPaint)
        }

        // Description body
        val descPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(218, 226, 242)
            textSize = 12f
        }
        val body = description.ifBlank { englishTitle }.trim().ifBlank { "Nintendo Game Boy Advance Cartridge" }
        val lines = body.chunked(22).take(4)
        var y = 210f
        for (ln in lines) {
            canvas.drawText(ln, 18f, y, descPaint)
            y += 18f
        }

        // Footer specs strip
        val footPaint = Paint().apply { color = Color.rgb(26, 32, 48) }
        canvas.drawRect(0f, h - 34f, w.toFloat(), h.toFloat(), footPaint)
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal[2]
            textSize = 11f
            typeface = Typeface.MONOSPACE
        }
        val meta = listOf(developer.take(14), releaseYear, genre.take(10)).filter { it.isNotBlank() }.joinToString(" | ")
        canvas.drawText(meta.ifBlank { "GAME BOY ADVANCE" }, 14f, h - 13f, metaPaint)
        return bmp
    }
}
