package app.hammock.ui.settings

import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import app.hammock.R
import app.hammock.data.backup.BackupRepository
import app.hammock.data.backup.DocumentFiles
import app.hammock.data.local.HammockDatabase
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.ListSettingsRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.domain.model.ColourTheme
import app.hammock.domain.model.ThemeMode
import app.hammock.domain.model.ThemePreset
import app.hammock.domain.model.ThemeRecipe
import app.hammock.testutil.FakeIgdb
import app.hammock.testutil.FakeOpenLibrary
import app.hammock.testutil.FakeTmdb
import app.hammock.testutil.InMemoryDataStore
import app.hammock.testutil.MutableClock
import app.hammock.testutil.TestListNames
import app.hammock.testutil.inMemoryDatabase
import app.hammock.testutil.movie
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Files kept in memory, standing in for the system file picker's documents. */
private class FakeDocumentFiles : DocumentFiles {
    val files = mutableMapOf<Uri, String>()
    override suspend fun write(uri: Uri, text: String) {
        files[uri] = text
    }
    override suspend fun read(uri: Uri): String = files[uri] ?: throw IOException("missing")
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: HammockDatabase
    private lateinit var media: MediaRepository
    private lateinit var lists: ListRepository
    private val files = FakeDocumentFiles()
    private val settings = SettingsRepository(InMemoryDataStore(emptyPreferences()))
    private val exportUri = Uri.parse("content://test/export.json")

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        db = inMemoryDatabase(dispatcher)
        val clock = MutableClock()
        lists = ListRepository(db, TestListNames, clock)
        media = MediaRepository(db, FakeTmdb(), FakeIgdb(), FakeOpenLibrary(), lists, clock)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(): SettingsViewModel {
        val listSettings = ListSettingsRepository(InMemoryDataStore(emptyPreferences()))
        val clock = MutableClock()
        return SettingsViewModel(
            settings,
            BackupRepository(db, lists, listSettings, settings, clock, dispatcher),
            files,
            clock,
            dispatcher
        )
    }

    private fun TestScope.collect(vm: SettingsViewModel): Pair<() -> SettingsUiState, MutableList<Int>> {
        val messages = mutableListOf<Int>()
        backgroundScope.launch(dispatcher) { vm.uiState.collect {} }
        backgroundScope.launch(dispatcher) { vm.messages.collect { messages += it } }
        runCurrent()
        return Pair({ vm.uiState.value }, messages)
    }

    @Test
    fun themeAndColoursAreRemembered() = runTest(dispatcher) {
        val vm = viewModel()
        val (state, _) = collect(vm)
        vm.setTheme(ThemeMode.DARK)
        vm.setColours(ColourTheme.Preset(ThemePreset.LAGOON))
        vm.setReleaseAlerts(true)
        advanceUntilIdle()
        assertEquals(ThemeMode.DARK, state().settings.theme)
        assertEquals(ColourTheme.Preset(ThemePreset.LAGOON), state().settings.colours)
        assertTrue(settings.settings.first().releaseAlerts)
    }

    @Test
    fun aThemeYouMakeIsSavedWornChangedAndDeleted() = runTest(dispatcher) {
        val vm = viewModel()
        val (state, _) = collect(vm)
        vm.saveTheme(id = null, name = "  Late night  ", recipe = ThemeRecipe(280, 60, 45))
        advanceUntilIdle()
        val made = state().settings.customThemes.single()
        assertEquals("Late night", made.name)
        assertEquals(ColourTheme.Custom(made), state().settings.colours)

        vm.saveTheme(made.id, "Early morning", ThemeRecipe(40, 30, -90))
        advanceUntilIdle()
        val changed = state().settings.customThemes.single()
        assertEquals(made.id, changed.id)
        assertEquals(ThemeRecipe(40, 30, -90), changed.recipe)
        assertEquals(ColourTheme.Custom(changed), state().settings.colours)

        vm.deleteTheme(made.id)
        advanceUntilIdle()
        assertTrue(state().settings.customThemes.isEmpty())
        assertEquals("back to its own colours", ColourTheme.Hammock, state().settings.colours)
    }

