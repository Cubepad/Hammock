package app.hammock

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppIntentsTest {
    @Test
    fun readsWhatEachWayInAsksFor() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNull(AppIntents.read(Intent(Intent.ACTION_MAIN)))
        assertNull(AppIntents.read(AppIntents.open(context)))
        assertEquals(Arrival.Item(7), AppIntents.read(AppIntents.open(context, 7)))
        assertEquals(Arrival.Search, AppIntents.read(Intent(AppIntents.ACTION_SEARCH)))
        assertEquals(Arrival.Pick, AppIntents.read(Intent(AppIntents.ACTION_PICK)))
        assertEquals(
            Arrival.Shared("Dune", null),
            AppIntents.read(Intent(Intent.ACTION_PROCESS_TEXT).putExtra(Intent.EXTRA_PROCESS_TEXT, "Dune"))
        )
    }

    @Test
    fun sharesKeepTheSubjectAndAreCutShort() {
        val share = Intent(Intent.ACTION_SEND)
            .putExtra(Intent.EXTRA_TEXT, "x".repeat(100_000))
            .putExtra(Intent.EXTRA_SUBJECT, "Dune")
        val arrival = AppIntents.read(share) as Arrival.Shared
        assertEquals("Dune", arrival.subject)
        assertEquals(2_000, arrival.text?.length)
        assertEquals(Arrival.Shared(null, null), AppIntents.read(Intent(Intent.ACTION_SEND)))
    }
}
