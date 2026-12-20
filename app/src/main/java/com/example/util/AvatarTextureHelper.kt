package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import com.example.R
import com.example.model.SkinTone
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

data class FaceColorPalette(
    val skinRgb: FloatArray,
    val hairRgb: FloatArray
)

object AvatarTextureHelper {
    private const val TEX_SIZE = 512

    fun loadFaceTextureBitmap(
        context: Context,
        customFaceFile: File,
        skinTone: SkinTone
    ): Bitmap {
        if (customFaceFile.exists() && customFaceFile.length() > 0L) {
            val decoded = BitmapFactory.decodeFile(customFaceFile.absolutePath)
            if (decoded != null) {
                return composeSeamless3DFaceTexture(decoded, skinTone, isDefault = false)
            }
        }
        val defaultBmp = BitmapFactory.decodeResource(context.resources, R.drawable.img_rajnish_face)
        return if (defaultBmp != null) {
            composeSeamless3DFaceTexture(defaultBmp, skinTone, isDefault = true)
        } else {
            createFallbackSmiley(skinTone)
        }
    }

    /**
     * Samples matching skin & hair RGB directly from the face texture so the sculpted 3D ears,
     * neck, back of head, and 3D hair cap blend seamlessly with the portrait!
     */
    fun sampleFacePalette(faceBitmap: Bitmap, fallbackSkin: SkinTone): FaceColorPalette {
        val w = faceBitmap.width.coerceAtLeast(1)
        val h = faceBitmap.height.coerceAtLeast(1)

        fun avgColor(cx: Float, cy: Float, radius: Int): IntArray {
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L
            val px = (cx * w).toInt()
            val py = (cy * h).toInt()
            for (dy in -radius..radius) {
                val y = (py + dy).coerceIn(0, h - 1)
                for (dx in -radius..radius) {
                    val x = (px + dx).coerceIn(0, w - 1)
                    val c = faceBitmap.getPixel(x, y)
                    rSum += Color.red(c)
                    gSum += Color.green(c)
                    bSum += Color.blue(c)
                    count++
                }
            }
            if (count == 0L) return intArrayOf(200, 160, 130)
            return intArrayOf((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
        }

        // Sample cheeks and forehead (reliable skin tone regions)
        val leftCheek = avgColor(0.30f, 0.56f, 8)
        val rightCheek = avgColor(0.70f, 0.56f, 8)
        val forehead = avgColor(0.50f, 0.24f, 8)
        val sr = (leftCheek[0] + rightCheek[0] + forehead[0]) / 3f
        val sg = (leftCheek[1] + rightCheek[1] + forehead[1]) / 3f
        val sb = (leftCheek[2] + rightCheek[2] + forehead[2]) / 3f

        val skinRgb = if (sr < 30f && sg < 30f && sb < 30f) {
            fallbackSkin.rgb.copyOf()
        } else {
            floatArrayOf(
                (sr / 255f).coerceIn(0.28f, 0.96f),
                (sg / 255f).coerceIn(0.22f, 0.92f),
                (sb / 255f).coerceIn(0.18f, 0.88f)
            )
        }

        // Sample hair near top center
        val topHair = avgColor(0.50f, 0.06f, 8)
        val hr = topHair[0] / 255f
        val hg = topHair[1] / 255f
        val hb = topHair[2] / 255f
        val hairLum = hr * 0.299f + hg * 0.587f + hb * 0.114f
        val hairRgb = if (hairLum < 0.45f) {
            floatArrayOf(hr.coerceIn(0.06f, 0.35f), hg.coerceIn(0.06f, 0.30f), hb.coerceIn(0.07f, 0.32f))
        } else {
            floatArrayOf(0.11f, 0.10f, 0.14f)
        }

        return FaceColorPalette(skinRgb = skinRgb, hairRgb = hairRgb)
    }

    fun saveCustomFaceFromUri(context: Context, uri: Uri, targetFile: File): Bitmap? {
        return runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null

            val rotation = context.contentResolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    when (ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                }.getOrDefault(0f)
            } ?: 0f

            val oriented = rotateBitmapIfNeeded(raw, rotation)
            val square = centerCropSquare(oriented, TEX_SIZE)
            FileOutputStream(targetFile).use { out ->
                square.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            if (oriented !== raw) raw.recycle()
            square
        }.getOrNull()
    }

    fun saveCustomFaceFromBitmap(bitmap: Bitmap, targetFile: File): Bitmap? {
        return runCatching {
            val square = centerCropSquare(bitmap, TEX_SIZE)
            FileOutputStream(targetFile).use { out ->
                square.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            square
        }.getOrNull()
    }

    /**
     * Produces a seamless, background-free 3D UV wrap texture:
     * - Recenter & align facial landmarks directly onto the SculptedHeadMeshBuilder relief map.
     * - Sample actual cheek/forehead skin color from the photo and fill outer edges with it so
     *   the sides/back/jaw of the 3D head mesh blend seamlessly with ZERO wall/background box!
     * - Softly feather the elliptical face mask edges so there is no cutout line.
     */
    private fun composeSeamless3DFaceTexture(source: Bitmap, skinTone: SkinTone, isDefault: Boolean): Bitmap {
        val srcSquare = centerCropSquare(source, TEX_SIZE)
        val palette = sampleFacePalette(srcSquare, skinTone)
        val skinColor = Color.rgb(
            (palette.skinRgb[0] * 255f).toInt().coerceIn(0, 255),
            (palette.skinRgb[1] * 255f).toInt().coerceIn(0, 255),
            (palette.skinRgb[2] * 255f).toInt().coerceIn(0, 255)
        )

        val output = Bitmap.createBitmap(TEX_SIZE, TEX_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        // Base fill with sampled skin tone so sides/back/neck wrap cleanly with zero photo border
        canvas.drawColor(skinColor)

        // Prepare feathered face layer (strips background wall/cabinet/shirt collar corners!)
        val faceLayer = Bitmap.createBitmap(TEX_SIZE, TEX_SIZE, Bitmap.Config.ARGB_8888)
        val layerCanvas = Canvas(faceLayer)

        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (isDefault) {
            // In img_rajnish_face.png, the facial midline sits at u ≈ 0.525; shift gently left and
            // scale slightly so eyes/nose/lips lock precisely onto the 3D sculpted features!
            val matrix = Matrix()
            val scale = 1.035f
            val shiftX = -0.024f * TEX_SIZE
            val shiftY = 0.008f * TEX_SIZE
            matrix.postTranslate(-TEX_SIZE * 0.5f, -TEX_SIZE * 0.5f)
            matrix.postScale(scale, scale)
            matrix.postTranslate(TEX_SIZE * 0.5f + shiftX, TEX_SIZE * 0.5f + shiftY)
            layerCanvas.drawBitmap(srcSquare, matrix, imgPaint)
        } else {
            val srcRect = Rect(0, 0, srcSquare.width, srcSquare.height)
            val dstRect = Rect(0, 0, TEX_SIZE, TEX_SIZE)
            layerCanvas.drawBitmap(srcSquare, srcRect, dstRect, imgPaint)
        }

        // Apply smooth feathered radial oval mask (keeps cheeks, chin, eyes, brows, forehead;
        // smoothly fades out ears/room wall/cabinet/shirt corners into skin color!)
        val maskBitmap = Bitmap.createBitmap(TEX_SIZE, TEX_SIZE, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(maskBitmap)
        maskCanvas.save()
        // Oval shaped wider at cheekbones/forehead, tapering cleanly around jaw/chin
        val centerX = TEX_SIZE * 0.50f
        val centerY = TEX_SIZE * 0.49f
        maskCanvas.translate(centerX, centerY)
        maskCanvas.scale(0.365f, 0.445f)
        val radialMask = RadialGradient(
            0f, 0f,
            TEX_SIZE.toFloat(),
            intArrayOf(
                Color.argb(255, 255, 255, 255),
                Color.argb(255, 255, 255, 255),
                Color.argb(185, 255, 255, 255),
                Color.argb(0, 255, 255, 255)
            ),
            floatArrayOf(0f, 0.72f, 0.88f, 1.0f),
            Shader.TileMode.CLAMP
        )
        val mPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = radialMask }
        maskCanvas.drawCircle(0f, 0f, TEX_SIZE.toFloat(), mPaint)
        maskCanvas.restore()

        val dstInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        layerCanvas.drawBitmap(maskBitmap, 0f, 0f, dstInPaint)
        maskBitmap.recycle()

        // Slight top-band hair edge fade so hairline blends softly under the sculpted 3D hair shell
        val hairFadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(
                0f, 0f, 0f, TEX_SIZE * 0.14f,
                Color.rgb(
                    (palette.hairRgb[0] * 255f).toInt().coerceIn(0, 255),
                    (palette.hairRgb[1] * 255f).toInt().coerceIn(0, 255),
                    (palette.hairRgb[2] * 255f).toInt().coerceIn(0, 255)
                ),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        // Subtle inner draw so real photo hair texture still shows right at the forehead hairline
        canvas.drawBitmap(faceLayer, 0f, 0f, null)
        hairFadePaint.alpha = 115
        canvas.drawRect(0f, 0f, TEX_SIZE.toFloat(), TEX_SIZE * 0.13f, hairFadePaint)

        faceLayer.recycle()
        if (srcSquare !== source) srcSquare.recycle()
        return output
    }

    private fun rotateBitmapIfNeeded(src: Bitmap, degrees: Float): Bitmap {
        if (degrees == 0f) return src
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    private fun centerCropSquare(src: Bitmap, targetSize: Int): Bitmap {
        val side = min(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val cropped = Bitmap.createBitmap(src, x, y, side, side)
        return if (side != targetSize) {
            val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
            if (cropped !== src) cropped.recycle()
            scaled
        } else {
            cropped
        }
    }

    private fun createFallbackSmiley(skinTone: SkinTone): Bitmap {
        val bmp = Bitmap.createBitmap(TEX_SIZE, TEX_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(skinTone.previewHex)
        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1D1E2C.toInt() }
        canvas.drawCircle(170f, 210f, 34f, dark)
        canvas.drawCircle(342f, 210f, 34f, dark)
        val smile = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1D1E2C.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 22f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(RectF(140f, 210f, 372f, 390f), 15f, 150f, false, smile)
        return bmp
    }
}
