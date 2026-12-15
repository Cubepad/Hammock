package app.hammock.data.alerts

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** The weekly check. Retries a few times when a show could not be reached, then posts what it has. */
@HiltWorker
class ReleaseAlertWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val checker: ReleaseChecker,
    private val notifier: ReleaseNotifier
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val lastTry = runAttemptCount >= MAX_RETRIES
        val result = checker.check(lastTry)
        if (!result.complete && !lastTry) return Result.retry()
        notifier.post(result.alerts)
        return Result.success()
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}
