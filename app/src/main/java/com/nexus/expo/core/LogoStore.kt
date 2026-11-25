package com.nexus.expo.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Exhibitor logo marks shipped in `assets/logos/<exhibitor id>.webp` (192 px). Decoded off the main thread,
 * downsampled for the map, and kept in a small LRU cache (RGB_565: logos sit on white, no alpha needed).
 */
@Singleton
class LogoStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val mutex = Mutex()
    private var files: Map<String, String>? = null
    private val cache = object : LruCache<String, ImageBitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 2
    }

    private suspend fun index(): Map<String, String> = mutex.withLock {
        files ?: withContext(Dispatchers.IO) {
            runCatching {
                val text = context.assets.open("logos/index.json").bufferedReader().use { it.readText() }
                Json.parseToJsonElement(text).jsonObject.mapValues { it.value.jsonPrimitive.content }
            }.getOrDefault(emptyMap())
        }.also { files = it }
    }

    /** Logo for [exhibitorId] decoded to at most [maxPx] pixels, or null when the set has no logo for it. */
    suspend fun load(exhibitorId: String, maxPx: Int = 192): ImageBitmap? {
        val key = "$exhibitorId@$maxPx"
        cache.get(key)?.let { return it }
        val file = index()[exhibitorId] ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("logos/$file").use { input ->
                    val opts = BitmapFactory.Options().apply {
                        inPreferredConfig = Bitmap.Config.RGB_565
                        inSampleSize = if (maxPx <= 96) 2 else 1
                    }
                    BitmapFactory.decodeStream(input, null, opts)?.asImageBitmap()
                }
            }.getOrNull()
        }?.also { cache.put(key, it) }
    }
}
