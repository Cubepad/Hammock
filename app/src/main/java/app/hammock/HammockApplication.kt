package app.hammock

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.hammock.data.alerts.ReleaseAlertScheduler
import app.hammock.ui.widget.NowWidgetUpdater
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

@HiltAndroidApp
class HammockApplication :
    Application(),
    SingletonImageLoader.Factory,
    Configuration.Provider {

    @Inject
    lateinit var okHttpClient: OkHttpClient

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var releaseAlerts: ReleaseAlertScheduler

    @Inject
    lateinit var widgetUpdater: NowWidgetUpdater

    /** Lives as long as the process: keeps alerts scheduled and the widget current. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        releaseAlerts.start(appScope)
        widgetUpdater.start(appScope)
    }

    /** Coil shares the app's OkHttp client and keeps posters in a disk cache. */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient })) }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("posters"))
                .maxSizePercent(IMAGE_DISK_CACHE_PERCENT)
                .build()
        }
        .build()

    private companion object {
        const val IMAGE_DISK_CACHE_PERCENT = 0.02
    }
}
