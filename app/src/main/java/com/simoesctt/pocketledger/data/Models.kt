package com.simoesctt.pocketledger.data

import java.time.LocalDate

enum class EntryType { INCOME, EXPENSE }

data class LedgerEntry(
    val id: Long = 0,
    val title: String,
    val amountMinor: Long,
    val type: EntryType,
    val category: String,
    val date: LocalDate = LocalDate.now(),
    val account: String = "Main account",
    val note: String = ""
)

data class CategoryBudget(val category: String, val limitMinor: Long)

data class MonthSummary(
    val incomeMinor: Long,
    val expenseMinor: Long,
    val balanceMinor: Long,
    val entries: List<LedgerEntry>
)

val expenseCategories = listOf("Food & dining", "Transport", "Shopping", "Bills & utilities", "Health", "Entertainment", "Home", "Education", "Travel", "Other")
val incomeCategories = listOf("Salary", "Business", "Investment", "Gift", "Refund", "Other")
