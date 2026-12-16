package com.simoesctt.pocketledger.data

import java.time.LocalDate

data class LedgerBackup(
    val currency: String,
    val entries: List<LedgerEntry>,
    val budgets: List<CategoryBudget>,
    val recurring: List<RecurringRule>,
    val clients: List<Client> = emptyList(),
    val businessDocs: List<BusinessDocument> = emptyList(),
    val contracts: List<Contract> = emptyList(),
    val profile: BusinessProfile = BusinessProfile()
)

/**
 * Full-ledger JSON backup (transactions + budgets + recurring rules + currency).
 * Hand-rolled, dependency-free and unit-testable; the file only ever goes where
 * the user picks in the system document picker.
 */
object BackupCodec {

    fun encode(backup: LedgerBackup): String = buildString {
        append("{\n  \"app\": \"PocketLedger\", \"format\": 1,\n")
        append("  \"currency\": ").append(quote(backup.currency)).append(",\n")
        append("  \"entries\": [")
        backup.entries.sortedBy { it.date }.forEachIndexed { i, e ->
            if (i > 0) append(",")
            append("\n    {\"title\": ").append(quote(e.title))
                .append(", \"amount_minor\": ").append(e.amountMinor)
                .append(", \"type\": ").append(quote(e.type.name))
                .append(", \"category\": ").append(quote(e.category))
                .append(", \"date\": ").append(quote(e.date.toString()))
                .append(", \"account\": ").append(quote(e.account))
                .append(", \"note\": ").append(quote(e.note)).append("}")
        }
        append(if (backup.entries.isEmpty()) "],\n" else "\n  ],\n")
        append("  \"budgets\": [")
        backup.budgets.forEachIndexed { i, b ->
            if (i > 0) append(", ")
            append("{\"category\": ").append(quote(b.category)).append(", \"limit_minor\": ").append(b.limitMinor).append("}")
        }
        append("],\n  \"recurring\": [")
        backup.recurring.forEachIndexed { i, r ->
            if (i > 0) append(",")
            append("\n    {\"title\": ").append(quote(r.title))
                .append(", \"amount_minor\": ").append(r.amountMinor)
                .append(", \"type\": ").append(quote(r.type.name))
                .append(", \"category\": ").append(quote(r.category))
                .append(", \"account\": ").append(quote(r.account))
                .append(", \"note\": ").append(quote(r.note))
                .append(", \"frequency\": ").append(quote(r.frequency.name))
                .append(", \"next_date\": ").append(quote(r.nextDate.toString()))
                .append(", \"anchor_day\": ").append(r.anchorDay)
                .append(", \"active\": ").append(r.active).append("}")
        }
        append(if (backup.recurring.isEmpty()) "],\n" else "\n  ],\n")
        val pr = backup.profile
        append("  \"profile\": {\"business_name\": ").append(quote(pr.businessName))
            .append(", \"email\": ").append(quote(pr.email)).append(", \"phone\": ").append(quote(pr.phone))
            .append(", \"address\": ").append(quote(pr.address)).append(", \"tax_id\": ").append(quote(pr.taxId))
            .append(", \"tax_label\": ").append(quote(pr.taxLabel)).append(", \"tax_rate_bps\": ").append(pr.taxRateBps)
            .append(", \"payment_instructions\": ").append(quote(pr.paymentInstructions))
            .append(", \"default_terms\": ").append(quote(pr.defaultTerms)).append("},\n")
        append("  \"clients\": [")
        backup.clients.forEachIndexed { i, c ->
            if (i > 0) append(", ")
            append("{\"name\": ").append(quote(c.name)).append(", \"email\": ").append(quote(c.email))
                .append(", \"phone\": ").append(quote(c.phone)).append(", \"address\": ").append(quote(c.address))
                .append(", \"tax_id\": ").append(quote(c.taxId)).append(", \"notes\": ").append(quote(c.notes)).append("}")
        }
        append("],\n  \"business_docs\": [")
        backup.businessDocs.forEachIndexed { i, d ->
            if (i > 0) append(",")
            append("\n    {\"kind\": ").append(quote(d.kind.name)).append(", \"number\": ").append(quote(d.number))
                .append(", \"client_name\": ").append(quote(d.clientName)).append(", \"client_email\": ").append(quote(d.clientEmail))
                .append(", \"client_address\": ").append(quote(d.clientAddress)).append(", \"client_tax_id\": ").append(quote(d.clientTaxId))
                .append(", \"issue_date\": ").append(quote(d.issueDate.toString())).append(", \"due_date\": ").append(quote(d.dueDate.toString()))
                .append(", \"status\": ").append(quote(d.status.name)).append(", \"items\": ").append(quote(DocItemCodec.encode(d.items)))
                .append(", \"discount_minor\": ").append(d.discountMinor).append(", \"tax_label\": ").append(quote(d.taxLabel))
                .append(", \"tax_rate_bps\": ").append(d.taxRateBps).append(", \"tax_inclusive\": ").append(d.taxInclusive)
                .append(", \"amount_paid_minor\": ").append(d.amountPaidMinor).append(", \"payment_method\": ").append(quote(d.paymentMethod))
                .append(", \"paid_date\": ").append(quote(d.paidDate?.toString() ?: ""))
                .append(", \"notes\": ").append(quote(d.notes)).append(", \"terms\": ").append(quote(d.terms)).append("}")
        }
        append(if (backup.businessDocs.isEmpty()) "],\n" else "\n  ],\n")
        append("  \"contracts\": [")
        backup.contracts.forEachIndexed { i, c ->
            if (i > 0) append(",")
            append("\n    {\"title\": ").append(quote(c.title)).append(", \"client_name\": ").append(quote(c.clientName))
                .append(", \"client_email\": ").append(quote(c.clientEmail)).append(", \"start_date\": ").append(quote(c.startDate.toString()))
                .append(", \"end_date\": ").append(quote(c.endDate?.toString() ?: "")).append(", \"value_minor\": ").append(c.valueMinor)
                .append(", \"status\": ").append(quote(c.status.name)).append(", \"scope\": ").append(quote(c.scope))
                .append(", \"payment_terms\": ").append(quote(c.paymentTerms)).append(", \"governing_law\": ").append(quote(c.governingLaw))
                .append(", \"signed_by\": ").append(quote(c.signedBy)).append(", \"signed_date\": ").append(quote(c.signedDate?.toString() ?: ""))
                .append(", \"notes\": ").append(quote(c.notes)).append("}")
        }
        append(if (backup.contracts.isEmpty()) "]\n}\n" else "\n  ]\n}\n")
    }

