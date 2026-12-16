package com.simoesctt.pocketledger.data

import java.time.LocalDate
import java.time.YearMonth

enum class Frequency { WEEKLY, MONTHLY, YEARLY }

data class RecurringRule(
    val id: Long = 0,
    val title: String,
    val amountMinor: Long,
    val type: EntryType = EntryType.EXPENSE,
    val category: String = "Bills & utilities",
    val account: String = "Main account",
    val note: String = "",
    val frequency: Frequency = Frequency.MONTHLY,
    val nextDate: LocalDate = LocalDate.now(),
    /** Day-of-month the rule is anchored to, so 31 Jan -> 28 Feb -> 31 Mar (no drift). */
    val anchorDay: Int = nextDate.dayOfMonth,
    val active: Boolean = true
) {
    fun toEntry(date: LocalDate): LedgerEntry = LedgerEntry(
        title = title, amountMinor = amountMinor, type = type, category = category,
        date = date, account = account,
        note = listOf(note, "Recurring (${frequency.name.lowercase()})").filter { it.isNotBlank() }.joinToString(" · ")
    )
}

object RecurringEngine {

    fun advance(date: LocalDate, frequency: Frequency, anchorDay: Int): LocalDate = when (frequency) {
        Frequency.WEEKLY -> date.plusWeeks(1)
        Frequency.MONTHLY -> {
            val ym = YearMonth.from(date).plusMonths(1)
            ym.atDay(minOf(anchorDay, ym.lengthOfMonth()))
        }
        Frequency.YEARLY -> {
            val ym = YearMonth.of(date.year + 1, date.month)
            ym.atDay(minOf(anchorDay, ym.lengthOfMonth()))
        }
    }

    /**
     * Occurrences due on or before [today], plus the next future date.
     * Capped so a rule created with a date far in the past cannot flood the ledger.
     */
    fun dueOccurrences(rule: RecurringRule, today: LocalDate = LocalDate.now(), cap: Int = 60): Pair<List<LocalDate>, LocalDate> {
        if (!rule.active) return emptyList<LocalDate>() to rule.nextDate
        val due = mutableListOf<LocalDate>()
        var next = rule.nextDate
        while (!next.isAfter(today) && due.size < cap) {
            due.add(next)
            next = advance(next, rule.frequency, rule.anchorDay)
        }
        // If we hit the cap, fast-forward past today instead of materialising forever.
        while (!next.isAfter(today)) next = advance(next, rule.frequency, rule.anchorDay)
        return due to next
    }

    /** What this rule costs (or pays) in an average month, for the committed-total card. */
    fun monthlyEquivalentMinor(rule: RecurringRule): Long = when (rule.frequency) {
        Frequency.WEEKLY -> rule.amountMinor * 52 / 12
        Frequency.MONTHLY -> rule.amountMinor
        Frequency.YEARLY -> rule.amountMinor / 12
    }

    fun duplicateKey(r: RecurringRule): String =
        listOf(r.title.trim().lowercase(), r.amountMinor.toString(), r.type.name, r.category.trim().lowercase(),
            r.account.trim().lowercase(), r.frequency.name, r.nextDate.toString()).joinToString("|")
}
