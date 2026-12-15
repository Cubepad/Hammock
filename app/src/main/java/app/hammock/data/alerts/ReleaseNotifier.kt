package app.hammock.data.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.hammock.AppIntents
import app.hammock.R
import app.hammock.domain.rules.ReleaseAlert
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Shows what a release check found. */
interface ReleaseNotifier {
    fun post(alerts: List<ReleaseAlert>)
}

/**
 * One notification for the whole check: a single release reads as one line and opens that item;
 * several are listed in one expandable notification that opens Home. Nothing is posted without
 * the notification permission, which Settings asks for when alerts are turned on.
 */
class AndroidReleaseNotifier @Inject constructor(@ApplicationContext private val context: Context) : ReleaseNotifier {
    override fun post(alerts: List<ReleaseAlert>) {
        if (alerts.isEmpty()) return
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return
        ensureChannel()
        val lines = alerts.map(::line)
        val single = alerts.singleOrNull()
        val title = single?.let { lines.single() }
            ?: context.resources.getQuantityString(R.plurals.alerts_summary, alerts.size, alerts.size)
        val open = PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            AppIntents.open(context, single?.itemId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.hammock_tangerine))
            .setContentTitle(title)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        if (single == null) {
            builder.setContentText(lines.joinToString(", "))
            builder.setStyle(
                NotificationCompat.InboxStyle().also { style -> lines.forEach(style::addLine) }
            )
            builder.setNumber(alerts.size)
        }
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build()) }
    }

    private fun line(alert: ReleaseAlert): String = when (val kind = alert.kind) {
        ReleaseAlert.Kind.OutNow -> context.getString(R.string.alerts_out_now, alert.title)

        is ReleaseAlert.Kind.NewSeason -> context.getString(R.string.alerts_new_season, alert.title, kind.season)

        is ReleaseAlert.Kind.NewEpisode ->
            context.getString(R.string.alerts_new_episode, alert.title, kind.season, kind.episode)
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.alerts_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = context.getString(R.string.alerts_channel_body) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private companion object {
        const val CHANNEL_ID = "release_alerts"
        const val NOTIFICATION_ID = 7001
        const val REQUEST_CODE = 7001
    }
}
