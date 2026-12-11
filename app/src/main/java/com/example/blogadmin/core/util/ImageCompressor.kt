package com.example.blogadmin.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.UUID

/**
 * 上传前的图片处理：格式转换、压缩、方向摆正。
 *
 * 服务端只接受 PNG / JPG / WebP / GIF / AVIF，最大 5 MB，并且会按文件头核对真实格式，
 * 所以这里输出的字节必须和声明的 MIME 一致。
 */
class ImageCompressor(private val context: Context) {

    /** 可以直接上传的临时文件，以及它的 MIME。 */
    data class Prepared(val file: File, val mime: String)

    private val uploadDir: File
        get() = File(context.cacheDir, "upload").apply { mkdirs() }

    /**
     * 已经是服务端支持的格式时先原样拷贝：不超过 5 MB 就直接上传（保留原始画质与 GIF 动画），
     * 超过才压缩。不支持的格式（例如相机给出的 HEIC）解码后转成 JPEG / PNG。
     */
    fun prepare(uri: Uri): Prepared {
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (mime !in SUPPORTED) return compress(uri)

        val original = copyOriginal(uri, mime)
        if (original.file.length() <= MAX_BYTES) return original
        return try {
            compress(Uri.fromFile(original.file))
        } finally {
            original.file.delete()
        }
    }

    /** 上传前的原始文件名，用作图片的替代文字。 */
    fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    /** 解码、按 EXIF 摆正，然后压到 5 MB 以内。 */
    private fun compress(uri: Uri): Prepared {
        val decoded = decode(uri)
            ?: throw IllegalArgumentException("无法读取这张图片，请换一张试试")
        val bitmap = applyOrientation(uri, decoded)
        val format = if (bitmap.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val out = File(
            uploadDir,
            "${UUID.randomUUID()}.${if (format == Bitmap.CompressFormat.PNG) "png" else "jpg"}",
        )

        var current = bitmap
        var quality = 85
        while (true) {
            out.outputStream().use { current.compress(format, quality, it) }
            if (out.length() <= MAX_BYTES) break

            if (format == Bitmap.CompressFormat.JPEG && quality > 60) {
                quality -= 15
            } else {
                val scaled = current.scale(current.width * 3 / 4, current.height * 3 / 4)
                if (scaled.width < MIN_EDGE || scaled.height < MIN_EDGE) {
                    out.delete()
                    throw IllegalArgumentException("图片太大，压缩后仍然超过 5 MB")
                }
                current = scaled
                quality = 80
            }
        }
        return Prepared(out, if (format == Bitmap.CompressFormat.PNG) "image/png" else "image/jpeg")
    }

    /** 原样拷贝一份到缓存目录。 */
    private fun copyOriginal(uri: Uri, mime: String): Prepared {
        val extension = when (mime) {
            "image/png" -> "png"
            "image/jpeg" -> "jpg"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            else -> "avif"
        }
        val out = File(uploadDir, "${UUID.randomUUID()}.$extension")
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("无法读取这张图片")
        input.use { source -> out.outputStream().use { source.copyTo(it) } }
        return Prepared(out, mime)
    }

    /** 先读尺寸再按长边采样解码，避免大图一次性占满内存。 */
    private fun decode(uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight)
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        val longEdge = maxOf(width, height)
        while (longEdge / sample > MAX_EDGE) sample *= 2
        return sample
    }

    /** 按 EXIF 方向把图片摆正，否则上传后可能是歪的。 */
    private fun applyOrientation(uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private companion object {
        const val MAX_EDGE = 2560
        const val MIN_EDGE = 320

        /** 留一点余量，不贴着服务端的 5 MB 上限。 */
        const val MAX_BYTES = 4_718_592L

        val SUPPORTED = setOf(
            "image/png",
            "image/jpeg",
            "image/webp",
            "image/gif",
            "image/avif",
        )
    }
}
