package com.simoesctt.pocketledger.data

import java.time.LocalDate
import kotlin.math.roundToLong

// ---------- Business suite: clients, quotes, tax invoices, receipts, contracts ----------

data class Client(
    val id: Long = 0,
    val name: String,
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val taxId: String = "",
    val notes: String = ""
)

data class BusinessProfile(
    val businessName: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val taxId: String = "",          // e.g. Singapore UEN / GST registration number
    val taxLabel: String = "GST",    // GST / VAT / Sales tax / SST …
    val taxRateBps: Int = 900,       // 9.00% Singapore GST, in basis points
    val paymentInstructions: String = "",
    val defaultTerms: String = "Payment due within 14 days of invoice date."
)

enum class DocKind { QUOTE, INVOICE, RECEIPT }
enum class DocStatus { DRAFT, SENT, ACCEPTED, PAID, OVERDUE, VOID }

data class DocItem(val description: String, val quantity: Double = 1.0, val unitPriceMinor: Long = 0) {
    val lineTotalMinor: Long get() = (quantity * unitPriceMinor).roundToLong()
}

data class BusinessDocument(
    val id: Long = 0,
    val kind: DocKind = DocKind.INVOICE,
    val number: String = "",
    val clientName: String = "",
    val clientEmail: String = "",
    val clientAddress: String = "",
    val clientTaxId: String = "",
    val issueDate: LocalDate = LocalDate.now(),
    val dueDate: LocalDate = LocalDate.now().plusDays(14),
    val status: DocStatus = DocStatus.DRAFT,
    val items: List<DocItem> = emptyList(),
    val discountMinor: Long = 0,
    val taxLabel: String = "GST",
    val taxRateBps: Int = 900,
    val taxInclusive: Boolean = false,
    val amountPaidMinor: Long = 0,
    val paymentMethod: String = "",
    val paidDate: LocalDate? = null,
    val notes: String = "",
    val terms: String = ""
) {
    val totals: DocTotals get() = BusinessCalc.totals(items, discountMinor, taxRateBps, taxInclusive)
    val balanceDueMinor: Long get() = (totals.totalMinor - amountPaidMinor).coerceAtLeast(0)
    fun isOverdue(today: LocalDate = LocalDate.now()): Boolean =
        kind == DocKind.INVOICE && status != DocStatus.PAID && status != DocStatus.VOID &&
            balanceDueMinor > 0 && dueDate.isBefore(today)
}

data class DocTotals(
    val subtotalMinor: Long,
    val discountMinor: Long,
    val taxableMinor: Long,
    val taxMinor: Long,
    val totalMinor: Long
)

object BusinessCalc {
    /**
     * Tax-exclusive: tax is added on (subtotal − discount).
     * Tax-inclusive: prices already contain tax; the tax portion is extracted.
     * All rounding is half-up to the nearest cent.
     */
    fun totals(items: List<DocItem>, discountMinor: Long, taxRateBps: Int, taxInclusive: Boolean): DocTotals {
        val subtotal = items.sumOf { it.lineTotalMinor }.coerceAtLeast(0)
        val discount = discountMinor.coerceIn(0, subtotal)
        val taxable = subtotal - discount
        val rate = taxRateBps.coerceAtLeast(0) / 10_000.0
        return if (taxInclusive) {
            val tax = if (rate == 0.0) 0 else (taxable - taxable / (1 + rate)).roundToLong()
            DocTotals(subtotal, discount, taxable - tax, tax, taxable)
        } else {
            val tax = (taxable * rate).roundToLong()
            DocTotals(subtotal, discount, taxable, tax, taxable + tax)
        }
    }

    /** INV-2026-0007 style numbers, unique against [existing]. */
    fun nextNumber(kind: DocKind, existing: Collection<String>, year: Int = LocalDate.now().year): String {
        val prefix = when (kind) { DocKind.QUOTE -> "QUO"; DocKind.INVOICE -> "INV"; DocKind.RECEIPT -> "RCT" }
        var seq = existing.count { it.startsWith("$prefix-$year-") } + 1
        while ("$prefix-$year-${seq.toString().padStart(4, '0')}" in existing) seq++
        return "$prefix-$year-${seq.toString().padStart(4, '0')}"
    }

    fun outstandingMinor(docs: List<BusinessDocument>): Long =
        docs.filter { it.kind == DocKind.INVOICE && it.status != DocStatus.VOID }.sumOf { it.balanceDueMinor }

