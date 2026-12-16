package com.simoesctt.pocketledger

import com.simoesctt.pocketledger.data.BackupCodec
import com.simoesctt.pocketledger.data.CategoryBudget
import com.simoesctt.pocketledger.data.ChartData
import com.simoesctt.pocketledger.data.EntryType
import com.simoesctt.pocketledger.data.Frequency
import com.simoesctt.pocketledger.data.LedgerBackup
import com.simoesctt.pocketledger.data.LedgerEntry
import com.simoesctt.pocketledger.data.RecurringEngine
import com.simoesctt.pocketledger.data.RecurringRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RecurringAndBackupTest {

    @Test fun monthlyAnchorDoesNotDrift() {
        val rule = RecurringRule(title = "Rent", amountMinor = 150000, nextDate = LocalDate.of(2026, 1, 31), anchorDay = 31)
        val feb = RecurringEngine.advance(rule.nextDate, Frequency.MONTHLY, 31)
        assertEquals(LocalDate.of(2026, 2, 28), feb)
        assertEquals(LocalDate.of(2026, 3, 31), RecurringEngine.advance(feb, Frequency.MONTHLY, 31))
    }

    @Test fun dueOccurrencesMaterialiseAndAdvance() {
        val rule = RecurringRule(title = "Netflix", amountMinor = 1998, frequency = Frequency.MONTHLY, nextDate = LocalDate.of(2026, 10, 5))
        val (due, next) = RecurringEngine.dueOccurrences(rule, LocalDate.of(2026, 12, 16))
        assertEquals(listOf(LocalDate.of(2026, 10, 5), LocalDate.of(2026, 11, 5), LocalDate.of(2026, 12, 5)), due)
        assertEquals(LocalDate.of(2027, 1, 5), next)
    }

    @Test fun pausedRuleAndCap() {
        val paused = RecurringRule(title = "Gym", amountMinor = 5000, nextDate = LocalDate.of(2026, 1, 1), active = false)
        assertTrue(RecurringEngine.dueOccurrences(paused, LocalDate.of(2026, 12, 16)).first.isEmpty())
        val weekly = RecurringRule(title = "Old", amountMinor = 100, frequency = Frequency.WEEKLY, nextDate = LocalDate.of(2020, 1, 1))
        val (due, next) = RecurringEngine.dueOccurrences(weekly, LocalDate.of(2026, 12, 16))
        assertEquals(60, due.size)
        assertTrue(next.isAfter(LocalDate.of(2026, 12, 16)))
        assertEquals(433L, RecurringEngine.monthlyEquivalentMinor(weekly.copy(amountMinor = 100)))
    }

    @Test fun jsonBackupRoundTrips() {
        val backup = LedgerBackup(
            currency = "SGD",
            entries = listOf(
                LedgerEntry(title = "Kopi \"special\", large", amountMinor = 280, type = EntryType.EXPENSE,
                    category = "Food & dining", date = LocalDate.of(2026, 12, 16), account = "Cash", note = "line1\nline2"),
                LedgerEntry(title = "Salary", amountMinor = 500000, type = EntryType.INCOME,
                    category = "Salary", date = LocalDate.of(2026, 12, 1))
            ),
            budgets = listOf(CategoryBudget("Food & dining", 60000)),
            recurring = listOf(RecurringRule(title = "Rent", amountMinor = 150000, nextDate = LocalDate.of(2027, 1, 31), anchorDay = 31))
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(backup))
        assertEquals("SGD", decoded.currency)
        assertEquals(2, decoded.entries.size)
        assertEquals("Kopi \"special\", large", decoded.entries[1].title)
        assertEquals("line1\nline2", decoded.entries[1].note)
        assertEquals(60000L, decoded.budgets.single().limitMinor)
        assertEquals(31, decoded.recurring.single().anchorDay)
        assertEquals(LocalDate.of(2027, 1, 31), decoded.recurring.single().nextDate)
    }

    @Test fun chartDataAndReport() {
        val entries = listOf(
            LedgerEntry(title = "Salary", amountMinor = 100000, type = EntryType.INCOME, category = "Salary", date = LocalDate.of(2026, 12, 1)),
            LedgerEntry(title = "Groceries", amountMinor = 30000, type = EntryType.EXPENSE, category = "Food & dining", date = LocalDate.of(2026, 12, 2)),
            LedgerEntry(title = "MRT", amountMinor = 10000, type = EntryType.EXPENSE, category = "Transport", date = LocalDate.of(2026, 12, 2))
        )
        val month = YearMonth.of(2026, 12)
        val shares = ChartData.categoryShares(entries, month)
        assertEquals("Food & dining", shares.first().category)
        assertEquals(0.75f, shares.first().fraction, 0.001f)
        assertEquals(40000L, ChartData.dailyExpenses(entries, month)[1])
        val flow = ChartData.monthlyFlow(entries, month, 6)
        assertEquals(6, flow.size)
        assertEquals(60000L, flow.last().netMinor)
        val report = ChartData.reportLines(entries, listOf(CategoryBudget("Food & dining", 25000)), month, "SGD")
        assertTrue(report.any { it.contains("over budget") })
        assertTrue(report.any { it.startsWith("Net:") })
    }
}
