package app.hammock.ui.widget

import android.graphics.Color
import android.graphics.Rect
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetArtTest {
    @Test
    fun whiteTextIsReadableOnEveryPoster() {
        val posters = listOf(Color.WHITE, Color.BLACK, Color.YELLOW, Color.CYAN, Color.RED)
        for (colour in posters) {
            val poster = createBitmap(20, 30).apply { eraseColor(colour) }
            val art = backdrop(poster, cardColour(colour), aspect = 1.8f)
            for (x in 0 until art.width) {
                for (y in 0 until art.height) {
                    val contrast = ColorUtils.calculateContrast(Color.WHITE, art[x, y])
                    assertTrue("${Integer.toHexString(colour)} at $x,$y: $contrast", contrast >= 5.0)
                }
            }
        }
    }

    @Test
    fun cropsKeepTheShapeAndTheChosenEnd() {
        // Taller than the slot: cut from the top, the bottom or in between.
        assertEquals(Rect(0, 50, 100, 150), cropRect(100, 150, aspect = 1f, bias = 1f))
        assertEquals(Rect(0, 0, 100, 150 - 50), cropRect(100, 150, aspect = 1f, bias = 0f))
        // Wider than the slot: always from both sides.
        assertEquals(Rect(25, 0, 75, 150), cropRect(100, 150, aspect = 1f / 3f, bias = 1f))
    }

    @Test
    fun theLineIsDrawnAtEveryAmount() {
        for (fraction in listOf(0f, 0.01f, 0.5f, 0.99f, 1f)) {
            val bar = waveBar(fraction, width = 53f, height = 14f, density = 2f)
            assertEquals(106 to 28, bar.width to bar.height)
            // Something at both ends: the wave or its start on the left, the rest of the line on the right.
            assertTrue((0 until bar.height).any { Color.alpha(bar[6, it]) > 0 })
            if (fraction != 0.99f) assertTrue((0 until bar.height).any { Color.alpha(bar[100, it]) > 0 })
        }
    }
}
