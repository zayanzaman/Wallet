package com.zxn.wallet.data.backup

/** RFC 4180 CSV with spreadsheet-formula-injection protection. */
object CsvCodec {
    val HEADER = listOf("date", "type", "account", "to_account", "category", "amount", "currency", "note")
    private val dangerous = setOf('=', '+', '-', '@', '\t', '\r')

    /** Cells starting with = + - @ would be executed as formulas by Excel/Sheets: prefix them with an apostrophe. */
    fun safeText(s: String): String = if (s.isNotEmpty() && s[0] in dangerous) "'$s" else s
    fun unsafeText(s: String): String = if (s.length >= 2 && s[0] == '\'' && s[1] in dangerous) s.substring(1) else s

    fun encodeRow(cells: List<String>): String = cells.joinToString(",") { c ->
        if (c.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + c.replace("\"", "\"\"") + "\"" else c
    }

    fun parse(input: String, maxRows: Int = 100_001): List<List<String>> {
        val text = input.removePrefix("\uFEFF")
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        val delim = if (firstLine.count { it == ';' } > firstLine.count { it == ',' }) ';' else ','
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        fun endCell() { row.add(cell.toString()); cell.setLength(0) }
        fun endRow() { endCell(); if (!(row.size == 1 && row[0].isEmpty())) rows.add(row); row = ArrayList() }
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes -> if (ch == '"') { if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else inQuotes = false } else cell.append(ch)
                ch == '"' && cell.isEmpty() -> inQuotes = true
                ch == delim -> endCell()
                ch == '\n' -> endRow()
                ch == '\r' -> { if (i + 1 < text.length && text[i + 1] == '\n') i++; endRow() }
                else -> cell.append(ch)
            }
            if (rows.size > maxRows) throw BackupException("Too many rows")
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }
}
