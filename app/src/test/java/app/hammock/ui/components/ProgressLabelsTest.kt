package app.hammock.ui.components

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProgressLabelsTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources

    @Test
    fun timeLeftIsRoundedMoreCoarselyTheLongerItIs() {
        assertEquals("5 min", aboutDuration(resources, 2))
        assertEquals("45 min", aboutDuration(resources, 44))
        assertEquals("1 h", aboutDuration(resources, 66))
        assertEquals("5 h 45 min", aboutDuration(resources, 345))
        assertEquals("131 h", aboutDuration(resources, 131 * 60 + 14))
        assertEquals("10 h", aboutDuration(resources, 610))
    }
}
