package io.hugouwu.d3mons.format

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class FormatsTest {
    @Test
    fun siUsesOnePrefixForTheWholeRange() {
        assertEquals("1.2k", Formats.si(".1f", 1e3)(1234.0))
        assertEquals("0.0M", Formats.si(".1f", 1e6)(1234.0))
    }

    @Test
    fun precisionHelpersMatchD3() {
        assertEquals(1, Formats.precisionFixed(0.1))
        assertEquals(2, Formats.precisionFixed(0.01))
        assertEquals(3, Formats.precisionPrefix(1e3, 1e6))
        assertEquals(1, Formats.precisionRound(0.1, 1.0))
    }

    @Test
    fun parsesEverySpecifierField() {
        val specifier = Formats.specifier("08.2f")
        assertEquals(' ', specifier.fill)
        assertEquals('>', specifier.align)
        assertEquals('-', specifier.sign)
        assertNull(specifier.symbol)
        assertEquals(true, specifier.zero)
        assertEquals(8, specifier.width)
        assertEquals(2, specifier.precision)
        assertEquals("f", specifier.type)
    }

    @Test
    fun rejectsInvalidSpecifiers() {
        assertFailsWith<IllegalArgumentException> { Formats.specifier("bogus!") }
    }

    @Test
    fun groupsAndPadsIndependently() {
        assertEquals("01,234", Formats.number("06,.0f")(1234.0))
        assertEquals("001,000", Formats.number("07,.0f")(1000.0))
    }

    @Test
    fun defaultSpecifierTrimsInsignificantZeros() {
        assertEquals("0.00001234", Formats.number()(0.00001234))
        assertEquals("1,234.5", Formats.number(",.12~g")(1234.5))
    }
}
