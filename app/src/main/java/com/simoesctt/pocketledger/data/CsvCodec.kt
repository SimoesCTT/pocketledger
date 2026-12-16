package com.simoesctt.pocketledger.data

import java.time.LocalDate

object CsvCodec {
    private val header = listOf("title", "amount_minor", "type", "category", "date", "account", "note")

    fun encode(entries: List<LedgerEntry>): String = buildString {
        append(header.joinToString(",") { quote(it) }).append('\n')
        entries.sortedBy { it.date }.forEach { e ->
            append(listOf(e.title, e.amountMinor.toString(), e.type.name, e.category, e.date.toString(), e.account, e.note).joinToString(",") { quote(it) }).append('\n')
        }
    }

    fun decode(csv: String): List<LedgerEntry> {
        val rows = parse(csv).filter { it.any(String::isNotBlank) }
        require(rows.isNotEmpty()) { "The CSV file is empty." }
        val first = rows.first().map { it.trim().lowercase() }
        val hasHeader = first.contains("title") && first.contains("amount_minor")
        val indexes = if (hasHeader) first.withIndex().associate { it.value to it.index } else header.withIndex().associate { it.value to it.index }
        fun value(row: List<String>, key: String, fallback: String = ""): String = row.getOrNull(indexes[key] ?: -1)?.trim() ?: fallback
        return rows.drop(if (hasHeader) 1 else 0).mapIndexedNotNull { i, row ->
            val title = value(row, "title")
            val amount = value(row, "amount_minor").toLongOrNull()
            val type = runCatching { EntryType.valueOf(value(row, "type").uppercase()) }.getOrNull()
            val date = runCatching { LocalDate.parse(value(row, "date")) }.getOrNull()
            if (title.isBlank() || amount == null || amount <= 0 || type == null || date == null) {
                throw IllegalArgumentException("Invalid CSV data on row ${i + 2}: title, positive amount_minor, type and ISO date are required.")
            }
            LedgerEntry(title = title, amountMinor = amount, type = type, category = value(row, "category", "Other").ifBlank { "Other" }, date = date, account = value(row, "account", "Main account").ifBlank { "Main account" }, note = value(row, "note"))
        }
    }

    private fun quote(value: String): String = "\"${value.replace("\"", "\"\"")}\""

    private fun parse(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>(); val field = StringBuilder(); var quoted = false; var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                ch == '"' && quoted && i + 1 < input.length && input[i + 1] == '"' -> { field.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                ch == ',' && !quoted -> { row.add(field.toString()); field.setLength(0) }
                (ch == '\n' || ch == '\r') && !quoted -> {
                    if (ch == '\r' && i + 1 < input.length && input[i + 1] == '\n') i++
                    row.add(field.toString()); field.setLength(0); rows.add(row); row = mutableListOf()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (quoted) throw IllegalArgumentException("CSV contains an unterminated quoted field.")
        if (field.isNotEmpty() || row.isNotEmpty()) { row.add(field.toString()); rows.add(row) }
        return rows
    }
}
