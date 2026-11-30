package io.hugouwu.d3mons.color

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ColorTest {
    @Test
    fun channelsRoundTripThroughHex() {
        val color = Color.rgb(0x12, 0x34, 0x56)
        assertEquals("#123456", color.toHex())
        assertEquals(color, Color.parse("#123456"))
        assertEquals(Color.rgb(0x11, 0x22, 0x33), Color.parse("#123"))
    }

    @Test
    fun alphaIsPartOfHexWhenNotOpaque() {
        val color = Color.rgba(0x12, 0x34, 0x56, 0.5)
        assertEquals(128, color.alpha)
        assertEquals("#12345680", color.toHex())
        assertEquals(color, Color.parse("#12345680"))
    }

    @Test
    fun parsesFunctionalNotation() {
        assertEquals(Color.rgb(255, 0, 0), Color.parse("rgb(255, 0, 0)"))
        assertEquals(Color.rgb(255, 0, 0), Color.parse("rgb(100%, 0%, 0%)"))
        assertEquals(Color.rgba(10, 20, 30, 128), Color.parse("rgba(10, 20, 30, 0.5)"))
    }

    @Test
    fun rejectsGarbage() {
        assertNull(Color.parse("steelblue"))
        assertNull(Color.parse("#12"))
        assertNull(Color.parse("rgb(1, 2)"))
        assertNull(Color.parse("rgb(a, b, c)"))
    }

    @Test
    fun withAlphaReplacesOnlyAlpha() {
        val color = Color.rgb(1, 2, 3)
        assertEquals("#01020304", color.withAlpha(4).toHex())
        assertEquals("#010203", color.withAlpha(4).withAlpha(255).toHex())
    }
}
