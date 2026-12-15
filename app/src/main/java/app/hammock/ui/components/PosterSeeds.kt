package app.hammock.ui.components

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.Source
import coil3.Image
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.materialkolor.ktx.themeColorOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The seed colour of each poster, worked out once from a tiny copy of the already-loaded image and
 * kept in memory for the session. Posters fill this as soon as they appear in a list, so an item's
 * page usually has its colours before it opens. Nothing is stored on disk or sent anywhere.
 */
object PosterSeeds {
    private val seeds = LruCache<String, Int>(MAX_ENTRIES)

    /** One key per poster, whatever size it was loaded at. */
    fun key(source: Source, imageRef: String): String = "$source:$imageRef"

    fun get(key: String): Color? = seeds.get(key)?.let { Color(it) }

    fun contains(key: String): Boolean = seeds.get(key) != null

    /** Computes and remembers the seed for [key]. Call off the main thread. */
    fun compute(key: String, image: Image): Color? {
        get(key)?.let { return it }
        val seed = runCatching { seedOf(image.toBitmap()) }.getOrNull() ?: return null
        seeds.put(key, seed.toArgb())
        return seed
    }

    private fun seedOf(bitmap: Bitmap): Color? {
        // Hardware bitmaps can't be read pixel by pixel; a small software copy is plenty for a seed.
        val readable = if (bitmap.config ==
            Bitmap.Config.HARDWARE
        ) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
        val small = Bitmap.createScaledBitmap(readable, SAMPLE_WIDTH, SAMPLE_HEIGHT, true)
        return small.asImageBitmap().themeColorOrNull()
    }

    private const val MAX_ENTRIES = 300
    private const val SAMPLE_WIDTH = 48
    private const val SAMPLE_HEIGHT = 72
}

/**
 * The seed colour for one poster: straight from [PosterSeeds] when a list already worked it out,
 * otherwise read from the cached grid-size poster. Null with no poster, or in previews.
 */
@Composable
fun rememberPosterSeed(source: Source, imageRef: String?): Color? {
    val context = LocalContext.current
    val inPreview = LocalInspectionMode.current
    val key = imageRef?.let { PosterSeeds.key(source, it) }
    // Keyed state, so a page that learns its poster late (the item loads after the first frame)
    // starts from that poster's cached seed instead of keeping the empty first value.
    val seed = remember(key) { mutableStateOf(key?.let(PosterSeeds::get)) }
    LaunchedEffect(key) {
        if (seed.value != null || key == null || inPreview) return@LaunchedEffect
        val url = ImageUrls.poster(source, imageRef, ImageUrls.Size.GRID) ?: return@LaunchedEffect
        // Same size the lists show, so this is normally a memory-cache hit.
        val request = ImageRequest.Builder(context).data(url).build()
        val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult ?: return@LaunchedEffect
        seed.value = withContext(Dispatchers.Default) { PosterSeeds.compute(key, result.image) }
    }
    return seed.value
}
