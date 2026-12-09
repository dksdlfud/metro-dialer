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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * MetroCore Turbo v2 — Zero-dependency asynchronous contact photo decoder & GPU-prewarmed LruCache.
 *
 * Optimizations:
 * - 160-entry in-memory LruCache for instant 0ms lookups during 185Hz scrolling
 * - In-flight request deduplication (ConcurrentHashMap) so identical URIs never decode twice
 * - Off-UI-thread `prepareToDraw()` primes hardware texture upload before first draw frame
 * - Background viewport prefetch pre-warms SpeedDial + top contacts right after load.
 */
object ContactPhotoEngine {

    private const val MAX_DIM_PX = 160
    private val cache = LruCache<String, ImageBitmap>(160)
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ImageBitmap?>>()

    fun getCached(uriString: String?): ImageBitmap? {
        if (uriString.isNullOrBlank()) return null
        return cache.get(uriString)
    }

    fun clear() {
        cache.evictAll()
    }

    suspend fun loadPhoto(context: Context, uriString: String?): ImageBitmap? {
        if (uriString.isNullOrBlank()) return null
        cache.get(uriString)?.let { return it }

        val mine = CompletableDeferred<ImageBitmap?>()
        val existing = inFlight.putIfAbsent(uriString, mine)
        if (existing != null) {
            return existing.await()
        }

        val result = try {
            withContext(Dispatchers.IO) {
                decodeAndPrewarm(context, uriString)
            }
        } catch (_: Throwable) {
            null
        } finally {
            inFlight.remove(uriString, mine)
        }
        mine.complete(result)
        return result
    }

    /** Pre-warms up to [maxCount] contact photos on Dispatchers.IO so lists open with 0ms pop-in. */
    fun prefetch(
        scope: CoroutineScope,
        context: Context,
        uris: List<String?>,
        maxCount: Int = 18
    ) {
        val appCtx = context.applicationContext
        scope.launch(Dispatchers.IO) {
            var count = 0
            for (uri in uris) {
                if (count >= maxCount) break
                if (uri.isNullOrBlank() || cache.get(uri) != null) continue
                loadPhoto(appCtx, uri)
                count++
            }
        }
    }

    private fun decodeAndPrewarm(context: Context, uriString: String): ImageBitmap? {
        val uri = Uri.parse(uriString)
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while ((bounds.outWidth / sampleSize) > MAX_DIM_PX * 2 ||
            (bounds.outHeight / sampleSize) > MAX_DIM_PX * 2
        ) {
            sampleSize *= 2
        }

        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bmp = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null

        // Prime GPU texture upload off the UI thread so first draw never stutters
        try {
            bmp.prepareToDraw()
        } catch (_: Throwable) {
        }

        val img = bmp.asImageBitmap()
        cache.put(uriString, img)
        return img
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
