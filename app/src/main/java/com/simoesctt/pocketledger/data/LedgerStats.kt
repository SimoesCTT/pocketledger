package com.simoesctt.pocketledger.data

import java.time.LocalDate
import java.time.YearMonth

data class AccountBalance(val account: String, val balanceMinor: Long, val incomeMinor: Long, val expenseMinor: Long)

object LedgerStats {
    fun accountBalances(entries: List<LedgerEntry>): List<AccountBalance> =
        entries.groupBy { it.account.ifBlank { "Main account" } }
            .map { (account, rows) ->
                val income = rows.filter { it.type == EntryType.INCOME }.sumOf { it.amountMinor }
                val expense = rows.filter { it.type == EntryType.EXPENSE }.sumOf { it.amountMinor }
                AccountBalance(account, income - expense, income, expense)
            }.sortedByDescending { it.balanceMinor }

    /** Percent of income kept this month; null when there is no income to measure against. */
    fun savingsRatePercent(incomeMinor: Long, expenseMinor: Long): Int? =
        if (incomeMinor <= 0) null else (((incomeMinor - expenseMinor).toDouble() / incomeMinor) * 100).toInt()

    /** Average spend per elapsed day of [month] (full month once it is in the past). */
    fun averageDailyExpenseMinor(entries: List<LedgerEntry>, month: YearMonth, today: LocalDate = LocalDate.now()): Long {
        val spent = entries.filter { it.type == EntryType.EXPENSE && YearMonth.from(it.date) == month }.sumOf { it.amountMinor }
        val days = when {
            month < YearMonth.from(today) -> month.lengthOfMonth()
            month == YearMonth.from(today) -> today.dayOfMonth
            else -> 1
        }.coerceAtLeast(1)
        return spent / days
    }

    fun topExpense(entries: List<LedgerEntry>, month: YearMonth): LedgerEntry? =
        entries.filter { it.type == EntryType.EXPENSE && YearMonth.from(it.date) == month }.maxByOrNull { it.amountMinor }

    /** Identity used to skip exact duplicates on CSV re-import. */
    fun duplicateKey(e: LedgerEntry): String =
        listOf(e.title.trim().lowercase(), e.amountMinor.toString(), e.type.name, e.category.trim().lowercase(),
            e.date.toString(), e.account.trim().lowercase(), e.note.trim().lowercase()).joinToString("|")

    fun newEntriesOnly(incoming: List<LedgerEntry>, existing: List<LedgerEntry>): List<LedgerEntry> {
        val seen = existing.map { duplicateKey(it) }.toMutableSet()
        return incoming.filter { seen.add(duplicateKey(it)) }
    }
}
