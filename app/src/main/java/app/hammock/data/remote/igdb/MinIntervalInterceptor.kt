package app.hammock.data.remote.igdb

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Spaces requests at least [minIntervalNanos] apart. IGDB allows 4 requests per second, so it uses
 * 250 ms. Runs on OkHttp's worker threads, never the main thread.
 */
class MinIntervalInterceptor(
    private val minIntervalNanos: Long,
    private val nanoTime: () -> Long = System::nanoTime,
    private val sleepNanos: (Long) -> Unit = { Thread.sleep(it / 1_000_000, (it % 1_000_000).toInt()) }
) : Interceptor {
    private var nextAllowed = Long.MIN_VALUE

    override fun intercept(chain: Interceptor.Chain): Response {
        reserve()
        return chain.proceed(chain.request())
    }

    internal fun reserve() {
        val wait: Long
        synchronized(this) {
            val now = nanoTime()
            val start = if (nextAllowed == Long.MIN_VALUE) now else maxOf(now, nextAllowed)
            nextAllowed = start + minIntervalNanos
            wait = start - now
        }
        if (wait > 0) sleepNanos(wait)
    }

    companion object {
        const val IGDB_INTERVAL_NANOS = 250_000_000L
    }
}