    fun decode(json: String): LedgerBackup {
        val root = JsonParser(json).parse() as? Map<*, *>
            ?: throw IllegalArgumentException("Not a PocketLedger backup file.")
        fun list(key: String): List<Map<*, *>> =
            (root[key] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
        fun str(m: Map<*, *>, key: String, fallback: String = ""): String = (m[key] as? String) ?: fallback
        fun long(m: Map<*, *>, key: String): Long = (m[key] as? Number)?.toLong() ?: 0L

        val entries = list("entries").mapNotNull { m ->
            val amount = long(m, "amount_minor")
            val type = runCatching { EntryType.valueOf(str(m, "type").uppercase()) }.getOrNull()
            val date = runCatching { LocalDate.parse(str(m, "date")) }.getOrNull()
            val title = str(m, "title")
            if (title.isBlank() || amount <= 0 || type == null || date == null) null
            else LedgerEntry(
                title = title, amountMinor = amount, type = type,
                category = str(m, "category", "Other").ifBlank { "Other" }, date = date,
                account = str(m, "account", "Main account").ifBlank { "Main account" },
                note = str(m, "note")
            )
        }
        val budgets = list("budgets").mapNotNull { m ->
            val category = str(m, "category"); val limit = long(m, "limit_minor")
            if (category.isBlank() || limit < 0) null else CategoryBudget(category, limit)
        }
        val recurring = list("recurring").mapNotNull { m ->
            val amount = long(m, "amount_minor")
            val type = runCatching { EntryType.valueOf(str(m, "type", "EXPENSE").uppercase()) }.getOrNull() ?: EntryType.EXPENSE
            val frequency = runCatching { Frequency.valueOf(str(m, "frequency", "MONTHLY").uppercase()) }.getOrNull() ?: Frequency.MONTHLY
            val next = runCatching { LocalDate.parse(str(m, "next_date")) }.getOrNull() ?: LocalDate.now()
            val title = str(m, "title")
            if (title.isBlank() || amount <= 0) null
            else RecurringRule(
                title = title, amountMinor = amount, type = type,
                category = str(m, "category", "Other").ifBlank { "Other" },
                account = str(m, "account", "Main account").ifBlank { "Main account" },
                note = str(m, "note"), frequency = frequency, nextDate = next,
                anchorDay = long(m, "anchor_day").toInt().takeIf { it in 1..31 } ?: next.dayOfMonth,
                active = (m["active"] as? Boolean) ?: true
            )
        }
        val profileMap = root["profile"] as? Map<*, *>
        val profile = if (profileMap == null) BusinessProfile() else BusinessProfile(
            businessName = str(profileMap, "business_name"), email = str(profileMap, "email"),
            phone = str(profileMap, "phone"), address = str(profileMap, "address"),
            taxId = str(profileMap, "tax_id"), taxLabel = str(profileMap, "tax_label", "GST").ifBlank { "GST" },
            taxRateBps = long(profileMap, "tax_rate_bps").toInt().takeIf { it in 0..10000 } ?: 900,
            paymentInstructions = str(profileMap, "payment_instructions"),
            defaultTerms = str(profileMap, "default_terms", "Payment due within 14 days of invoice date.")
        )
        val clients = list("clients").mapNotNull { m ->
            val name = str(m, "name")
            if (name.isBlank()) null else Client(name = name, email = str(m, "email"), phone = str(m, "phone"),
                address = str(m, "address"), taxId = str(m, "tax_id"), notes = str(m, "notes"))
        }
        val businessDocs = list("business_docs").mapNotNull { m ->
            val kind = runCatching { DocKind.valueOf(str(m, "kind").uppercase()) }.getOrNull() ?: return@mapNotNull null
            BusinessDocument(
                kind = kind, number = str(m, "number"), clientName = str(m, "client_name"),
                clientEmail = str(m, "client_email"), clientAddress = str(m, "client_address"),
                clientTaxId = str(m, "client_tax_id"),
                issueDate = runCatching { LocalDate.parse(str(m, "issue_date")) }.getOrNull() ?: LocalDate.now(),
                dueDate = runCatching { LocalDate.parse(str(m, "due_date")) }.getOrNull() ?: LocalDate.now().plusDays(14),
                status = runCatching { DocStatus.valueOf(str(m, "status").uppercase()) }.getOrNull() ?: DocStatus.DRAFT,
                items = DocItemCodec.decode(str(m, "items")), discountMinor = long(m, "discount_minor"),
                taxLabel = str(m, "tax_label", "GST").ifBlank { "GST" }, taxRateBps = long(m, "tax_rate_bps").toInt(),
                taxInclusive = (m["tax_inclusive"] as? Boolean) ?: false,
                amountPaidMinor = long(m, "amount_paid_minor"), paymentMethod = str(m, "payment_method"),
                paidDate = runCatching { LocalDate.parse(str(m, "paid_date")) }.getOrNull(),
                notes = str(m, "notes"), terms = str(m, "terms"))
        }
        val contracts = list("contracts").mapNotNull { m ->
            val title = str(m, "title")
            if (title.isBlank()) null else Contract(
                title = title, clientName = str(m, "client_name"), clientEmail = str(m, "client_email"),
                startDate = runCatching { LocalDate.parse(str(m, "start_date")) }.getOrNull() ?: LocalDate.now(),
                endDate = runCatching { LocalDate.parse(str(m, "end_date")) }.getOrNull(),
                valueMinor = long(m, "value_minor"),
                status = runCatching { ContractStatus.valueOf(str(m, "status").uppercase()) }.getOrNull() ?: ContractStatus.DRAFT,
                scope = str(m, "scope"), paymentTerms = str(m, "payment_terms"),
                governingLaw = str(m, "governing_law", "Singapore"), signedBy = str(m, "signed_by"),
                signedDate = runCatching { LocalDate.parse(str(m, "signed_date")) }.getOrNull(),
                notes = str(m, "notes"))
        }
        return LedgerBackup(str(root, "currency", "SGD").ifBlank { "SGD" }, entries, budgets, recurring,
            clients, businessDocs, contracts, profile)
    }

    private fun quote(value: String): String = buildString {
        append('"')
        for (ch in value) when (ch) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (ch < ' ') append("\\u%04x".format(ch.code)) else append(ch)
        }
        append('"')
    }
}

