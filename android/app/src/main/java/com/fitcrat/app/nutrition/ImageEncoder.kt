package com.fitcrat.app.nutrition

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.max

/** Reduz a foto (lado maior 1280 px, JPEG 80%) para enviar à IA sem gastar dados nem estourar o limite. */
object ImageEncoder {
    private const val MAX_SIDE = 1280

    /** Retorna o JPEG em Base64 (sem prefixo data:), ou null se não conseguir ler a imagem. Chamar fora da main thread. */
    fun toBase64Jpeg(context: Context, uri: Uri): String? =
        toJpegBytes(context, uri, MAX_SIDE)?.let { Base64.encodeToString(it, Base64.NO_WRAP) }

    /** JPEG reduzido (lado maior = maxSide), com a rotação corrigida. square = recorta o centro (foto de perfil). */
    fun toJpegBytes(context: Context, uri: Uri, maxSide: Int, square: Boolean = false, quality: Int = 80): ByteArray? = runCatching {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null

        // Corrige a rotação gravada no EXIF (fotos de câmera vêm "deitadas").
        val degrees = resolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f

        if (square && bmp.width != bmp.height) {
            val side = minOf(bmp.width, bmp.height)
            bmp = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
        }
        val scale = maxSide.toFloat() / max(bmp.width, bmp.height)
        val matrix = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            if (degrees != 0f) postRotate(degrees)
        }
        if (!matrix.isIdentity) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
        out.toByteArray()
    }.getOrNull()
}
