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
    private val _recurring = MutableStateFlow<List<RecurringRule>>(emptyList())
    val recurring: StateFlow<List<RecurringRule>> = _recurring.asStateFlow()
    private val _clients = MutableStateFlow<List<Client>>(emptyList())
    val clients: StateFlow<List<Client>> = _clients.asStateFlow()
    private val _businessDocs = MutableStateFlow<List<BusinessDocument>>(emptyList())
    val businessDocs: StateFlow<List<BusinessDocument>> = _businessDocs.asStateFlow()
    private val _contracts = MutableStateFlow<List<Contract>>(emptyList())
    val contracts: StateFlow<List<Contract>> = _contracts.asStateFlow()
    private val _profile = MutableStateFlow(BusinessProfile())
    val profile: StateFlow<BusinessProfile> = _profile.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        // Post any recurring transactions that fell due while the app was closed.
        viewModelScope.launch {
            val created = withContext(Dispatchers.IO) { runCatching { db.materialiseRecurring() }.getOrDefault(0) }
            refresh()
            if (created > 0) _message.value = "$created recurring transaction${if (created == 1) "" else "s"} posted"
        }
    }

    fun refresh() = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            val entries = db.allEntries(); val budgets = db.budgets(); val currency = db.currency()
            val recurring = runCatching { db.recurringRules() }.getOrDefault(emptyList())
            _entries.value = entries; _budgets.value = budgets; _currency.value = currency; _recurring.value = recurring
            _clients.value = runCatching { db.clients() }.getOrDefault(emptyList())
            _businessDocs.value = runCatching { db.businessDocs() }.getOrDefault(emptyList())
            _contracts.value = runCatching { db.contracts() }.getOrDefault(emptyList())
            _profile.value = runCatching { db.businessProfile() }.getOrDefault(BusinessProfile())
        }
    }

    fun saveRecurring(rule: RecurringRule) = viewModelScope.launch {
        val created = withContext(Dispatchers.IO) {
            db.saveRecurring(rule)
            runCatching { db.materialiseRecurring() }.getOrDefault(0)
        }
        refresh()
        _message.value = if (created > 0) "Recurring saved · $created due transaction${if (created == 1) "" else "s"} posted" else "Recurring saved"
    }

    fun deleteRecurring(id: Long) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.deleteRecurring(id) }
        refresh(); _message.value = "Recurring rule deleted"
    }

    fun toggleRecurring(rule: RecurringRule) = viewModelScope.launch {
        val created = withContext(Dispatchers.IO) {
            db.saveRecurring(rule.copy(active = !rule.active))
            if (!rule.active) runCatching { db.materialiseRecurring() }.getOrDefault(0) else 0
        }
        refresh()
        _message.value = when {
            created > 0 -> "Recurring resumed · $created posted"
            rule.active -> "Recurring paused"
            else -> "Recurring resumed"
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

    // ----- Business suite -----
    fun saveProfile(profile: BusinessProfile) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.saveBusinessProfile(profile) }
        _profile.value = profile; _message.value = "Business profile saved"
    }

    fun saveClient(client: Client) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.saveClient(client) }
        refresh(); _message.value = "Client saved"
    }

    fun deleteClient(id: Long) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.deleteClient(id) }
        refresh(); _message.value = "Client deleted"
    }

    /** Saves a document, assigning the next INV/QUO/RCT number when it has none. */
    fun saveBusinessDoc(doc: BusinessDocument) = viewModelScope.launch {
        val numbered = if (doc.number.isNotBlank()) doc else doc.copy(
            number = BusinessCalc.nextNumber(doc.kind, _businessDocs.value.map { it.number })
        )
        withContext(Dispatchers.IO) { db.saveBusinessDoc(numbered) }
        refresh(); _message.value = "${numbered.number} saved"
    }

    fun deleteBusinessDoc(id: Long) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.deleteBusinessDoc(id) }
        refresh(); _message.value = "Document deleted"
    }

    /** Quote -> invoice, keeping client/items/tax; the quote is marked accepted. */
    fun convertQuoteToInvoice(quote: BusinessDocument) = viewModelScope.launch {
        val invoice = quote.copy(
            id = 0, kind = DocKind.INVOICE, number = "", status = DocStatus.DRAFT,
            issueDate = LocalDate.now(), dueDate = LocalDate.now().plusDays(14),
            notes = listOf(quote.notes, "From quotation ${quote.number}").filter { it.isNotBlank() }.joinToString("\n")
        ).let { it.copy(number = BusinessCalc.nextNumber(DocKind.INVOICE, _businessDocs.value.map { d -> d.number })) }
        withContext(Dispatchers.IO) {
            db.saveBusinessDoc(quote.copy(status = DocStatus.ACCEPTED))
            db.saveBusinessDoc(invoice)
        }
        refresh(); _message.value = "${quote.number} converted to invoice ${invoice.number}"
    }

    /**
     * Marks an invoice paid in full, issues a numbered receipt for it, and
     * records the income in the ledger (Business account) so books balance.
     */
    fun issueReceipt(invoice: BusinessDocument, paymentMethod: String) = viewModelScope.launch {
        val total = invoice.totals.totalMinor
        val receipt = invoice.copy(
            id = 0, kind = DocKind.RECEIPT, status = DocStatus.PAID,
            number = BusinessCalc.nextNumber(DocKind.RECEIPT, _businessDocs.value.map { it.number }),
            issueDate = LocalDate.now(), amountPaidMinor = total,
            paymentMethod = paymentMethod, paidDate = LocalDate.now(),
            notes = listOf(invoice.notes, "Receipt for invoice ${invoice.number}").filter { it.isNotBlank() }.joinToString("\n")
        )
        withContext(Dispatchers.IO) {
            db.saveBusinessDoc(invoice.copy(status = DocStatus.PAID, amountPaidMinor = total,
                paymentMethod = paymentMethod, paidDate = LocalDate.now()))
            db.saveBusinessDoc(receipt)
            val alreadyBooked = db.allEntries().any {
                it.type == EntryType.INCOME && it.amountMinor == total && it.note.contains(invoice.number)
            }
            if (!alreadyBooked && total > 0) db.save(LedgerEntry(
                title = "${invoice.clientName.ifBlank { "Client" }} — ${invoice.number}",
                amountMinor = total, type = EntryType.INCOME, category = "Business",
                date = LocalDate.now(), account = "Business",
                note = "Invoice ${invoice.number} paid via $paymentMethod; receipt ${receipt.number}"
            ))
        }
        refresh(); _message.value = "Receipt ${receipt.number} issued · income recorded"
    }

    fun saveContract(contract: Contract) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.saveContract(contract) }
        refresh(); _message.value = "Contract saved"
    }

    fun deleteContract(id: Long) = viewModelScope.launch {
        withContext(Dispatchers.IO) { db.deleteContract(id) }
        refresh(); _message.value = "Contract deleted"
    }

    fun exportCsv(): String = CsvCodec.encode(_entries.value)

    fun exportMonthCsv(month: YearMonth): String = CsvCodec.encode(ChartData.monthEntries(_entries.value, month))

    fun exportJson(): String = BackupCodec.encode(
        LedgerBackup(_currency.value, _entries.value, _budgets.value, _recurring.value, _clients.value, _businessDocs.value, _contracts.value, _profile.value)
    )

    fun reportLines(month: YearMonth): List<String> =
        ChartData.reportLines(_entries.value, _budgets.value, month, _currency.value)

    fun importJson(json: String) = viewModelScope.launch {
        runCatching {
            val backup = BackupCodec.decode(json)
            val freshEntries = LedgerStats.newEntriesOnly(backup.entries, _entries.value)
            val existingRules = _recurring.value.map { RecurringEngine.duplicateKey(it) }.toSet()
            val freshRules = backup.recurring.filter { RecurringEngine.duplicateKey(it) !in existingRules }
            withContext(Dispatchers.IO) {
                val inserted = db.importEntries(freshEntries)
                backup.budgets.forEach { db.saveBudget(it.category, it.limitMinor) }
                freshRules.forEach { db.saveRecurring(it) }
                val existingClients = db.clients().map { it.name.lowercase() }.toSet()
                backup.clients.filter { it.name.lowercase() !in existingClients }.forEach { db.saveClient(it) }
                val existingNumbers = db.businessDocs().map { it.number }.toSet()
                backup.businessDocs.filter { it.number !in existingNumbers }.forEach { db.saveBusinessDoc(it) }
                val existingContracts = db.contracts().map { it.title.lowercase() + "|" + it.clientName.lowercase() }.toSet()
                backup.contracts.filter { (it.title.lowercase() + "|" + it.clientName.lowercase()) !in existingContracts }
                    .forEach { db.saveContract(it) }
                if (backup.profile.businessName.isNotBlank()) db.saveBusinessProfile(backup.profile)
                inserted
            } to freshRules.size
        }.onSuccess { (count, rules) ->
            refresh()
            _message.value = "Backup imported: $count transactions, $rules recurring rules"
        }.onFailure { _message.value = it.message ?: "Could not import backup" }
    }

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

