package app.hammock.ui.settings

import android.net.Uri
import androidx.datastore.preferences.core.emptyPreferences
import app.hammock.R
import app.hammock.data.backup.BackupRepository
import app.hammock.data.backup.DocumentFiles
import app.hammock.data.local.HammockDatabase
import app.hammock.data.repository.ListRepository
import app.hammock.data.repository.ListSettingsRepository
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.domain.model.ThemeMode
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
            BackupRepository(db, lists, listSettings, clock, dispatcher),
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
    fun themeAndWallpaperColourAreRemembered() = runTest(dispatcher) {
        val vm = viewModel()
        val (state, _) = collect(vm)
        vm.setTheme(ThemeMode.DARK)
        vm.setDynamicColor(true)
        vm.setReleaseAlerts(true)
        advanceUntilIdle()
        assertEquals(ThemeMode.DARK, state().settings.theme)
        assertTrue(state().settings.dynamicColor)
        assertTrue(settings.settings.first().releaseAlerts)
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
