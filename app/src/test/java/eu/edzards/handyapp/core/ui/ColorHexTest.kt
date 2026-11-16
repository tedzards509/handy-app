package eu.edzards.handyapp.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorHexTest {
    @Test
    fun hexRoundTripsAndRejectsPartialInput() {
        assertEquals("039BE5", colorToHex(COLOR_PRESETS.first()))
        assertEquals(COLOR_PRESETS.first(), parseHexColor("#039be5"))
        assertNull(parseHexColor("039BE"))
        assertNull(parseHexColor("GGGGGG"))
    }
}
