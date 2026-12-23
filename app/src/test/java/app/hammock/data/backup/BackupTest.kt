package app.hammock.data.backup

import androidx.datastore.preferences.core.emptyPreferences
import app.hammock.data.local.HammockDatabase
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.ListSettingsRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.domain.model.ColourTheme
import app.hammock.domain.model.CustomTheme
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.model.ThemeRecipe
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.InMemoryDataStore
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.book
import app.hammock.testutil.game
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private lateinit var db: HammockDatabase
    private val clock = MutableClock()
    private lateinit var lists: ListRepository
    private lateinit var media: MediaRepository
    private lateinit var progress: ProgressRepository
    private lateinit var backup: BackupRepository
    private val settings = SettingsRepository(InMemoryDataStore(emptyPreferences()))

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, FakeTmdb(), FakeIgdb(), FakeOpenLibrary(), lists, clock)
        progress = ProgressRepository(db, FakeTmdb(), media, clock)
        val listSettings = ListSettingsRepository(InMemoryDataStore(emptyPreferences()))
        backup = BackupRepository(db, lists, listSettings, settings, clock, kotlinx.coroutines.Dispatchers.Unconfined)
    }

    @After
    fun tearDown() = db.close()

    /** A library with a bit of everything: statuses, a rating, a note, lists, progress. */
    private suspend fun fillLibrary() {
        val heat = media.addToLibrary(movie("9", "Heat"))
        media.setStatus(heat, Status.FINISHED)
        media.setRating(heat, 4)
        media.setNote(heat, "The diner scene")
        val anathem = media.addToLibrary(book("OL1W", "Anathem"))
        progress.setPage(anathem, 120)
        progress.setEndless(media.addToLibrary(game("7", "Avatar Legends")), true)
        val favourites = lists.createList("Favourites")
        lists.addItemToList(favourites, heat)
        lists.addItemToList(favourites, anathem)
    }

    @Test
    fun yourThemesComeAlongToANewPhone() = runTest {
        val dusk = CustomTheme("a", "Late night", ThemeRecipe(280, 60, 45))
        settings.saveTheme(dusk)
        val file = (BackupCodec.decode(backup.export()) as BackupReadResult.Ready).backup
        settings.deleteTheme("a")

        backup.replaceWith(file)
        val restored = settings.settings.first()
        assertEquals(listOf(dusk), restored.customThemes)
        assertEquals("still in Hammock's own colours, so it goes on", ColourTheme.Custom(dusk), restored.colours)
    }

    @Test
    fun importingKeepsTheThemesAndColoursYouHave() = runTest {
        val mine = CustomTheme("a", "Mine", ThemeRecipe(10, 60, 45))
        settings.saveTheme(mine)
        val file = backup.snapshot().copy(
            themes = listOf(mine.copy(name = "Older"), CustomTheme("b", "Other", ThemeRecipe(999, 60, 45))),
            colours = "custom-b"
        )
        backup.replaceWith(file)
        val after = settings.settings.first()
        assertEquals(listOf("Mine", "Other"), after.customThemes.map { it.name })
        assertEquals("brought into range", 279, after.customThemes.last().recipe.hue)
        assertEquals(ColourTheme.Custom(mine), after.colours)
    }

    @Test
    fun filesFromBeforeThemesStillOpen() = runTest {
        val old = """{"format":"hammock-backup","version":1,"exportedAt":"2026-12-07T19:30:00Z"}"""
        val read = BackupCodec.decode(old) as BackupReadResult.Ready
        assertEquals(emptyList<CustomTheme>(), read.backup.themes)
        backup.replaceWith(read.backup)
        assertEquals(ColourTheme.Hammock, settings.settings.first().colours)
    }

    @Test
    fun exportThenImportGivesBackTheSameLibrary() = runTest {
        fillLibrary()
        val before = backup.snapshot()
        val text = backup.export()

        // Change everything, then import the file over it.
        media.addToLibrary(movie("1", "Zodiac"))
        lists.createList("Something new")
        val read = BackupCodec.decode(text)
        assertTrue(read is BackupReadResult.Ready)
        backup.replaceWith((read as BackupReadResult.Ready).backup)

        assertEquals(before.copy(exportedAt = Instant.EPOCH), backup.snapshot().copy(exportedAt = Instant.EPOCH))
        val heat = media.observeLibrary().first().single { it.title == "Heat" }
        assertEquals(Status.FINISHED, heat.status)
        assertEquals(4, heat.rating)
        assertEquals("The diner scene", heat.note)
        val favourites = before.lists.single { it.name == "Favourites" }.id
        assertEquals(setOf("Heat", "Anathem"), lists.observeItems(favourites).first().map { it.title }.toSet())
    }

    @Test
    fun theFileIsVersionedJsonWithReadableDatesAndNoImageUrls() = runTest {
        fillLibrary()
        val text = backup.export()
        assertTrue(text.contains("\"format\": \"hammock-backup\""))
        assertTrue(text.contains("\"version\": 1"))
        assertTrue(text.contains("\"exportedAt\": \"2026-12-01T12:00:00Z\""))
        assertTrue("no full image URLs", !text.contains("http"))
    }

    @Test
    fun importingAFileWithoutADefaultListStillLeavesOne() = runTest {
        val file = HammockBackup(
            exportedAt = Instant.EPOCH,
            items = listOf(
                BackupItem(
                    id = 5,
                    type = MediaType.GAME,
                    source = Source.IGDB,
                    externalId = "7",
                    title = "Hades",
                    status = Status.WANT,
                    addedAt = Instant.EPOCH,
                    lastRefreshedAt = Instant.EPOCH
                )
            )
        )
        backup.replaceWith(file)
        assertEquals(listOf("Hades"), media.observeLibrary().first().map { it.title })
        assertEquals(listOf(true), lists.observeLists().first().map { it.isDefault })
    }

    @Test
    fun filesThatArentExportsAreRecognised() {
        assertEquals(BackupReadResult.NotABackup, BackupCodec.decode("not json"))
        assertEquals(BackupReadResult.NotABackup, BackupCodec.decode("[1, 2]"))
        assertEquals(BackupReadResult.NotABackup, BackupCodec.decode("""{"format": "other", "version": 1}"""))
        assertEquals(
            BackupReadResult.NewerVersion,
            BackupCodec.decode("""{"format": "hammock-backup", "version": 2, "exportedAt": "2026-12-01T12:00:00Z"}""")
        )
        assertEquals(
            BackupReadResult.Damaged,
            BackupCodec.decode("""{"format": "hammock-backup", "version": 1}""")
        )
    }

    @Test
    fun filesThatContradictThemselvesAreDamaged() {
        val item = BackupItem(
            id = 1,
            type = MediaType.MOVIE,
            source = Source.TMDB,
            externalId = "9",
            title = "Heat",
            status = Status.FINISHED,
            addedAt = Instant.EPOCH,
            lastRefreshedAt = Instant.EPOCH
        )
        val good = HammockBackup(exportedAt = Instant.EPOCH, items = listOf(item))
        assertTrue(BackupCodec.decode(BackupCodec.encode(good)) is BackupReadResult.Ready)
        // TMDB can give a show the same number as a movie; that's two titles, not damage.
        val pair = good.copy(items = listOf(item, item.copy(id = 2, type = MediaType.TV)))
        assertTrue(BackupCodec.decode(BackupCodec.encode(pair)) is BackupReadResult.Ready)

        val damaged = listOf(
            good.copy(items = listOf(item, item.copy(externalId = "10"))),
            good.copy(items = listOf(item, item.copy(id = 2))),
            good.copy(items = listOf(item.copy(rating = 9))),
            good.copy(progress = listOf(BackupProgress(itemId = 42, page = 3, updatedAt = Instant.EPOCH))),
            good.copy(
                lists = listOf(
                    BackupList(1, "A", "list", 0, isDefault = true, createdAt = Instant.EPOCH),
                    BackupList(2, "B", "list", 1, isDefault = true, createdAt = Instant.EPOCH)
                )
            ),
            good.copy(
                lists = listOf(
                    BackupList(
                        1,
                        "A",
                        "list",
                        0,
                        createdAt = Instant.EPOCH,
                        entries = listOf(BackupListEntry(itemId = 42, position = 0, addedAt = Instant.EPOCH))
                    )
                )
            )
        )
        damaged.forEach { file ->
            assertEquals(BackupReadResult.Damaged, BackupCodec.decode(BackupCodec.encode(file)))
        }
    }
}