    fun paidInMonthMinor(docs: List<BusinessDocument>, month: java.time.YearMonth): Long =
        docs.filter { it.paidDate != null && java.time.YearMonth.from(it.paidDate) == month }
            .sumOf { it.amountPaidMinor }
}

/** Line-item storage codec: one item per line, tab-separated, escaped. */
object DocItemCodec {
    fun encode(items: List<DocItem>): String = items.joinToString("\n") { item ->
        listOf(escape(item.description), item.quantity.toString(), item.unitPriceMinor.toString()).joinToString("\t")
    }

    fun decode(raw: String): List<DocItem> = raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
        val parts = line.split("\t")
        if (parts.size < 3) null else DocItem(
            description = unescape(parts[0]),
            quantity = parts[1].toDoubleOrNull() ?: 1.0,
            unitPriceMinor = parts[2].toLongOrNull() ?: 0
        )
    }

    private fun escape(s: String) = s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")
    private fun unescape(s: String) = s.replace("\\n", "\n").replace("\\t", "\t").replace("\\\\", "\\")
}

enum class ContractStatus { DRAFT, SENT, SIGNED, ACTIVE, COMPLETED, TERMINATED }

data class Contract(
    val id: Long = 0,
    val title: String,
    val clientName: String = "",
    val clientEmail: String = "",
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate? = null,
    val valueMinor: Long = 0,
    val status: ContractStatus = ContractStatus.DRAFT,
    val scope: String = "",
    val paymentTerms: String = "50% deposit to begin, balance on delivery. Invoices payable within 14 days.",
    val governingLaw: String = "Singapore",
    val signedBy: String = "",
    val signedDate: LocalDate? = null,
    val notes: String = ""
)

/** Plain-text renderings shared by the PDF export and share sheet. */
object BusinessDocuments {

    fun documentLines(doc: BusinessDocument, profile: BusinessProfile, currency: String): List<String> {
        val t = doc.totals
        val heading = when (doc.kind) {
            DocKind.QUOTE -> "QUOTATION"
            DocKind.INVOICE -> if (doc.taxRateBps > 0) "TAX INVOICE" else "INVOICE"
            DocKind.RECEIPT -> "RECEIPT"
        }
        val lines = mutableListOf<String>()
        lines += heading
        lines += "${doc.number}  ·  ${doc.status.name.lowercase().replaceFirstChar(Char::uppercase)}"
        lines += ""
        if (profile.businessName.isNotBlank()) lines += profile.businessName
        if (profile.address.isNotBlank()) lines += profile.address
        listOf(profile.email, profile.phone).filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
            ?.let { lines += it.joinToString("  ·  ") }
        if (profile.taxId.isNotBlank()) lines += "${profile.taxLabel} Reg / Tax ID: ${profile.taxId}"
        lines += ""
        lines += if (doc.kind == DocKind.RECEIPT) "Received from:" else "Bill to:"
        lines += "  ${doc.clientName}"
        if (doc.clientAddress.isNotBlank()) lines += "  ${doc.clientAddress}"
        if (doc.clientEmail.isNotBlank()) lines += "  ${doc.clientEmail}"
        if (doc.clientTaxId.isNotBlank()) lines += "  Tax ID: ${doc.clientTaxId}"
        lines += ""
        lines += "Issue date: ${doc.issueDate}"
        if (doc.kind != DocKind.RECEIPT) lines += "Due date:   ${doc.dueDate}"
        if (doc.paidDate != null) lines += "Paid date:  ${doc.paidDate}" +
            if (doc.paymentMethod.isNotBlank()) "  ·  ${doc.paymentMethod}" else ""
        lines += ""
        lines += "Description                              Qty        Amount"
        lines += "-".repeat(58)
        doc.items.forEach { item ->
            val qty = if (item.quantity % 1.0 == 0.0) item.quantity.toInt().toString() else item.quantity.toString()
            lines += "${item.description.take(36).padEnd(38)} ${qty.padStart(5)}  ${Money.format(item.lineTotalMinor, currency).padStart(12)}"
            lines += "    @ ${Money.format(item.unitPriceMinor, currency)} each"
        }
        lines += "-".repeat(58)
        lines += "Subtotal: ${Money.format(t.subtotalMinor, currency)}"
        if (t.discountMinor > 0) lines += "Discount: -${Money.format(t.discountMinor, currency)}"
        if (doc.taxRateBps > 0) {
            val rate = "%.2f".format(java.util.Locale.US, doc.taxRateBps / 100.0).trimEnd('0').trimEnd('.')
            lines += "${doc.taxLabel} $rate%${if (doc.taxInclusive) " (included)" else ""} on ${Money.format(t.taxableMinor, currency)}: ${Money.format(t.taxMinor, currency)}"
        }
        lines += "TOTAL: ${Money.format(t.totalMinor, currency)}"
        if (doc.amountPaidMinor > 0) lines += "Paid: ${Money.format(doc.amountPaidMinor, currency)}"
        if (doc.kind == DocKind.INVOICE) lines += "Balance due: ${Money.format(doc.balanceDueMinor, currency)}"
        if (doc.kind == DocKind.RECEIPT) lines += "Thank you — payment received in full${if (doc.balanceDueMinor > 0) " (balance ${Money.format(doc.balanceDueMinor, currency)} outstanding)" else ""}."
        if (profile.paymentInstructions.isNotBlank() && doc.kind == DocKind.INVOICE && doc.balanceDueMinor > 0) {
            lines += ""; lines += "Payment instructions:"; lines += profile.paymentInstructions
        }
        if (doc.terms.isNotBlank()) { lines += ""; lines += "Terms:"; lines += doc.terms }
        if (doc.notes.isNotBlank()) { lines += ""; lines += "Notes:"; lines += doc.notes }
        lines += ""
        lines += "Generated offline by PocketLedger. Amounts in $currency."
        return lines
    }

