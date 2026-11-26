package com.nexus.expo.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.nexus.expo.data.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Process-wide cache of sampled 192 px exhibitor logos. */
@Singleton
class LogoStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val workers = Dispatchers.IO.limitedParallelism(2)
    private val cache = object : LruCache<String, ImageBitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount
    }
    private val pending = mutableMapOf<String, Deferred<ImageBitmap?>>()
    // Accessed only by decode workers. The index is published once for both workers.
    private val files by lazy {
        context.assets.open("logos/index.json").bufferedReader().use { reader ->
            Json.parseToJsonElement(reader.readText()).jsonObject.mapValues { it.value.jsonPrimitive.content }
        }
    }

    /** Loads a logo at the largest power-of-two sampled size that fits [maxPx]. */
    suspend fun load(exhibitorId: String, maxPx: Int = 192): ImageBitmap? {
        var sample = 1
        while (192 > maxPx.coerceAtLeast(1).toLong() * sample) sample *= 2
        val key = "$exhibitorId@$sample"
        val job = synchronized(pending) {
            cache.get(key)?.let { return it }
            pending[key] ?: scope.async(workers) {
                decode(exhibitorId, sample)?.also { cache.put(key, it) }
            }.also { task ->
                pending[key] = task
                task.invokeOnCompletion { synchronized(pending) { pending.remove(key) } }
            }
        }
        return job.await()
    }

    private fun decode(id: String, sample: Int): ImageBitmap? {
        return try {
            val file = files[id] ?: return null
            context.assets.open("logos/$file").use { input ->
                val options = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.RGB_565
                    inSampleSize = sample
                }
                BitmapFactory.decodeStream(input, null, options)?.asImageBitmap()
            }
        } catch (_: IOException) {
            null
        }
    }
}
