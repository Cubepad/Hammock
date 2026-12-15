package app.hammock.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class LicencesTest {
    @Test
    fun reflowJoinsWrappedLinesAndKeepsParagraphs() {
        val text = "MIT License\r\n\r\nPermission is hereby granted,\r\n  free of charge.\r\n   \r\n" +
            "THE SOFTWARE\nIS PROVIDED\n"
        assertEquals(
            "MIT License\n\nPermission is hereby granted, free of charge.\n\nTHE SOFTWARE IS PROVIDED",
            reflow(text)
        )
    }
}
