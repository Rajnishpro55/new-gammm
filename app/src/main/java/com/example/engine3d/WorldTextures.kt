package com.example.engine3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.model.OutfitPreset

object WorldTextures {

    fun uploadBitmapToTexture(bitmap: Bitmap, repeat: Boolean = false): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
        return texId
    }

    /**
     * Generates a razor-sharp sporty jersey chest texture matching Rajnish's blue-and-white shirt
     * with "RAJNISH JOSHI" printed boldly on the front & back plus sporty red "99" accents!
     */
    fun createShirtTexture(outfit: OutfitPreset, playerName: String): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val baseColor = outfit.previewHex
        c.drawColor(baseColor)

        // Crisp white sporty raglan side panels matching Rajnish's real t-shirt!
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (outfit == OutfitPreset.RAJNISH_BLUE) Color.parseColor("#F5F8FF") else Color.argb(230, 255, 255, 255)
        }
        c.drawRoundRect(RectF(-60f, -20f, 118f, 340f), 90f, 160f, panelPaint)
        c.drawRoundRect(RectF(394f, -20f, 572f, 340f), 90f, 160f, panelPaint)

        // Collar curve
        val collarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 0, 0, 0)
            style = Paint.Style.STROKE
            strokeWidth = 22f
        }
        c.drawArc(RectF(130f, -65f, 382f, 75f), 0f, 180f, false, collarPaint)

        // Subtle red/gold sporty badge bar
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF453A")
        }
        c.drawRoundRect(RectF(62f, 168f, 450f, 300f), 28f, 28f, stripePaint)

        val innerBar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D152E")
        }
        c.drawRoundRect(RectF(72f, 178f, 440f, 290f), 22f, 22f, innerBar)

        val rawName = playerName.trim().uppercase().ifBlank { "RAJNISH JOSHI" }
        val lines = rawName.split(" ").filter { it.isNotBlank() }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        if (lines.size >= 2) {
            textPaint.textSize = 54f
            c.drawText(lines[0].take(11), size / 2f, 228f, textPaint)
            textPaint.textSize = 44f
            textPaint.color = Color.parseColor("#FFD54F")
            c.drawText(lines.drop(1).joinToString(" ").take(12), size / 2f, 274f, textPaint)
        } else {
            textPaint.textSize = if (rawName.length > 8) 48f else 62f
            c.drawText(rawName.take(12), size / 2f, 252f, textPaint)
        }

        // Sporty red "99" echo just like Rajnish's real t-shirt!
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF5252")
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = 112f
        }
        c.drawText("99", size / 2f, 418f, numPaint)

        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 5f
            typeface = numPaint.typeface
            textAlign = Paint.Align.CENTER
            textSize = 112f
        }
        c.drawText("99", size / 2f, 418f, outlinePaint)

        return bmp
    }

    /**
     * Generates glowing neon rooftop/facade billboards for EVERY building in Rajnish Joshi City!
     */
    fun createBuildingSignTexture(title: String, subtitle: String, bgStartHex: String, bgEndHex: String, accentHex: String): Bitmap {
        val w = 512
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                Color.parseColor(bgStartHex),
                Color.parseColor(bgEndHex),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRoundRect(RectF(6f, 6f, w - 6f, h - 6f), 22f, 22f, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(accentHex)
            style = Paint.Style.STROKE
            strokeWidth = 12f
        }
        c.drawRoundRect(RectF(10f, 10f, w - 10f, h - 10f), 20f, 20f, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(8f, 0f, 3f, Color.BLACK)
        }
        c.drawText(title, w / 2f, 118f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(accentHex)
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText(subtitle, w / 2f, 186f, subPaint)

        return bmp
    }

    /**
     * Generates a crisp lit glass skyscraper window grid facade texture.
     */
    fun createWindowFacadeTexture(isNight: Boolean): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(if (isNight) Color.parseColor("#18213B") else Color.parseColor("#3B4D6B"))

        val litWarm = Paint().apply { color = Color.parseColor("#FFE082") }
        val litCool = Paint().apply { color = Color.parseColor("#80D8FF") }
        val darkWin = Paint().apply { color = if (isNight) Color.parseColor("#0D1324") else Color.parseColor("#26354E") }

        val cols = 4
        val rows = 4
        val pad = 10f
        val cellW = size.toFloat() / cols
        val cellH = size.toFloat() / rows

        for (r in 0 until rows) {
            for (col in 0 until cols) {
                val hash = (r * 31 + col * 17) % 10
                val p = when {
                    isNight && hash < 4 -> litWarm
                    isNight && hash == 5 -> litCool
                    !isNight && hash < 3 -> litCool
                    else -> darkWin
                }
                val x0 = col * cellW + pad
                val y0 = r * cellH + pad
                c.drawRoundRect(RectF(x0, y0, (col + 1) * cellW - pad, (r + 1) * cellH - pad), 4f, 4f, p)
            }
        }
        return bmp
    }
}
