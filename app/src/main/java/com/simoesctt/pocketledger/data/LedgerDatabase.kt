package com.simoesctt.pocketledger.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class LedgerDatabase(context: Context) : SQLiteOpenHelper(context, "pocketledger.db", null, 3) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE entries (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            amount_minor INTEGER NOT NULL CHECK(amount_minor > 0),
            type TEXT NOT NULL CHECK(type IN ('INCOME','EXPENSE')),
            category TEXT NOT NULL,
            date_epoch INTEGER NOT NULL,
            account TEXT NOT NULL DEFAULT 'Main account',
            note TEXT NOT NULL DEFAULT ''
        )""")
        db.execSQL("CREATE INDEX entries_date_idx ON entries(date_epoch DESC)")
        db.execSQL("CREATE INDEX entries_category_idx ON entries(category)")
        db.execSQL("CREATE TABLE budgets (category TEXT PRIMARY KEY, limit_minor INTEGER NOT NULL CHECK(limit_minor >= 0))")
        db.execSQL("CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        db.execSQL("INSERT INTO settings(key,value) VALUES('currency','SGD')")
        createRecurring(db)
        createBusiness(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createRecurring(db)
        if (oldVersion < 3) createBusiness(db)
    }

    private fun createBusiness(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS clients (
            id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, email TEXT NOT NULL DEFAULT '',
            phone TEXT NOT NULL DEFAULT '', address TEXT NOT NULL DEFAULT '',
            tax_id TEXT NOT NULL DEFAULT '', notes TEXT NOT NULL DEFAULT '')""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS business_docs (
            id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, number TEXT NOT NULL,
            client_name TEXT NOT NULL DEFAULT '', client_email TEXT NOT NULL DEFAULT '',
            client_address TEXT NOT NULL DEFAULT '', client_tax_id TEXT NOT NULL DEFAULT '',
            issue_epoch INTEGER NOT NULL, due_epoch INTEGER NOT NULL, status TEXT NOT NULL,
            items TEXT NOT NULL DEFAULT '', discount_minor INTEGER NOT NULL DEFAULT 0,
            tax_label TEXT NOT NULL DEFAULT 'GST', tax_rate_bps INTEGER NOT NULL DEFAULT 900,
            tax_inclusive INTEGER NOT NULL DEFAULT 0, amount_paid_minor INTEGER NOT NULL DEFAULT 0,
            payment_method TEXT NOT NULL DEFAULT '', paid_epoch INTEGER,
            notes TEXT NOT NULL DEFAULT '', terms TEXT NOT NULL DEFAULT '')""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS contracts (
            id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL,
            client_name TEXT NOT NULL DEFAULT '', client_email TEXT NOT NULL DEFAULT '',
            start_epoch INTEGER NOT NULL, end_epoch INTEGER, value_minor INTEGER NOT NULL DEFAULT 0,
            status TEXT NOT NULL, scope TEXT NOT NULL DEFAULT '', payment_terms TEXT NOT NULL DEFAULT '',
            governing_law TEXT NOT NULL DEFAULT 'Singapore', signed_by TEXT NOT NULL DEFAULT '',
            signed_epoch INTEGER, notes TEXT NOT NULL DEFAULT '')""")
    }

    private fun createRecurring(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS recurring (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            amount_minor INTEGER NOT NULL CHECK(amount_minor > 0),
            type TEXT NOT NULL CHECK(type IN ('INCOME','EXPENSE')),
            category TEXT NOT NULL,
            account TEXT NOT NULL DEFAULT 'Main account',
            note TEXT NOT NULL DEFAULT '',
            frequency TEXT NOT NULL CHECK(frequency IN ('WEEKLY','MONTHLY','YEARLY')),
            next_date_epoch INTEGER NOT NULL,
            anchor_day INTEGER NOT NULL DEFAULT 1,
            active INTEGER NOT NULL DEFAULT 1
        )""")
    }

    fun allEntries(): List<LedgerEntry> = readableDatabase.rawQuery("SELECT * FROM entries ORDER BY date_epoch DESC, id DESC", null).use { c ->
        buildList {
            while (c.moveToNext()) add(c.toEntry())
        }
    }

    fun entry(id: Long): LedgerEntry? = readableDatabase.query("entries", null, "id=?", arrayOf(id.toString()), null, null, null).use { c -> if (c.moveToFirst()) c.toEntry() else null }

    fun save(entry: LedgerEntry): Long {
        val values = ContentValues().apply {
            put("title", entry.title.trim()); put("amount_minor", entry.amountMinor); put("type", entry.type.name)
            put("category", entry.category); put("date_epoch", entry.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
            put("account", entry.account); put("note", entry.note)
        }
        return if (entry.id == 0L) writableDatabase.insertOrThrow("entries", null, values) else {
            writableDatabase.update("entries", values, "id=?", arrayOf(entry.id.toString())); entry.id
        }
    }

    fun delete(id: Long) { writableDatabase.delete("entries", "id=?", arrayOf(id.toString())) }

    fun budgets(): List<CategoryBudget> = readableDatabase.rawQuery("SELECT category,limit_minor FROM budgets ORDER BY category", null).use { c ->
        buildList { while (c.moveToNext()) add(CategoryBudget(c.getString(0), c.getLong(1))) }
    }

    fun saveBudget(category: String, limitMinor: Long) {
        val v = ContentValues().apply { put("category", category); put("limit_minor", limitMinor) }
        writableDatabase.insertWithOnConflict("budgets", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteBudget(category: String) { writableDatabase.delete("budgets", "category=?", arrayOf(category)) }

    fun currency(): String = readableDatabase.rawQuery("SELECT value FROM settings WHERE key='currency'", null).use { c -> if (c.moveToFirst()) c.getString(0) else "SGD" }
    fun setCurrency(code: String) {
        val v = ContentValues().apply { put("key", "currency"); put("value", code) }
        writableDatabase.insertWithOnConflict("settings", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun recurringRules(): List<RecurringRule> = readableDatabase.rawQuery(
        "SELECT * FROM recurring ORDER BY active DESC, next_date_epoch ASC", null
    ).use { c -> buildList { while (c.moveToNext()) add(c.toRule()) } }

    fun saveRecurring(rule: RecurringRule): Long {
        val values = ContentValues().apply {
            put("title", rule.title.trim()); put("amount_minor", rule.amountMinor); put("type", rule.type.name)
            put("category", rule.category); put("account", rule.account); put("note", rule.note)
            put("frequency", rule.frequency.name)
            put("next_date_epoch", rule.nextDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
            put("anchor_day", rule.anchorDay); put("active", if (rule.active) 1 else 0)
        }
        return if (rule.id == 0L) writableDatabase.insertOrThrow("recurring", null, values) else {
            writableDatabase.update("recurring", values, "id=?", arrayOf(rule.id.toString())); rule.id
        }
    }

    fun deleteRecurring(id: Long) { writableDatabase.delete("recurring", "id=?", arrayOf(id.toString())) }

    /**
     * Materialises every due recurring occurrence as a real transaction and
     * advances each rule. Returns how many transactions were created.
     * Existing identical entries (same day/title/amount/account) are not duplicated.
     */
    fun materialiseRecurring(today: LocalDate = LocalDate.now()): Int {
        var created = 0
        val existingKeys = allEntries().map { LedgerStats.duplicateKey(it.copy(note = "")) }.toMutableSet()
        for (rule in recurringRules()) {
            val (due, next) = RecurringEngine.dueOccurrences(rule, today)
            if (due.isEmpty()) continue
            for (date in due) {
                val entry = rule.toEntry(date)
                if (existingKeys.add(LedgerStats.duplicateKey(entry.copy(note = "")))) {
                    save(entry); created++
                }
            }
            saveRecurring(rule.copy(nextDate = next))
        }
        return created
    }

    fun setting(key: String, fallback: String = ""): String =
        readableDatabase.rawQuery("SELECT value FROM settings WHERE key=?", arrayOf(key)).use { c ->
            if (c.moveToFirst()) c.getString(0) else fallback
        }

    fun setSetting(key: String, value: String) {
        val v = ContentValues().apply { put("key", key); put("value", value) }
        writableDatabase.insertWithOnConflict("settings", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun businessProfile(): BusinessProfile = BusinessProfile(
        businessName = setting("biz_name"), email = setting("biz_email"), phone = setting("biz_phone"),
        address = setting("biz_address"), taxId = setting("biz_tax_id"),
        taxLabel = setting("biz_tax_label", "GST").ifBlank { "GST" },
        taxRateBps = setting("biz_tax_rate_bps", "900").toIntOrNull() ?: 900,
        paymentInstructions = setting("biz_payment"),
        defaultTerms = setting("biz_terms", "Payment due within 14 days of invoice date.")
    )

    fun saveBusinessProfile(profile: BusinessProfile) {
        setSetting("biz_name", profile.businessName); setSetting("biz_email", profile.email)
        setSetting("biz_phone", profile.phone); setSetting("biz_address", profile.address)
        setSetting("biz_tax_id", profile.taxId); setSetting("biz_tax_label", profile.taxLabel)
        setSetting("biz_tax_rate_bps", profile.taxRateBps.toString())
        setSetting("biz_payment", profile.paymentInstructions); setSetting("biz_terms", profile.defaultTerms)
    }

    fun clients(): List<Client> = readableDatabase.rawQuery("SELECT * FROM clients ORDER BY name", null).use { c ->
        buildList {
            while (c.moveToNext()) add(Client(
                id = c.getLong(c.getColumnIndexOrThrow("id")), name = c.getString(c.getColumnIndexOrThrow("name")),
                email = c.getString(c.getColumnIndexOrThrow("email")), phone = c.getString(c.getColumnIndexOrThrow("phone")),
                address = c.getString(c.getColumnIndexOrThrow("address")), taxId = c.getString(c.getColumnIndexOrThrow("tax_id")),
                notes = c.getString(c.getColumnIndexOrThrow("notes"))))
        }
    }

    fun saveClient(client: Client): Long {
        val v = ContentValues().apply {
            put("name", client.name.trim()); put("email", client.email); put("phone", client.phone)
            put("address", client.address); put("tax_id", client.taxId); put("notes", client.notes)
        }
        return if (client.id == 0L) writableDatabase.insertOrThrow("clients", null, v) else {
            writableDatabase.update("clients", v, "id=?", arrayOf(client.id.toString())); client.id
        }
    }

    fun deleteClient(id: Long) { writableDatabase.delete("clients", "id=?", arrayOf(id.toString())) }

    private fun epoch(date: LocalDate): Long = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun dateOf(epoch: Long): LocalDate = Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).toLocalDate()

    fun businessDocs(): List<BusinessDocument> =
        readableDatabase.rawQuery("SELECT * FROM business_docs ORDER BY issue_epoch DESC, id DESC", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val paidIdx = c.getColumnIndexOrThrow("paid_epoch")
                    add(BusinessDocument(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        kind = DocKind.valueOf(c.getString(c.getColumnIndexOrThrow("kind"))),
                        number = c.getString(c.getColumnIndexOrThrow("number")),
                        clientName = c.getString(c.getColumnIndexOrThrow("client_name")),
                        clientEmail = c.getString(c.getColumnIndexOrThrow("client_email")),
                        clientAddress = c.getString(c.getColumnIndexOrThrow("client_address")),
                        clientTaxId = c.getString(c.getColumnIndexOrThrow("client_tax_id")),
                        issueDate = dateOf(c.getLong(c.getColumnIndexOrThrow("issue_epoch"))),
                        dueDate = dateOf(c.getLong(c.getColumnIndexOrThrow("due_epoch"))),
                        status = DocStatus.valueOf(c.getString(c.getColumnIndexOrThrow("status"))),
                        items = DocItemCodec.decode(c.getString(c.getColumnIndexOrThrow("items"))),
                        discountMinor = c.getLong(c.getColumnIndexOrThrow("discount_minor")),
                        taxLabel = c.getString(c.getColumnIndexOrThrow("tax_label")),
                        taxRateBps = c.getInt(c.getColumnIndexOrThrow("tax_rate_bps")),
                        taxInclusive = c.getInt(c.getColumnIndexOrThrow("tax_inclusive")) != 0,
                        amountPaidMinor = c.getLong(c.getColumnIndexOrThrow("amount_paid_minor")),
                        paymentMethod = c.getString(c.getColumnIndexOrThrow("payment_method")),
                        paidDate = if (c.isNull(paidIdx)) null else dateOf(c.getLong(paidIdx)),
                        notes = c.getString(c.getColumnIndexOrThrow("notes")),
                        terms = c.getString(c.getColumnIndexOrThrow("terms"))))
                }
            }
        }

    fun saveBusinessDoc(doc: BusinessDocument): Long {
        val v = ContentValues().apply {
            put("kind", doc.kind.name); put("number", doc.number); put("client_name", doc.clientName)
            put("client_email", doc.clientEmail); put("client_address", doc.clientAddress); put("client_tax_id", doc.clientTaxId)
            put("issue_epoch", epoch(doc.issueDate)); put("due_epoch", epoch(doc.dueDate)); put("status", doc.status.name)
            put("items", DocItemCodec.encode(doc.items)); put("discount_minor", doc.discountMinor)
            put("tax_label", doc.taxLabel); put("tax_rate_bps", doc.taxRateBps)
            put("tax_inclusive", if (doc.taxInclusive) 1 else 0); put("amount_paid_minor", doc.amountPaidMinor)
            put("payment_method", doc.paymentMethod)
            if (doc.paidDate == null) putNull("paid_epoch") else put("paid_epoch", epoch(doc.paidDate))
            put("notes", doc.notes); put("terms", doc.terms)
        }
        return if (doc.id == 0L) writableDatabase.insertOrThrow("business_docs", null, v) else {
            writableDatabase.update("business_docs", v, "id=?", arrayOf(doc.id.toString())); doc.id
        }
    }

    fun deleteBusinessDoc(id: Long) { writableDatabase.delete("business_docs", "id=?", arrayOf(id.toString())) }

    fun contracts(): List<Contract> =
        readableDatabase.rawQuery("SELECT * FROM contracts ORDER BY start_epoch DESC, id DESC", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val endIdx = c.getColumnIndexOrThrow("end_epoch")
                    val signedIdx = c.getColumnIndexOrThrow("signed_epoch")
                    add(Contract(
                        id = c.getLong(c.getColumnIndexOrThrow("id")), title = c.getString(c.getColumnIndexOrThrow("title")),
                        clientName = c.getString(c.getColumnIndexOrThrow("client_name")),
                        clientEmail = c.getString(c.getColumnIndexOrThrow("client_email")),
                        startDate = dateOf(c.getLong(c.getColumnIndexOrThrow("start_epoch"))),
                        endDate = if (c.isNull(endIdx)) null else dateOf(c.getLong(endIdx)),
                        valueMinor = c.getLong(c.getColumnIndexOrThrow("value_minor")),
                        status = ContractStatus.valueOf(c.getString(c.getColumnIndexOrThrow("status"))),
                        scope = c.getString(c.getColumnIndexOrThrow("scope")),
                        paymentTerms = c.getString(c.getColumnIndexOrThrow("payment_terms")),
                        governingLaw = c.getString(c.getColumnIndexOrThrow("governing_law")),
                        signedBy = c.getString(c.getColumnIndexOrThrow("signed_by")),
                        signedDate = if (c.isNull(signedIdx)) null else dateOf(c.getLong(signedIdx)),
                        notes = c.getString(c.getColumnIndexOrThrow("notes"))))
                }
            }
        }

    fun saveContract(contract: Contract): Long {
        val v = ContentValues().apply {
            put("title", contract.title.trim()); put("client_name", contract.clientName); put("client_email", contract.clientEmail)
            put("start_epoch", epoch(contract.startDate))
            if (contract.endDate == null) putNull("end_epoch") else put("end_epoch", epoch(contract.endDate))
            put("value_minor", contract.valueMinor); put("status", contract.status.name); put("scope", contract.scope)
            put("payment_terms", contract.paymentTerms); put("governing_law", contract.governingLaw)
            put("signed_by", contract.signedBy)
            if (contract.signedDate == null) putNull("signed_epoch") else put("signed_epoch", epoch(contract.signedDate))
            put("notes", contract.notes)
        }
        return if (contract.id == 0L) writableDatabase.insertOrThrow("contracts", null, v) else {
            writableDatabase.update("contracts", v, "id=?", arrayOf(contract.id.toString())); contract.id
        }
    }

    fun deleteContract(id: Long) { writableDatabase.delete("contracts", "id=?", arrayOf(id.toString())) }

    fun importEntries(entries: List<LedgerEntry>): Int {
        val db = writableDatabase
        var inserted = 0
        db.beginTransaction()
        try {
            entries.forEach { e ->
                val v = ContentValues().apply {
                    put("title", e.title); put("amount_minor", e.amountMinor); put("type", e.type.name); put("category", e.category)
                    put("date_epoch", e.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()); put("account", e.account); put("note", e.note)
                }
                if (db.insert("entries", null, v) != -1L) inserted++
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return inserted
    }

    private fun android.database.Cursor.toRule(): RecurringRule {
        val next = Instant.ofEpochMilli(getLong(getColumnIndexOrThrow("next_date_epoch")))
            .atZone(ZoneId.systemDefault()).toLocalDate()
        return RecurringRule(
            id = getLong(getColumnIndexOrThrow("id")),
            title = getString(getColumnIndexOrThrow("title")),
            amountMinor = getLong(getColumnIndexOrThrow("amount_minor")),
            type = EntryType.valueOf(getString(getColumnIndexOrThrow("type"))),
            category = getString(getColumnIndexOrThrow("category")),
            account = getString(getColumnIndexOrThrow("account")),
            note = getString(getColumnIndexOrThrow("note")),
            frequency = Frequency.valueOf(getString(getColumnIndexOrThrow("frequency"))),
            nextDate = next,
            anchorDay = getInt(getColumnIndexOrThrow("anchor_day")),
            active = getInt(getColumnIndexOrThrow("active")) != 0
        )
    }

    private fun android.database.Cursor.toEntry(): LedgerEntry {
        val date = Instant.ofEpochMilli(getLong(getColumnIndexOrThrow("date_epoch"))).atZone(ZoneId.systemDefault()).toLocalDate()
        return LedgerEntry(
            id = getLong(getColumnIndexOrThrow("id")),
            title = getString(getColumnIndexOrThrow("title")),
            amountMinor = getLong(getColumnIndexOrThrow("amount_minor")),
            type = EntryType.valueOf(getString(getColumnIndexOrThrow("type"))),
            category = getString(getColumnIndexOrThrow("category")), date = date,
            account = getString(getColumnIndexOrThrow("account")), note = getString(getColumnIndexOrThrow("note"))
        )
    }
}
