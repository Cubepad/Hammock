package app.hammock.ui.theme

import androidx.compose.ui.unit.dp
import app.hammock.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TokensTest {
    @Test
    fun spacingFollowsFourDpGrid() {
        val s = Spacing()
        listOf(s.xs, s.sm, s.md, s.lg, s.xl, s.xxl, s.screenEdge, s.section, s.gutter, s.card).forEach {
            assertEquals("$it is not on the 4 dp grid", 0f, it.value % 4f)
        }
        assertEquals(20.dp, s.screenEdge)
    }

    @Test
    fun tokensSwitchTintsWithMode() {
        val light = hammockTokens(darkTheme = false)
        val dark = hammockTokens(darkTheme = true)
        assertEquals(12.dp, light.posterCorner)
        assertEquals(24.dp, light.cardCorner)
        assertEquals(32.dp, light.featureCorner)
        MediaType.entries.forEach {
            assertNotEquals(light.mediaTints.forType(it), dark.mediaTints.forType(it))
        }
    }
}