/** Minimal JSON parser: objects, arrays, strings, numbers, booleans, null. */
private class JsonParser(private val input: String) {
    private var pos = 0

    fun parse(): Any? {
        val value = value()
        skipWhitespace()
        require(pos == input.length) { "Trailing characters in backup file." }
        return value
    }

    private fun skipWhitespace() { while (pos < input.length && input[pos].isWhitespace()) pos++ }

    private fun value(): Any? {
        skipWhitespace()
        require(pos < input.length) { "Unexpected end of backup file." }
        return when (input[pos]) {
            '{' -> obj()
            '[' -> array()
            '"' -> string()
            't' -> literal("true", true)
            'f' -> literal("false", false)
            'n' -> literal("null", null)
            else -> number()
        }
    }

    private fun literal(word: String, result: Any?): Any? {
        require(input.startsWith(word, pos)) { "Invalid backup file." }
        pos += word.length
        return result
    }

    private fun obj(): Map<String, Any?> {
        pos++ // {
        val map = LinkedHashMap<String, Any?>()
        skipWhitespace()
        if (pos < input.length && input[pos] == '}') { pos++; return map }
        while (true) {
            skipWhitespace()
            val key = string()
            skipWhitespace()
            require(pos < input.length && input[pos] == ':') { "Invalid backup file." }
            pos++
            map[key] = value()
            skipWhitespace()
            require(pos < input.length) { "Invalid backup file." }
            when (input[pos]) {
                ',' -> pos++
                '}' -> { pos++; return map }
                else -> throw IllegalArgumentException("Invalid backup file.")
            }
        }
    }