    @Test
    fun deletingAnotherThemeKeepsTheOneYouWear() = runTest(dispatcher) {
        val vm = viewModel()
        val (state, _) = collect(vm)
        vm.saveTheme(null, "One", ThemeRecipe(10, 60, 45))
        vm.saveTheme(null, "Two", ThemeRecipe(200, 60, 45))
        advanceUntilIdle()
        val (one, two) = state().settings.customThemes
        vm.deleteTheme(one.id)
        advanceUntilIdle()
        assertEquals(ColourTheme.Custom(two), state().settings.colours)
    }

    /** Before themes there was a wallpaper switch: whoever had it on keeps their wallpaper colours. */
    @Test
    fun theOldWallpaperSwitchStillCounts() = runTest(dispatcher) {
        val old = InMemoryDataStore(preferencesOf(booleanPreferencesKey("dynamic_color") to true))
        val repository = SettingsRepository(old)
        assertEquals(ColourTheme.Wallpaper, repository.settings.first().colours)
        repository.setColours(ColourTheme.Hammock)
        assertEquals(ColourTheme.Hammock, repository.settings.first().colours)
    }

    @Test
    fun damagedThemesAreLeftOut() = runTest(dispatcher) {
        val broken = InMemoryDataStore(
            preferencesOf(
                stringPreferencesKey("custom_themes") to "not a list",
                stringPreferencesKey("colour_theme") to "custom-gone"
            )
        )
        val settings = SettingsRepository(broken).settings.first()
        assertTrue(settings.customThemes.isEmpty())
        assertEquals(ColourTheme.Hammock, settings.colours)
    }

    @Test
    fun exportThenImportAsksFirstThenReplacesTheLibrary() = runTest(dispatcher) {
        media.addToLibrary(movie("9", "Heat"))
        val vm = viewModel()
        val (state, messages) = collect(vm)
        assertEquals("hammock-2026-12-01.json", vm.exportFileName())

        vm.export(exportUri)
        advanceUntilIdle()
        assertEquals(listOf(R.string.settings_exported), messages)

        media.addToLibrary(movie("1", "Zodiac"))
        vm.readImport(exportUri)
        advanceUntilIdle()
        // Nothing changes until the user confirms.
        assertEquals(1, state().pendingImport?.itemCount)
        assertEquals(2, media.observeLibrary().first().size)

        vm.confirmImport()
        advanceUntilIdle()
        assertNull(state().pendingImport)
        assertFalse(state().working)
        assertEquals(listOf("Heat"), media.observeLibrary().first().map { it.title })
        assertEquals(R.string.settings_imported, messages.last())
    }

    @Test
    fun aFileThatIsntAnExportIsRefusedAndNothingChanges() = runTest(dispatcher) {
        media.addToLibrary(movie("9", "Heat"))
        val other = Uri.parse("content://test/other.json")
        files.files[other] = """{"hello": "world"}"""
        val vm = viewModel()
        val (state, messages) = collect(vm)

        vm.readImport(other)
        advanceUntilIdle()
        assertNull(state().pendingImport)
        assertEquals(listOf(R.string.settings_import_not_backup), messages)

        vm.readImport(Uri.parse("content://test/missing.json"))
        advanceUntilIdle()
        assertEquals(R.string.settings_import_unreadable, messages.last())
        assertEquals(listOf("Heat"), media.observeLibrary().first().map { it.title })
    }

    @Test
    fun cancellingTheImportLeavesTheLibraryAlone() = runTest(dispatcher) {
        media.addToLibrary(movie("9", "Heat"))
        val vm = viewModel()
        val (state, _) = collect(vm)
        vm.export(exportUri)
        advanceUntilIdle()
        media.addToLibrary(movie("1", "Zodiac"))

        vm.readImport(exportUri)
        advanceUntilIdle()
        vm.dismissImport()
        advanceUntilIdle()
        assertNull(state().pendingImport)
        assertEquals(2, media.observeLibrary().first().size)
    }
}
