package com.simoesctt.pocketledger

import com.simoesctt.pocketledger.data.BusinessCalc
import com.simoesctt.pocketledger.data.BusinessDocument
import com.simoesctt.pocketledger.data.BusinessDocuments
import com.simoesctt.pocketledger.data.BusinessProfile
import com.simoesctt.pocketledger.data.Contract
import com.simoesctt.pocketledger.data.DocItem
import com.simoesctt.pocketledger.data.DocItemCodec
import com.simoesctt.pocketledger.data.DocKind
import com.simoesctt.pocketledger.data.DocStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BusinessTest {

    @Test fun gstExclusiveTotals() {
        val t = BusinessCalc.totals(listOf(DocItem("Website", 1.0, 100000), DocItem("Hosting", 12.0, 1000)), 0, 900, false)
        assertEquals(112000L, t.subtotalMinor)
        assertEquals(10080L, t.taxMinor) // 9% GST
        assertEquals(122080L, t.totalMinor)
    }

    @Test fun gstInclusiveExtractsTaxAndDiscountAppliesFirst() {
        val t = BusinessCalc.totals(listOf(DocItem("Consulting", 2.0, 5450)), 900, 900, true)
        assertEquals(10900L, t.subtotalMinor)
        assertEquals(10000L, t.totalMinor) // 109.00 - 9.00 discount, tax included
        assertEquals(826L, t.taxMinor)    // 10000 - 10000/1.09 = 825.68 -> 826
    }

    @Test fun numberingIsSequentialAndUnique() {
        assertEquals("INV-2026-0001", BusinessCalc.nextNumber(DocKind.INVOICE, emptyList(), 2026))
        assertEquals("INV-2026-0003", BusinessCalc.nextNumber(DocKind.INVOICE, listOf("INV-2026-0001", "INV-2026-0002"), 2026))
        assertEquals("RCT-2026-0001", BusinessCalc.nextNumber(DocKind.RECEIPT, listOf("INV-2026-0001"), 2026))
    }

    @Test fun outstandingAndOverdue() {
        val doc = BusinessDocument(kind = DocKind.INVOICE, number = "INV-2026-0001", clientName = "Acme",
            dueDate = LocalDate.of(2026, 12, 1), status = DocStatus.SENT,
            items = listOf(DocItem("Work", 1.0, 10000)), taxRateBps = 0, amountPaidMinor = 4000)
        assertEquals(6000L, doc.balanceDueMinor)
        assertTrue(doc.isOverdue(LocalDate.of(2026, 12, 16)))
        assertEquals(6000L, BusinessCalc.outstandingMinor(listOf(doc)))
        val paid = doc.copy(status = DocStatus.PAID, amountPaidMinor = 10000, paidDate = LocalDate.of(2026, 12, 10))
        assertEquals(10000L, BusinessCalc.paidInMonthMinor(listOf(paid), YearMonth.of(2026, 12)))
    }

    @Test fun itemCodecRoundTrips() {
        val items = listOf(DocItem("Design\tphase 1\n(revised)", 1.5, 20000), DocItem("Support", 3.0, 5000))
        assertEquals(items, DocItemCodec.decode(DocItemCodec.encode(items)))
    }

    @Test fun taxInvoiceAndContractRender() {
        val profile = BusinessProfile(businessName = "SimoesCTT", taxId = "12345678A", taxLabel = "GST", taxRateBps = 900,
            paymentInstructions = "PayNow to UEN 12345678A")
        val invoice = BusinessDocument(kind = DocKind.INVOICE, number = "INV-2026-0001", clientName = "Acme Pte Ltd",
            items = listOf(DocItem("Android app", 1.0, 500000)), terms = profile.defaultTerms)
        val lines = BusinessDocuments.documentLines(invoice, profile, "SGD")
        assertEquals("TAX INVOICE", lines.first())
        assertTrue(lines.any { it.contains("GST 9%") && it.contains("450.00") })
        assertTrue(lines.any { it.startsWith("TOTAL:") && it.contains("5,450.00") })
        assertTrue(lines.any { it.contains("PayNow") })

        val receipt = invoice.copy(kind = DocKind.RECEIPT, number = "RCT-2026-0001", status = DocStatus.PAID,
            amountPaidMinor = invoice.totals.totalMinor, paymentMethod = "PayNow", paidDate = LocalDate.of(2026, 12, 16))
        assertTrue(BusinessDocuments.documentLines(receipt, profile, "SGD").any { it.contains("payment received in full") })

        val contract = Contract(title = "App development", clientName = "Acme Pte Ltd", valueMinor = 500000,
            scope = "Build the Android app.", signedBy = "Jane Tan", signedDate = LocalDate.of(2026, 12, 16))
        val clines = BusinessDocuments.contractLines(contract, profile, "SGD")
        assertTrue(clines.any { it.contains("SERVICE AGREEMENT") })
        assertTrue(clines.any { it.contains("governed by the laws of Singapore") })
        assertTrue(clines.any { it.contains("Accepted electronically by Jane Tan") })
    }
}
