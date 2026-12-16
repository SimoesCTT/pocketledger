package com.simoesctt.pocketledger.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class LedgerDatabase(context: Context) : SQLiteOpenHelper(context, "pocketledger.db", null, 1) {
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
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { }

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
