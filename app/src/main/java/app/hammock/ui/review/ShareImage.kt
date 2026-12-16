package app.hammock.ui.review

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Hands a picture to whichever app the user picks in Android's share sheet. The file sits in the
 * app's cache, is readable only by the app that is picked, and is replaced by the next one shared.
 */
object ShareImage {
    private const val FOLDER = "shared"
    private const val QUALITY = 100

    /** Saves [bitmap] as a PNG named [name] and returns a link to it, or null if it couldn't be saved. */
    suspend fun save(context: Context, bitmap: Bitmap, name: String): Uri? = withContext(Dispatchers.IO) {
        try {
            val folder = File(context.cacheDir, FOLDER).apply { mkdirs() }
            val file = File(folder, name)
            // A hardware bitmap can't be written out directly.
            val readable = bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return@withContext null
            val written = file.outputStream().use { readable.compress(Bitmap.CompressFormat.PNG, QUALITY, it) }
            if (written) FileProvider.getUriForFile(context, "${context.packageName}.files", file) else null
        } catch (_: IOException) {
            null
        }
    }

    fun share(context: Context, uri: Uri, title: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            // The share sheet shows its preview, and gets read access, through the clip data.
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, title))
    }
}
