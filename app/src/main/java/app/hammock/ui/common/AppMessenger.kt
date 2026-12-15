package app.hammock.ui.common

import android.content.Context
import androidx.annotation.StringRes
import app.hammock.data.repository.RemovedItem
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Messages that must outlive the screen that raised them, shown by the app-level snackbar. */
sealed interface AppMessage {
    /** An item was removed; the snackbar offers Undo. */
    data class Removed(val removed: RemovedItem) : AppMessage

    /**
     * Something was done that can be taken back: the snackbar says [text] and offers Undo, which
     * runs [undo]. [secondary] adds a second action, such as changing lists after an add.
     */
    class Done(val text: (Context) -> String, val undo: suspend () -> Unit, val secondary: SecondaryAction? = null) :
        AppMessage
}

/** A snackbar's second action, next to Undo. */
class SecondaryAction(@StringRes val label: Int, val onClick: () -> Unit)

@Singleton
class AppMessenger @Inject constructor() {
    private val messages = MutableSharedFlow<AppMessage>(extraBufferCapacity = 8)

    val flow: SharedFlow<AppMessage> = messages.asSharedFlow()

    fun post(message: AppMessage) {
        messages.tryEmit(message)
    }
}
