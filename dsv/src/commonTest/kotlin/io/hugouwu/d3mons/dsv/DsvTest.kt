package io.hugouwu.d3mons.dsv

import kotlin.test.Test
import kotlin.test.assertEquals

class DsvTest {
    @Test
    fun parsesQuotedCellsWithEmbeddedCommasAndQuotes() {
        val text = "name,value\n\"Washington, D.C.\",\"1,234\"\n\"say \"\"hi\"\"\",7\n"

        val table = Dsv.readCsv(text)

        assertEquals(listOf("name", "value"), table.header)
        assertEquals(listOf("Washington, D.C.", "1,234"), table.rows[0])
        assertEquals(listOf("say \"hi\"", "7"), table.rows[1])
        assertEquals(listOf("1,234", "7"), table.column("value"))
    }

    @Test
    fun parsesTsvWithCommasInsideUnquotedCells() {
        val text = "\t1990\t1790\r\nAlabama\t\"4,040,587\"\t1,250\r\n"

        val table = Dsv.readTsv(text)

        assertEquals(listOf("", "1990", "1790"), table.header)
        assertEquals(listOf("Alabama", "4,040,587", "1,250"), table.rows[0])
    }

    @Test
    fun keepsPlaceholdersAndEmptyCells() {
        val table = Dsv.readTsv("state\t1800\nAlaska\t---\nOhio\t\n")

        assertEquals(listOf("---", ""), table.column("1800"))
    }

    @Test
    fun writesEscapedCells() {
        val table = Table(listOf("a", "b"), listOf(listOf("x,y", "say \"hi\"")))

        assertEquals("a,b\n\"x,y\",\"say \"\"hi\"\"\"\n", Dsv.write(table))
    }
}
