package com.simoesctt.pocketledger

import com.simoesctt.pocketledger.data.ReceiptParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ReceiptParserTest {

    private val today = LocalDate.of(2026, 12, 16)

    @Test fun parsesSingaporeSupermarketReceipt() {
        val draft = ReceiptParser.parse(
            """
            NTUC FAIRPRICE
            TAX INVOICE
            12/12/2026 19:42
            RICE 5KG            14.90
            EGGS 10S             3.65
            MILK 1L              2.95
            SUBTOTAL            21.50
            GST 9%               1.94
            TOTAL               23.44
            CASH                50.00
            CHANGE              26.56
            """.trimIndent(), today
        )
        assertEquals("NTUC FAIRPRICE", draft.title)
        assertEquals(2344L, draft.amountMinor)
        assertEquals(LocalDate.of(2026, 12, 12), draft.date)
        assertEquals("Food & dining", draft.category)
        assertEquals(3, draft.items.size)
    }

    @Test fun grandTotalBeatsSubtotalAndCash() {
        val draft = ReceiptParser.parse(
            "CAFE AROMA\nLatte 6.50\nCake 5.00\nSubtotal 11.50\nGRAND TOTAL S$12.54\nCash 20.00", today
        )
        assertEquals(1254L, draft.amountMinor)
        assertEquals("Food & dining", draft.category)
    }

    @Test fun fallsBackToLargestAmountWithoutTotalLabel() {
        val draft = ReceiptParser.parse("SHELL PETROL\nFuel 45.20\nDrink 2.00", today)
        assertEquals(4520L, draft.amountMinor)
        assertEquals("Transport", draft.category)
    }

    @Test fun parsesIsoAndMonthNameDates() {
        assertEquals(LocalDate.of(2026, 12, 1), ReceiptParser.parse("SHOP\n2026-12-01\nTOTAL 9.99", today).date)
        assertEquals(LocalDate.of(2026, 12, 3), ReceiptParser.parse("SHOP\n3 Dec 2026\nTOTAL 9.99", today).date)
        assertNull(ReceiptParser.parse("SHOP\nTOTAL 9.99", today).date)
    }

    @Test fun bareIntegersAreNotMoneyWithoutCurrency() {
        // Loyalty points / quantities must not become the total.
        val draft = ReceiptParser.parse("SHOP\nPoints earned 120\nItem 4.50", today)
        assertEquals(450L, draft.amountMinor)
    }

    @Test fun thousandsSeparatorAndCategoryGuesses() {
        val draft = ReceiptParser.parse("HOTEL ORCHARD\nRoom 1,299.00\nTOTAL 1,299.00", today)
        assertEquals(129900L, draft.amountMinor)
        assertEquals("Travel", draft.category)
        assertEquals("Health", ReceiptParser.category("Guardian Pharmacy receipt"))
        assertEquals("Shopping", ReceiptParser.category("Random store"))
    }
}
