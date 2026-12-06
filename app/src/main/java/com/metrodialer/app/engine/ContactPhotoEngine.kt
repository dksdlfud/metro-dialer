package com.metrodialer.app.engine

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Zero-dependency asynchronous contact thumbnail decoder & in-memory LruCache.
 * Decodes thumbnails downsampled to <=160px on Dispatchers.IO so scrolling 120Hz lists
 * and 3D Flip Live Tiles never stutter or bloat heap memory.
 */
object ContactPhotoEngine {

    private const val MAX_DIM_PX = 160
    private val cache = LruCache<String, ImageBitmap>(64)

    fun getCached(uriString: String?): ImageBitmap? {
        if (uriString.isNullOrBlank()) return null
        return cache.get(uriString)
    }

    suspend fun loadPhoto(context: Context, uriString: String?): ImageBitmap? {
        if (uriString.isNullOrBlank()) return null
        cache.get(uriString)?.let { return it }

        return withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(uriString)
                val resolver = context.contentResolver

                // First pass: decode bounds only
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

                var sampleSize = 1
                while ((bounds.outWidth / sampleSize) > MAX_DIM_PX * 2 ||
                    (bounds.outHeight / sampleSize) > MAX_DIM_PX * 2
                ) {
                    sampleSize *= 2
                }

                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bmp = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                } ?: return@withContext null

                val img = bmp.asImageBitmap()
                cache.put(uriString, img)
                img
            } catch (_: Throwable) {
                null
            }
        }
    }
}

@Composable
fun rememberContactPhoto(photoUri: String?): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(photoUri) { mutableStateOf(ContactPhotoEngine.getCached(photoUri)) }

    LaunchedEffect(photoUri) {
        if (photoUri.isNullOrBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        val cached = ContactPhotoEngine.getCached(photoUri)
        if (cached != null) {
            bitmap = cached
        } else {
            bitmap = ContactPhotoEngine.loadPhoto(context.applicationContext, photoUri)
        }
    }

    return bitmap
}
