package com.demonlab.subly.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Decodifica y cachea en memoria miniaturas de adjuntos MMS locales sin
 * dependencias externas.
 */
object MmsMediaLoader {

  private const val MAX_CACHE_ENTRIES = 48
  private val cache = LruCache<String, ImageBitmap>(MAX_CACHE_ENTRIES)

  suspend fun loadImage(
    context: Context,
    uri: Uri,
    partId: Long,
    maxDimensionPx: Int = 1080,
  ): ImageBitmap? {
    val key = "$partId-$maxDimensionPx"
    cache.get(key)?.let { return it }

    return withContext(Dispatchers.IO) {
      runCatching {
        val resolver = context.applicationContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        val decodeOptions = BitmapFactory.Options().apply {
          inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
        }
        val bitmap = resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return@runCatching null

        bitmap.asImageBitmap().also { cache.put(key, it) }
      }.getOrNull()
    }
  }

  private fun calculateSampleSize(width: Int, height: Int, maxDimension: Int): Int {
    var sampleSize = 1
    var longest = maxOf(width, height)
    while (longest / 2 >= maxDimension) {
      sampleSize *= 2
      longest /= 2
    }
    return sampleSize
  }
}
