package com.simoesctt.pocketledger.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ReceiptItem(val name: String, val amountMinor: Long)

data class ReceiptDraft(
    val title: String,
    val amountMinor: Long?,
    val date: LocalDate?,
    val category: String,
    val items: List<ReceiptItem>,
    val rawText: String
) {
    fun toEntry(): LedgerEntry = LedgerEntry(
        title = title.ifBlank { "Receipt" },
        amountMinor = amountMinor ?: 0L,
        type = EntryType.EXPENSE,
        category = category,
        date = date ?: LocalDate.now(),
        note = buildString {
            append("Receipt scan (on-device OCR — check before saving)")
            if (items.isNotEmpty()) {
                append("\nItems: ")
                append(items.joinToString("; ") { "${it.name} ${"%.2f".format(Locale.US, it.amountMinor / 100.0)}" })
            }
        }
    )
}

/**
 * Turns raw OCR text from a paper receipt into a draft expense.
 * Pure logic (no Android, no network) so it is unit-testable; the OCR itself
 * runs on-device with the bundled ML Kit model and never leaves the phone.
 */
object ReceiptParser {

    private val moneyRegex = Regex("""(?:S\$|US\$|SGD|USD|EUR|GBP|AUD|[$€£¥₹])?\s*(\d{1,3}(?:,\d{3})+|\d+)(?:\.(\d{2}))?\b""")

    private val totalHints = listOf(
        "grand total", "total due", "amount due", "balance due", "total payable",
        "net total", "nett total", "total amount", "total"
    )
    private val notTotalHints = listOf(
        "subtotal", "sub total", "sub-total", "tax", "gst", "vat", "change",
        "cash", "tendered", "rounding", "discount", "savings", "points"
    )

    fun parse(rawText: String, today: LocalDate = LocalDate.now()): ReceiptDraft {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return ReceiptDraft(
            title = merchant(lines),
            amountMinor = total(lines),
            date = date(lines.joinToString("\n"), today),
            category = category(rawText),
            items = items(lines),
            rawText = rawText
        )
    }

    private fun merchant(lines: List<String>): String {
        val skip = listOf("receipt", "tax invoice", "invoice", "welcome", "thank you", "cashier", "tel", "phone", "www.", "http")
        val candidate = lines.firstOrNull { line ->
            line.count { it.isLetter() } >= 3 &&
                skip.none { line.lowercase().contains(it) } &&
                amountsIn(line).isEmpty()
        } ?: lines.firstOrNull { it.count { c -> c.isLetter() } >= 3 }
        return (candidate ?: "Receipt").replace(Regex("\\s+"), " ").take(60).trim()
    }

    /** All money-like amounts on a line, in minor units. Bare integers only count next to a currency marker. */
    fun amountsIn(line: String): List<Long> = moneyRegex.findAll(line).mapNotNull { m ->
        val whole = m.groupValues[1].replace(",", "")
        val cents = m.groupValues[2]
        val hasCurrency = m.value.any { it in "$€£¥₹" } || Regex("(?i)SGD|USD|EUR|GBP|AUD").containsMatchIn(m.value)
        if (cents.isEmpty() && !hasCurrency) null
        else runCatching { whole.toLong() * 100 + (cents.ifEmpty { "0" }).toLong() }.getOrNull()?.takeIf { it > 0 }
    }.toList()

    private fun total(lines: List<String>): Long? {
        // Prefer an explicit total line; the strongest hint wins, last occurrence wins ties
        // (totals sit at the bottom of a receipt).
        var best: Pair<Int, Long>? = null
        lines.forEach { line ->
            val lower = line.lowercase()
            if (notTotalHints.any { lower.contains(it) }) return@forEach
            val strength = totalHints.indexOfFirst { lower.contains(it) }
            if (strength < 0) return@forEach
            val amount = amountsIn(line).maxOrNull() ?: return@forEach
            val score = totalHints.size - strength
            if (best == null || score >= best!!.first) best = score to amount
        }
        if (best != null) return best!!.second
        // No labelled total: the largest decimal amount is almost always the total.
        return lines.flatMap { amountsIn(it) }.maxOrNull()
    }