    fun contractLines(contract: Contract, profile: BusinessProfile, currency: String): List<String> {
        val provider = profile.businessName.ifBlank { "[Your business name]" }
        val client = contract.clientName.ifBlank { "[Client name]" }
        val lines = mutableListOf<String>()
        lines += "SERVICE AGREEMENT"
        lines += contract.title
        lines += ""
        lines += "This agreement is between:"
        lines += "  Provider: $provider" +
            (if (profile.address.isNotBlank()) ", ${profile.address}" else "") +
            (if (profile.taxId.isNotBlank()) " (Tax ID ${profile.taxId})" else "")
        lines += "  Client:   $client" + if (contract.clientEmail.isNotBlank()) " (${contract.clientEmail})" else ""
        lines += ""
        lines += "1. Scope of work"
        lines += contract.scope.ifBlank { "The Provider will deliver the services described in the accepted quotation." }
        lines += ""
        lines += "2. Term"
        lines += "Start: ${contract.startDate}" + (contract.endDate?.let { "  ·  End: $it" } ?: "  ·  until completion or termination under clause 7")
        lines += ""
        lines += "3. Fees"
        lines += if (contract.valueMinor > 0) "Total contract value: ${Money.format(contract.valueMinor, currency)} (plus ${profile.taxLabel} where applicable)."
        else "Fees as stated in the accepted quotation/invoice (plus ${profile.taxLabel} where applicable)."
        lines += contract.paymentTerms
        lines += ""
        lines += "4. Client responsibilities"
        lines += "The Client will provide timely access, materials and feedback reasonably required for delivery, and will review deliverables within 7 days."
        lines += ""
        lines += "5. Intellectual property"
        lines += "On full payment, the Client owns the final deliverables created specifically for the Client under this agreement. The Provider retains ownership of pre-existing tools, libraries and know-how, and may reuse general skills and experience."
        lines += ""
        lines += "6. Confidentiality"
        lines += "Each party will keep the other's non-public information confidential and use it only to perform this agreement."
        lines += ""
        lines += "7. Termination"
        lines += "Either party may terminate with 14 days' written notice. The Client will pay for work performed up to the termination date."
        lines += ""
        lines += "8. Liability"
        lines += "Neither party is liable for indirect or consequential loss. The Provider's total liability under this agreement is capped at the fees paid under it. Nothing limits liability that cannot be limited by law."
        lines += ""
        lines += "9. Governing law"
        lines += "This agreement is governed by the laws of ${contract.governingLaw}."
        if (contract.notes.isNotBlank()) { lines += ""; lines += "10. Additional terms"; lines += contract.notes }
        lines += ""
        lines += "Signed:"
        lines += ""
        lines += "For $provider: ______________________    Date: ____________"
        lines += ""
        lines += "For $client: ______________________    Date: ____________"
        if (contract.signedBy.isNotBlank()) {
            lines += ""
            lines += "Accepted electronically by ${contract.signedBy} on ${contract.signedDate ?: contract.startDate} (typed-name acceptance recorded in PocketLedger)."
        }
        lines += ""
        lines += "Template generated offline by PocketLedger — review before use; this is not legal advice."
        return lines
    }
}