    private fun array(): List<Any?> {
        pos++ // [
        val list = mutableListOf<Any?>()
        skipWhitespace()
        if (pos < input.length && input[pos] == ']') { pos++; return list }
        while (true) {
            list.add(value())
            skipWhitespace()
            require(pos < input.length) { "Invalid backup file." }
            when (input[pos]) {
                ',' -> pos++
                ']' -> { pos++; return list }
                else -> throw IllegalArgumentException("Invalid backup file.")
            }
        }
    }

    private fun string(): String {
        require(pos < input.length && input[pos] == '"') { "Invalid backup file." }
        pos++
        val sb = StringBuilder()
        while (pos < input.length) {
            val ch = input[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    require(pos < input.length) { "Invalid backup file." }
                    when (val esc = input[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'u' -> {
                            require(pos + 4 <= input.length) { "Invalid backup file." }
                            sb.append(input.substring(pos, pos + 4).toInt(16).toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("Invalid escape in backup file: \\$esc")
                    }
                }
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated string in backup file.")
    }

    private fun number(): Long {
        val start = pos
        if (pos < input.length && input[pos] == '-') pos++
        while (pos < input.length && (input[pos].isDigit() || input[pos] in ".eE+-")) pos++
        require(pos > start) { "Invalid backup file." }
        val raw = input.substring(start, pos)
        return raw.toLongOrNull() ?: raw.toDoubleOrNull()?.toLong()
            ?: throw IllegalArgumentException("Invalid number in backup file.")
    }
}
