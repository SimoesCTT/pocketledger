package com.simoesctt.pocketledger.data

import java.time.LocalDate
import java.time.YearMonth

data class CategoryShare(val category: String, val amountMinor: Long, val fraction: Float)
data class MonthFlow(val month: YearMonth, val incomeMinor: Long, val expenseMinor: Long) {
    val netMinor: Long get() = incomeMinor - expenseMinor
}

/** Pure chart/report maths, shared by the Compose charts and the PDF report. */
object ChartData {

    fun categoryShares(entries: List<LedgerEntry>, month: YearMonth): List<CategoryShare> {
        val spend = entries.filter { it.type == EntryType.EXPENSE && YearMonth.from(it.date) == month }
            .groupBy { it.category }
            .mapValues { (_, rows) -> rows.sumOf { it.amountMinor } }
            .toList().sortedByDescending { it.second }
        val total = spend.sumOf { it.second }.coerceAtLeast(1L)
        return spend.map { (category, amount) -> CategoryShare(category, amount, amount.toFloat() / total) }
    }

    /** Income vs expense for the [months] months ending at [end] (oldest first). */
    fun monthlyFlow(entries: List<LedgerEntry>, end: YearMonth = YearMonth.now(), months: Int = 6): List<MonthFlow> =
        (months - 1 downTo 0).map { back ->
            val month = end.minusMonths(back.toLong())
            val rows = entries.filter { YearMonth.from(it.date) == month }
            MonthFlow(
                month,
                rows.filter { it.type == EntryType.INCOME }.sumOf { it.amountMinor },
                rows.filter { it.type == EntryType.EXPENSE }.sumOf { it.amountMinor }
            )
        }

    /** Expense total for each day of [month] (index 0 = day 1). */
    fun dailyExpenses(entries: List<LedgerEntry>, month: YearMonth): List<Long> {
        val days = LongArray(month.lengthOfMonth())
        entries.filter { it.type == EntryType.EXPENSE && YearMonth.from(it.date) == month }
            .forEach { days[it.date.dayOfMonth - 1] += it.amountMinor }
        return days.toList()
    }

    fun monthEntries(entries: List<LedgerEntry>, month: YearMonth): List<LedgerEntry> =
        entries.filter { YearMonth.from(it.date) == month }.sortedWith(compareBy({ it.date }, { it.id }))

    /** Plain-text monthly report; the PDF export draws exactly these lines. */
    fun reportLines(entries: List<LedgerEntry>, budgets: List<CategoryBudget>, month: YearMonth, currency: String): List<String> {
        val rows = monthEntries(entries, month)
        val income = rows.filter { it.type == EntryType.INCOME }.sumOf { it.amountMinor }
        val expense = rows.filter { it.type == EntryType.EXPENSE }.sumOf { it.amountMinor }
        val lines = mutableListOf<String>()
        lines += "PocketLedger monthly report"
        lines += month.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy")) + "  ·  currency $currency (display only)"
        lines += ""
        lines += "Income:   ${Money.format(income, currency)}"
        lines += "Expenses: ${Money.format(expense, currency)}"
        lines += "Net:      ${Money.format(income - expense, currency)}"
        LedgerStats.savingsRatePercent(income, expense)?.let { lines += "Savings rate: $it% of income kept" }
        lines += "Average spend: ${Money.format(LedgerStats.averageDailyExpenseMinor(entries, month), currency)} per day"
        lines += ""
        lines += "Spending by category"
        val shares = categoryShares(entries, month)
        if (shares.isEmpty()) lines += "  (no expenses this month)"
        shares.forEach { share ->
            val budget = budgets.firstOrNull { it.category == share.category }
            val budgetText = budget?.let {
                val remaining = it.limitMinor - share.amountMinor
                if (remaining >= 0) "  ·  ${Money.format(remaining, currency)} of budget left"
                else "  ·  ${Money.format(-remaining, currency)} over budget"
            } ?: ""
            lines += "  ${share.category}: ${Money.format(share.amountMinor, currency)} (${(share.fraction * 100).toInt()}%)$budgetText"
        }
        lines += ""
        lines += "Accounts (all time)"
        LedgerStats.accountBalances(entries).forEach { b ->
            lines += "  ${b.account}: ${Money.format(b.balanceMinor, currency)}"
        }
        lines += ""
        lines += "Transactions (${rows.size})"
        rows.forEach { e ->
            val sign = if (e.type == EntryType.INCOME) "+" else "-"
            lines += "  ${e.date}  ${e.title}  [${e.category} · ${e.account}]  $sign${Money.format(e.amountMinor, currency)}"
        }
        lines += ""
        lines += "Generated offline by PocketLedger on ${LocalDate.now()}. No data left this device."
        return lines
    }
}
