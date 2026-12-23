package app.hammock.ui.settings

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hammock.R
import app.hammock.data.backup.BackupCodec
import app.hammock.data.backup.BackupReadResult
import app.hammock.data.backup.BackupRepository
import app.hammock.data.backup.DocumentFiles
import app.hammock.data.backup.HammockBackup
import app.hammock.data.repository.SettingsRepository
import app.hammock.di.WorkDispatcher
import app.hammock.domain.model.AppSettings
import app.hammock.domain.model.ColourTheme
import app.hammock.domain.model.CustomTheme
import app.hammock.domain.model.ThemeMode
import app.hammock.domain.model.ThemeRecipe
import app.hammock.domain.rules.ThemeRules
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A file that was read and checked, waiting for the user to confirm it replaces the library. */
data class PendingImport(val backup: HammockBackup) {
    val itemCount: Int get() = backup.items.size
    val listCount: Int get() = backup.lists.size
}

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    /** Exporting or importing: the library buttons wait. */
    val working: Boolean = false,
    val pendingImport: PendingImport? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val backup: BackupRepository,
    private val files: DocumentFiles,
    private val clock: Clock,
    @WorkDispatcher private val work: CoroutineDispatcher
) : ViewModel() {
    private val working = MutableStateFlow(false)
    private val pending = MutableStateFlow<PendingImport?>(null)
    private val messageChannel = Channel<Int>(Channel.BUFFERED)

    /** One-off messages for the snackbar, as string resources. */
    val messages: Flow<Int> = messageChannel.receiveAsFlow()

    val uiState: StateFlow<SettingsUiState> = combine(settings.settings, working, pending) { current, busy, import ->
        SettingsUiState(current, busy, import)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { settings.setTheme(mode) }
    }

    fun setColours(theme: ColourTheme) {
        viewModelScope.launch { settings.setColours(theme) }
    }

    /** Saves a theme from the theme maker and puts it on. With no [id] it's a new one. */
    fun saveTheme(id: String?, name: String, recipe: ThemeRecipe) {
        val theme = CustomTheme(id ?: UUID.randomUUID().toString(), name.trim().take(ThemeRules.MAX_NAME), recipe)
        viewModelScope.launch { settings.saveTheme(theme) }
    }

    fun deleteTheme(id: String) {
        viewModelScope.launch { settings.deleteTheme(id) }
    }

    /** Turned on only once notifications are allowed; the screen asks for the permission first. */
    fun setReleaseAlerts(enabled: Boolean) {
        viewModelScope.launch { settings.setReleaseAlerts(enabled) }
    }

    /** The name the save dialog suggests: "hammock-2026-12-07.json". */
    fun exportFileName(): String = "hammock-${LocalDate.now(clock)}.json"

    fun export(uri: Uri) = work {
        val ok = runCatchingIo { files.write(uri, backup.export()) }
        message(if (ok) R.string.settings_exported else R.string.settings_export_failed)
    }

    /** Reads and checks the chosen file; a good one waits for [confirmImport]. */
    fun readImport(uri: Uri) = work {
        val text = try {
            files.read(uri)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            message(R.string.settings_import_unreadable)
            return@work
        }
        when (val result = withContext(work) { BackupCodec.decode(text) }) {
            is BackupReadResult.Ready -> pending.value = PendingImport(result.backup)
            BackupReadResult.NotABackup -> message(R.string.settings_import_not_backup)
            BackupReadResult.NewerVersion -> message(R.string.settings_import_newer)
            BackupReadResult.Damaged -> message(R.string.settings_import_damaged)
        }
    }

    fun confirmImport() {
        val import = pending.value ?: return
        pending.value = null
        work {
            val ok = runCatchingIo { backup.replaceWith(import.backup) }
            message(if (ok) R.string.settings_imported else R.string.settings_import_damaged)
        }
    }

    fun dismissImport() {
        pending.value = null
    }

    private fun work(block: suspend () -> Unit) {
        if (working.value) return
        working.value = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                working.value = false
            }
        }
    }

    private suspend fun runCatchingIo(block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    private fun message(@StringRes res: Int) {
        messageChannel.trySend(res)
    }
}
