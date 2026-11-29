package com.nexus.expo.core

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.nexus.expo.model.venue.VenueObject
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The bundled catalogue has 28 pictures. Rooms sharing an asset also share its decoded bitmap. */
@Singleton
class LandmarkStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val files by lazy {
        try {
            context.assets.open("landmarks/index.json").bufferedReader().use { reader ->
                Json.parseToJsonElement(reader.readText()).jsonObject.mapValues { it.value.jsonPrimitive.content }
            }
        } catch (_: IOException) {
            emptyMap()
        }
    }
    private val fullPictures = mutableMapOf<String, ImageBitmap?>()
    private val smallPictures = mutableMapOf<String, ImageBitmap?>()

    suspend fun forLevel(objects: List<VenueObject>, maxPx: Int): Map<String, ImageBitmap> = withContext(Dispatchers.IO) {
        buildMap {
            for (obj in objects) {
                val file = files[obj.id] ?: continue
                picture(file, maxPx <= 128)?.let { put(obj.id, it) }
            }
        }
    }

    @Synchronized
    private fun picture(file: String, small: Boolean): ImageBitmap? {
        val cache = if (small) smallPictures else fullPictures
        if (file !in cache) {
            cache[file] = try {
                val options = BitmapFactory.Options().apply { inSampleSize = if (small) 2 else 1 }
                context.assets.open("landmarks/$file").use { BitmapFactory.decodeStream(it, null, options)?.asImageBitmap() }
            } catch (_: IOException) {
                null
            }
        }
        return cache[file]
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface LandmarkStoreEntryPoint {
    fun landmarkStore(): LandmarkStore
}

@Composable
internal fun rememberLandmarkStore(): LandmarkStore {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        EntryPointAccessors.fromApplication(context, LandmarkStoreEntryPoint::class.java).landmarkStore()
    }
}
