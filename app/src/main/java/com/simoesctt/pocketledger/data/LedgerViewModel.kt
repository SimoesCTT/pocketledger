package com.simoesctt.pocketledger.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

class LedgerViewModel(application: Application) : AndroidViewModel(application) {
    private val db = LedgerDatabase(application)
    private val _entries = MutableStateFlow<List<LedgerEntry>>(emptyList())
    val entries: StateFlow<List<LedgerEntry>> = _entries.asStateFlow()
    private val _budgets = MutableStateFlow<List<CategoryBudget>>(emptyList())
    val budgets: StateFlow<List<CategoryBudget>> = _budgets.asStateFlow()
    private val _currency = MutableStateFlow("SGD")
    val currency: StateFlow<String> = _currency.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            val entries = db.allEntries(); val budgets = db.budgets(); val currency = db.currency()
            _entries.value = entries; _budgets.value = budgets; _currency.value = currency
        }
    }

    fun save(entry: LedgerEntry) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.save(entry) }
        refresh(); _message.value = "Transaction saved"
    }

    fun delete(id: Long) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.delete(id) }
        refresh(); _message.value = "Transaction deleted"
    }

    fun duplicate(entry: LedgerEntry) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.save(entry.copy(id = 0, date = LocalDate.now())) }
        refresh(); _message.value = "Transaction duplicated for today"
    }

    fun deleteBudget(category: String) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.deleteBudget(category) }
        refresh(); _message.value = "Budget removed"
    }

    fun saveBudget(category: String, limitMinor: Long) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.saveBudget(category, limitMinor) }
        refresh(); _message.value = "Budget updated"
    }

    fun setCurrency(code: String) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.setCurrency(code) }
        _currency.value = code; _message.value = "Currency updated"
    }

    fun exportCsv(): String = CsvCodec.encode(_entries.value)

    fun importCsv(csv: String) = viewModelScope.launch {
        runCatching {
            val parsed = CsvCodec.decode(csv)
            val fresh = LedgerStats.newEntriesOnly(parsed, _entries.value)
            val inserted = withContext(Dispatchers.IO) { db.importEntries(fresh) }
            inserted to (parsed.size - inserted)
        }.onSuccess { (count, skipped) ->
            refresh()
            _message.value = if (skipped > 0) "$count imported, $skipped duplicates skipped" else "$count transactions imported"
        }
            .onFailure { _message.value = it.message ?: "Could not import CSV" }
    }

    fun consumeMessage() { _message.value = null }

    fun summary(month: YearMonth = YearMonth.now()): MonthSummary {
        val monthEntries = _entries.value.filter { YearMonth.from(it.date) == month }
        val income = monthEntries.filter { it.type == EntryType.INCOME }.sumOf { it.amountMinor }
        val expense = monthEntries.filter { it.type == EntryType.EXPENSE }.sumOf { it.amountMinor }
        return MonthSummary(income, expense, income - expense, monthEntries)
    }

    fun spentFor(category: String, month: YearMonth = YearMonth.now()): Long = _entries.value
        .filter { it.type == EntryType.EXPENSE && it.category == category && YearMonth.from(it.date) == month }
        .sumOf { it.amountMinor }

    override fun onCleared() { db.close(); super.onCleared() }
}

