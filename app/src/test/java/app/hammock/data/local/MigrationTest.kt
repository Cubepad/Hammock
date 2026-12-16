package app.hammock.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import java.io.File
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Builds a database exactly as an earlier version left it, from that version's exported schema, and
 * opens it with today's code. After a migration Room checks every table and index against the
 * current schema, so one that leaves anything different fails here.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var opened: HammockDatabase? = null

    @After
    fun tearDown() {
        opened?.close()
        context.deleteDatabase(NAME)
    }

    private fun createVersion(version: Int, fill: (SQLiteDatabase) -> Unit) {
        val schema = Json.parseToJsonElement(
            File("schemas/${HammockDatabase::class.java.name}/$version.json").readText()
        ).jsonObject.getValue("database").jsonObject
        val file = context.getDatabasePath(NAME).also { it.parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { table ->
                val name = table.getValue("tableName").jsonPrimitive.content
                val indices = table["indices"]?.jsonArray.orEmpty().map { it.jsonObject }
                (listOf(table) + indices).forEach {
                    db.execSQL(it.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name))
                }
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            fill(db)
            db.version = version
        }
    }

    @Test
    fun version1KeepsEverythingAndThenTellsMoviesAndShowsApart() = runTest {
        createVersion(1) { db ->
            db.execSQL(
                "INSERT INTO media_items (id, type, source, externalId, title, genres, status, rating, note, " +
                    "addedAt, lastRefreshedAt) VALUES (7, 'TV', 'TMDB', '1399', 'A Show', '[]', 'FINISHED', 5, " +
                    "'Loved it', 1, 1)"
            )
            db.execSQL("INSERT INTO lists VALUES (1, 'Want to', 'bookmark', 0, 1, 1)")
            db.execSQL("INSERT INTO list_items VALUES (1, 7, 0, 1)")
            db.execSQL("INSERT INTO progress (itemId, season, episode, updatedAt) VALUES (7, 2, 3, 1)")
            db.execSQL("INSERT INTO tv_episodes VALUES (7, 1, 1, 'Pilot', NULL, 1)")
        }

        val db = Room.databaseBuilder(context, HammockDatabase::class.java, NAME)
            .addMigrations(*HammockDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
            .also { opened = it }

        val show = requireNotNull(db.mediaItemDao().getById(7))
        assertEquals("A Show", show.title)
        assertEquals(5, show.rating)
        assertEquals("Loved it", show.note)
        assertEquals(listOf(7L), db.backupDao().listItems().map { it.itemId })
        assertEquals(3, db.progressDao().get(7)?.episode)
        assertTrue(db.tvEpisodeDao().get(7).single().watched)

        val dao = db.mediaItemDao()
        assertNull(dao.getByKey(MediaType.MOVIE, Source.TMDB, "1399"))
        assertTrue(dao.insert(show.copy(id = 0, type = MediaType.MOVIE, title = "A Movie")) > 0)
        assertEquals("A Movie", dao.getByKey(MediaType.MOVIE, Source.TMDB, "1399")?.title)
        assertEquals("the same title twice is still refused", -1L, dao.insert(show.copy(id = 0)))
    }

    private companion object {
        const val NAME = "migration-test.db"
    }
}
