package com.simoesctt.pocketledger

import com.simoesctt.pocketledger.data.EntryType
import com.simoesctt.pocketledger.data.LedgerEntry
import com.simoesctt.pocketledger.data.LedgerStats
import com.simoesctt.pocketledger.data.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LedgerStatsTest {
    private fun e(title: String, minor: Long, type: EntryType, account: String = "Main account", date: String = "2026-12-10") =
        LedgerEntry(title = title, amountMinor = minor, type = type, category = "Other", date = LocalDate.parse(date), account = account)

    @Test fun accountBalancesNetPerAccount() {
        val rows = listOf(e("Salary", 300000, EntryType.INCOME), e("Rent", 120000, EntryType.EXPENSE),
            e("Cash gift", 5000, EntryType.INCOME, account = "Cash"), e("Food", 2000, EntryType.EXPENSE, account = "Cash"))
        val balances = LedgerStats.accountBalances(rows)
        assertEquals(180000L, balances.first { it.account == "Main account" }.balanceMinor)
        assertEquals(3000L, balances.first { it.account == "Cash" }.balanceMinor)
    }

    @Test fun savingsRateAndDailyAverage() {
        assertEquals(40, LedgerStats.savingsRatePercent(100000, 60000))
        assertNull(LedgerStats.savingsRatePercent(0, 60000))
        val rows = listOf(e("Food", 31000, EntryType.EXPENSE, date = "2026-11-05"))
        assertEquals(1033L, LedgerStats.averageDailyExpenseMinor(rows, YearMonth.of(2026, 11), LocalDate.parse("2026-12-16")))
    }

    @Test fun importSkipsExactDuplicates() {
        val existing = listOf(e("Coffee", 450, EntryType.EXPENSE))
        val incoming = listOf(e("Coffee", 450, EntryType.EXPENSE), e("Tea", 300, EntryType.EXPENSE), e("Tea", 300, EntryType.EXPENSE))
        assertEquals(listOf("Tea"), LedgerStats.newEntriesOnly(incoming, existing).map { it.title })
    }

    @Test fun negativeMoneyFormatsWithLeadingSign() {
        assertEquals("-S$12.34", Money.format(-1234, "SGD"))
        assertEquals("S$12.34", Money.format(1234, "SGD"))
    }
}
