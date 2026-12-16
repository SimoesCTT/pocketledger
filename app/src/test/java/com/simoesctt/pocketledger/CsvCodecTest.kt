package com.simoesctt.pocketledger

import com.simoesctt.pocketledger.data.CsvCodec
import com.simoesctt.pocketledger.data.EntryType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CsvCodecTest {
    @Test fun roundTripsQuotesCommasAndNewlines() {
        val csv = CsvCodec.encode(listOf(
            com.simoesctt.pocketledger.data.LedgerEntry(title = "Coffee, team", amountMinor = 1250, type = EntryType.EXPENSE,
                category = "Food & dining", date = LocalDate.parse("2026-12-16"), note = "first line,\nsecond \"quoted\" line")
        ))
        val decoded = CsvCodec.decode(csv).single()
        assertEquals("Coffee, team", decoded.title)
        assertEquals(1250L, decoded.amountMinor)
        assertEquals("first line,\nsecond \"quoted\" line", decoded.note)
    }

    @Test fun rejectsInvalidRows() {
        val csv = "title,amount_minor,type,category,date,account,note\nCoffee,0,EXPENSE,Food,2026-12-16,Main,"
        try {
            CsvCodec.decode(csv)
            throw AssertionError("Expected invalid CSV to be rejected")
        } catch (expected: IllegalArgumentException) {
            assertEquals(true, expected.message!!.contains("Invalid CSV"))
        }
    }
}
