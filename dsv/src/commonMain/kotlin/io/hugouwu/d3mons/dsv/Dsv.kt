package io.hugouwu.d3mons.dsv

/** A parsed delimited file: a header row plus raw string cells. */
public class Table(
    public val header: List<String>,
    public val rows: List<List<String>>,
) {
    public val columns: Map<String, Int> = header.withIndex().associate { it.value to it.index }

    public fun column(name: String): List<String> {
        val index =
            columns[name] ?: throw IllegalArgumentException("no column \"$name\" in ${header}")
        return rows.map { row -> row.getOrNull(index).orEmpty() }
    }

    /** Rows keyed by header name, `null` for missing cells. */
    public fun records(): List<Map<String, String?>> = rows.map { row ->
        header.withIndex().associate { (index, name) -> name to row.getOrNull(index) }
    }
}

/**
 * RFC 4180-style delimited text: quoted cells, doubled quotes inside them, CRLF or LF rows.
 *
 * The parser is pure and total: it never throws on malformed quoting, it just keeps reading, which
 * is what you want for census files that were hand-edited forty years ago.
 */
public object Dsv {
    public fun readCsv(text: String): Table = read(text, ',')

    public fun readTsv(text: String): Table = read(text, '\t')

    public fun read(
        text: String,
        delimiter: Char = ',',
        quote: Char = '"',
    ): Table {
        val rows = parse(text, delimiter, quote)
        if (rows.isEmpty()) return Table(emptyList(), emptyList())
        return Table(rows.first(), rows.drop(1))
    }

    public fun write(
        table: Table,
        delimiter: Char = ',',
    ): String = buildString {
        append(table.header.joinToString(delimiter.toString()) { escape(it, delimiter) })
        append('\n')
        for (row in table.rows) {
            append(row.joinToString(delimiter.toString()) { escape(it, delimiter) })
            append('\n')
        }
    }

    private fun escape(
        cell: String,
        delimiter: Char,
    ): String =
        if (cell.any { it == delimiter || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + cell.replace("\"", "\"\"") + "\""
        } else {
            cell
        }

    private fun parse(
        text: String,
        delimiter: Char,
        quote: Char,
    ): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var index = 0
        var inQuotes = false

        // Strip a UTF-8 BOM if the file was saved by a spreadsheet.
        if (text.startsWith('\uFEFF')) index = 1

        while (index < text.length) {
            val character = text[index]
            when {
                inQuotes && character == quote && text.getOrNull(index + 1) == quote -> {
                    cell.append(quote)
                    index += 2
                    continue
                }
                character == quote -> inQuotes = !inQuotes
                !inQuotes && character == delimiter -> {
                    row.add(cell.toString())
                    cell.setLength(0)
                }
                !inQuotes && (character == '\n' || character == '\r') -> {
                    if (character == '\r' && text.getOrNull(index + 1) == '\n') index++
                    row.add(cell.toString())
                    cell.setLength(0)
                    rows.add(row)
                    row = mutableListOf()
                }
                else -> cell.append(character)
            }
            index++
        }

        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString())
            rows.add(row)
        }
        return rows
    }
}
