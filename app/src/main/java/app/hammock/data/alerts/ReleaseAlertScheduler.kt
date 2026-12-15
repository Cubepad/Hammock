package app.hammock.data.alerts

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.hammock.data.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the weekly release check scheduled exactly while alerts are on in Settings. It needs a
 * network and a battery that is not low, so it never costs the user at a bad moment.
 */
@Singleton
class ReleaseAlertScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            settings.settings.map { it.releaseAlerts }.distinctUntilChanged().collect { on ->
                val work = WorkManager.getInstance(context)
                if (on) {
                    work.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request())
                } else {
                    work.cancelUniqueWork(WORK_NAME)
                }
            }
        }
    }

    private fun request() = PeriodicWorkRequestBuilder<ReleaseAlertWorker>(7, TimeUnit.DAYS)
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
        )
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.HOURS)
        .build()

    companion object {
        const val WORK_NAME = "release-alerts"
    }
}
