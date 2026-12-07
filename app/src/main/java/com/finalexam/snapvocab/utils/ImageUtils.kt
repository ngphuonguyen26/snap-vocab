package com.finalexam.snapvocab.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import java.io.File

object ImageUtils {

    /** Bộ nhớ đệm ảnh thu nhỏ cho danh sách, tránh giải mã lại khi cuộn */
    private val thumbCache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun loadThumbnail(path: String, size: Int = 160): Bitmap? {
        if (path.isBlank()) return null
        thumbCache.get(path)?.let { return it }
        return loadBitmap(path, size)?.also { thumbCache.put(path, it) }
    }

    /** Đọc ảnh đã thu nhỏ (tránh tràn bộ nhớ) và xoay đúng chiều theo EXIF */
    fun loadBitmap(path: String, maxSize: Int = 1080): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxSize || bounds.outHeight / (sample * 2) >= maxSize) {
            sample *= 2
        }
        val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null

        val rotation = try {
            when (ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Exception) {
            0f
        }
        if (rotation == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(rotation) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /** Sao chép ảnh từ thư viện (content://) vào bộ nhớ đệm của app để xử lý */
    fun copyUriToCache(context: Context, uri: Uri): File? = try {
        val target = File(context.cacheDir, "scan_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        target
    } catch (_: Exception) {
        null
    }

    /** Lưu ảnh vào filesDir/images để giữ lại sau khi app xóa cache */
    fun persist(context: Context, source: File): String {
        val dir = File(context.filesDir, "images").apply { mkdirs() }
        val target = File(dir, source.name)
        if (!target.exists()) source.copyTo(target, overwrite = true)
        return target.absolutePath
    }

    fun newCaptureFile(context: Context): File =
        File(context.cacheDir, "scan_${System.currentTimeMillis()}.jpg")
}
