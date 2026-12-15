package app.hammock.data.backup

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads and writes the documents the user picks with the system file picker. */
interface DocumentFiles {
    suspend fun write(uri: Uri, text: String)

    suspend fun read(uri: Uri): String
}

@Singleton
class ContentResolverDocumentFiles @Inject constructor(@ApplicationContext private val context: Context) :
    DocumentFiles {
    override suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("No stream for $uri")
        stream.bufferedWriter().use { it.write(text) }
    }

    override suspend fun read(uri: Uri): String = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("No stream for $uri")
        stream.bufferedReader().use { reader ->
            // A real export is a few hundred KB; anything far bigger isn't one, so stop reading.
            val text = StringBuilder()
            val chunk = CharArray(CHUNK)
            while (true) {
                val n = reader.read(chunk)
                if (n < 0) break
                text.appendRange(chunk, 0, n)
                if (text.length > MAX_CHARS) throw IOException("File too large")
            }
            text.toString()
        }
    }

    private companion object {
        const val MAX_CHARS = 16 * 1024 * 1024
        const val CHUNK = 8 * 1024
    }
}
