package app.hammock.ui.common

import android.content.Context
import app.hammock.R
import app.hammock.data.repository.ProgressRepository
import app.hammock.data.repository.QuickStep
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.Status
import app.hammock.ui.detail.verbRes
import javax.inject.Inject

/**
 * Progress and status changes that announce themselves with an Undo snackbar. Each one takes a
 * snapshot of the item first, so Undo puts back exactly what was there.
 */
class UndoableActions @Inject constructor(
    private val progress: ProgressRepository,
    private val messenger: AppMessenger
) {
    /** The one-tap step on Continue cards. */
    suspend fun quickStep(item: MediaItem) {
        val before = progress.snapshot(item.id) ?: return
        val text: ((Context) -> String)? = when (val step = progress.quickStep(item)) {
            is QuickStep.Episode -> { c -> c.getString(R.string.undo_episode, step.ref.season, step.ref.episode) }

            is QuickStep.Page -> { c -> c.getString(R.string.undo_page, step.page) }

            is QuickStep.Percent -> { c -> c.getString(R.string.undo_percent, step.percent) }

            QuickStep.Finished -> { c ->
                c.getString(R.string.undo_status, c.getString(Status.FINISHED.verbRes(item.type)))
            }

            QuickStep.None -> null
        }
        text?.let { messenger.post(AppMessage.Done(it, undo = { progress.restore(before) })) }
    }

    /**
     * Runs [change] on item [itemId] and offers Undo. [text] gets what [change] returned, or the
     * snackbar is skipped when [change] returns null (nothing happened).
     */
    suspend fun <T : Any> run(itemId: Long, text: (Context, T) -> String, change: suspend () -> T?) {
        val before = progress.snapshot(itemId) ?: return
        val result = change() ?: return
        messenger.post(AppMessage.Done({ text(it, result) }, undo = { progress.restore(before) }))
    }
}
