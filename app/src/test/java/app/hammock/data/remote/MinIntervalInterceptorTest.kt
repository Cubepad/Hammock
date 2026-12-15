package app.hammock.data.remote

import app.hammock.data.remote.igdb.MinIntervalInterceptor
import org.junit.Assert.assertEquals
import org.junit.Test

class MinIntervalInterceptorTest {
    @Test
    fun spacesBurstsToFourPerSecond() {
        var now = 0L
        val sleeps = mutableListOf<Long>()
        val limiter = MinIntervalInterceptor(
            minIntervalNanos = MinIntervalInterceptor.IGDB_INTERVAL_NANOS,
            nanoTime = { now },
            sleepNanos = { sleeps += it }
        )
        repeat(5) { limiter.reserve() }
        assertEquals(listOf(250_000_000L, 500_000_000L, 750_000_000L, 1_000_000_000L), sleeps)
    }

    @Test
    fun noWaitWhenRequestsAreSpacedOut() {
        var now = 0L
        val sleeps = mutableListOf<Long>()
        val limiter = MinIntervalInterceptor(250, nanoTime = { now }, sleepNanos = { sleeps += it })
        limiter.reserve()
        now = 300
        limiter.reserve()
        assertEquals(emptyList<Long>(), sleeps)
    }
}