    private fun date(text: String, today: LocalDate): LocalDate? {
        val patterns = listOf(
            Regex("""\b(\d{4})-(\d{1,2})-(\d{1,2})\b""") to "ymd",
            Regex("""\b(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})\b""") to "dmy",
            Regex("""\b(\d{1,2})[/.-](\d{1,2})[/.-](\d{2})\b""") to "dmy2"
        )
        for ((regex, kind) in patterns) {
            for (m in regex.findAll(text)) {
                val (a, b, c) = m.destructured
                val parsed = runCatching {
                    when (kind) {
                        "ymd" -> LocalDate.of(a.toInt(), b.toInt(), c.toInt())
                        "dmy" -> LocalDate.of(c.toInt(), b.toInt(), a.toInt())
                        else -> LocalDate.of(2000 + c.toInt(), b.toInt(), a.toInt())
                    }
                }.getOrNull()
                if (parsed != null && parsed.year in 2000..2100 && !parsed.isAfter(today.plusDays(1))) return parsed
            }
        }
        val monthNames = listOf(
            "d MMM yyyy", "d MMMM yyyy", "MMM d, yyyy", "MMMM d, yyyy", "d-MMM-yyyy"
        )
        val dateLike = Regex("""\b\d{1,2}[\s-][A-Za-z]{3,9}[\s-]\d{4}\b|\b[A-Za-z]{3,9}\s\d{1,2},\s\d{4}\b""")
        for (m in dateLike.findAll(text)) {
            for (pattern in monthNames) {
                val parsed = runCatching {
                    LocalDate.parse(m.value.replace(Regex("\\s+"), " "), DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
                }.getOrNull()
                if (parsed != null && !parsed.isAfter(today.plusDays(1))) return parsed
            }
        }
        return null
    }

    fun category(text: String): String {
        val t = text.lowercase()
        fun has(vararg words: String) = words.any { t.contains(it) }
        return when {
            has("pharmacy", "clinic", "hospital", "dental", "guardian", "watsons") -> "Health"
            has("taxi", "grab", "gojek", "mrt", "bus ", "petrol", "shell", "esso", "caltex", "parking", "ez-link", "transitlink") -> "Transport"
            has("electric", "water bill", "singtel", "starhub", "broadband", "utilities", "town council", "conservancy") -> "Bills & utilities"
            has("cinema", "netflix", "spotify", "concert", "theatre", "movie") -> "Entertainment"
            has("hotel", "airline", "flight", "airport", "resort") -> "Travel"
            has("school", "tuition", "bookstore", "popular bookstore", "stationery") -> "Education"
            has("restaurant", "cafe", "café", "coffee", "bakery", "hawker", "food court", "kopitiam", "pizza", "burger", "sushi", "noodle", "rice", "meal", "dining", "kitchen", "eatery") -> "Food & dining"
            has("supermarket", "fairprice", "cold storage", "sheng siong", "giant", "grocery", "market") -> "Food & dining"
            else -> "Shopping"
        }
    }

    private fun items(lines: List<String>): List<ReceiptItem> {
        val result = mutableListOf<ReceiptItem>()
        for (line in lines) {
            val lower = line.lowercase()
            if ((totalHints + notTotalHints).any { lower.contains(it) }) continue
            val amounts = amountsIn(line)
            if (amounts.isEmpty()) continue
            val name = line.replace(moneyRegex, "").replace(Regex("[^A-Za-z0-9 &/'()-]"), " ")
                .replace(Regex("\\s+"), " ").trim(' ', '-', ':')
            if (name.count { it.isLetter() } < 3) continue
            result.add(ReceiptItem(name.take(48), amounts.last()))
            if (result.size >= 20) break
        }
        return result
    }
}
