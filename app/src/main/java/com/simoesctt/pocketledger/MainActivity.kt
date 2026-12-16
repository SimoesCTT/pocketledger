package com.simoesctt.pocketledger

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.simoesctt.pocketledger.data.*
import com.simoesctt.pocketledger.ui.theme.PocketLedgerTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PocketLedgerTheme { PocketLedgerApp() } }
    }
}

private enum class Tab(val label: String) { HOME("Overview"), TRANSACTIONS("Activity"), BUDGETS("Budgets"), SETTINGS("Settings") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PocketLedgerApp(vm: LedgerViewModel = viewModel()) {
    val entries by vm.entries.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val currency by vm.currency.collectAsState()
    val message by vm.message.collectAsState()
    var tab by remember { mutableStateOf(Tab.HOME) }
    var editor by remember { mutableStateOf<LedgerEntry?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(vm.exportCsv()) }
                ?: error("Could not open the selected destination")
        }.onSuccess { scope.launch { snackbar.showSnackbar("CSV export complete") } }
            .onFailure { scope.launch { snackbar.showSnackbar(it.message ?: "Export failed") } }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Could not read selected file")
        }.onSuccess { vm.importCsv(it) }.onFailure { scope.launch { snackbar.showSnackbar(it.message ?: "Import failed") } }
    }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.consumeMessage() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("PocketLedger", fontWeight = FontWeight.Bold)
                        Text(tab.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    if (tab == Tab.TRANSACTIONS) Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.padding(end = 18.dp), tint = MaterialTheme.colorScheme.primary)
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                Tab.entries.forEach { item ->
                    val icon = when (item) {
                        Tab.HOME -> Icons.Default.Home
                        Tab.TRANSACTIONS -> Icons.Default.ReceiptLong
                        Tab.BUDGETS -> Icons.Default.BarChart
                        Tab.SETTINGS -> Icons.Default.Settings
                    }
                    NavigationBarItem(selected = tab == item, onClick = { tab = item }, icon = { Icon(icon, contentDescription = item.label) }, label = { Text(item.label) })
                }
            }
        },
        floatingActionButton = {
            if (tab == Tab.HOME || tab == Tab.TRANSACTIONS) {
                ExtendedFloatingActionButton(onClick = { editor = null; showEditor = true }, icon = { Icon(Icons.Default.Add, null) }, text = { Text("Add transaction") })
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                Tab.HOME -> DashboardScreen(entries, budgets, currency, onAdd = { editor = null; showEditor = true }, onSeeAll = { tab = Tab.TRANSACTIONS }, onEdit = { editor = it; showEditor = true })
                Tab.TRANSACTIONS -> TransactionsScreen(entries, currency, onEdit = { editor = it; showEditor = true }, onDelete = vm::delete, onDuplicate = vm::duplicate)
                Tab.BUDGETS -> BudgetsScreen(budgets, entries, currency, onSave = vm::saveBudget, onDeleteBudget = vm::deleteBudget)
                Tab.SETTINGS -> SettingsScreen(currency, onCurrency = vm::setCurrency, onExport = { exportLauncher.launch("pocketledger-${LocalDate.now()}.csv") }, onImport = { importLauncher.launch(arrayOf("text/*", "text/csv", "application/csv")) })
            }
        }
    }

    if (showEditor) {
        TransactionDialog(initial = editor, currency = currency, onDismiss = { showEditor = false }, onSave = { vm.save(it); showEditor = false })
    }
}

@Composable
private fun DashboardScreen(entries: List<LedgerEntry>, budgets: List<CategoryBudget>, currency: String, onAdd: () -> Unit, onSeeAll: () -> Unit, onEdit: (LedgerEntry) -> Unit) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val monthEntries = entries.filter { YearMonth.from(it.date) == month }
    val income = monthEntries.filter { it.type == EntryType.INCOME }.sumOf { it.amountMinor }
    val expense = monthEntries.filter { it.type == EntryType.EXPENSE }.sumOf { it.amountMinor }
    val balance = income - expense
    val recent = monthEntries.take(5)
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Your money, in focus", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.Default.ChevronLeft, "Previous month") }
                    Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                    IconButton(onClick = { if (month < YearMonth.now()) month = month.plusMonths(1) }, enabled = month < YearMonth.now()) { Icon(Icons.Default.ChevronRight, "Next month") }
                    if (month != YearMonth.now()) TextButton(onClick = { month = YearMonth.now() }) { Text("Today") }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("MONTHLY NET", color = Color.White.copy(alpha = .78f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(Money.format(balance, currency), color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("Income minus expenses for ${month.format(DateTimeFormatter.ofPattern("MMMM"))}", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SummaryPill("Income", income, currency, true, Modifier.weight(1f))
                        SummaryPill("Expenses", expense, currency, false, Modifier.weight(1f))
                    }
                }
            }
        }
        item { InsightsCard(entries, month, currency) }
        item { AccountsCard(entries, currency) }
        item { SpendingTrend(entries, currency) }
        item { CategoryBreakdown(monthEntries, currency, budgets) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Recent activity", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = onSeeAll) { Text("See all") }
            }
        }
        if (recent.isEmpty()) item { EmptyState("No transactions yet", "Add your first income or expense to see your finances take shape.", onAdd = onAdd) }
        items(recent, key = { it.id }) { EntryRow(it, currency, onClick = { onEdit(it) }) }
    }
}

@Composable
private fun SummaryPill(label: String, amount: Long, currency: String, positive: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = .13f)).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(if (positive) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Column {
            Text(label, color = Color.White.copy(alpha = .75f), style = MaterialTheme.typography.labelSmall)
            Text(Money.format(amount, currency), color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun InsightsCard(entries: List<LedgerEntry>, month: YearMonth, currency: String) {
    val monthEntries = entries.filter { YearMonth.from(it.date) == month }
    val income = monthEntries.filter { it.type == EntryType.INCOME }.sumOf { it.amountMinor }
    val expense = monthEntries.filter { it.type == EntryType.EXPENSE }.sumOf { it.amountMinor }
    val rate = LedgerStats.savingsRatePercent(income, expense)
    val daily = LedgerStats.averageDailyExpenseMinor(entries, month)
    val top = LedgerStats.topExpense(entries, month)
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Insights", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(if (rate == null) "Savings rate: add income to measure it" else "Savings rate: $rate% of income kept", style = MaterialTheme.typography.bodyMedium)
            Text("Average spend: ${Money.format(daily, currency)} per day", style = MaterialTheme.typography.bodyMedium)
            if (top != null) Text("Largest expense: ${top.title} · ${Money.format(top.amountMinor, currency)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AccountsCard(entries: List<LedgerEntry>, currency: String) {
    val balances = LedgerStats.accountBalances(entries)
    if (balances.isEmpty()) return
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Accounts (all time)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            balances.forEach { b ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(b.account, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(Money.format(b.balanceMinor, currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                        color = if (b.balanceMinor < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun SpendingTrend(entries: List<LedgerEntry>, currency: String) {
    val months = (5 downTo 0).map { YearMonth.now().minusMonths(it.toLong()) }
    val values = months.map { month -> entries.filter { it.type == EntryType.EXPENSE && YearMonth.from(it.date) == month }.sumOf { it.amountMinor }.toFloat() }
    val max = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Spending trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Canvas(Modifier.fillMaxWidth().height(112.dp)) {
                val gap = 13.dp.toPx(); val barWidth = (size.width - gap * (values.size - 1)) / values.size
                values.forEachIndexed { index, value ->
                    val h = (value / max * size.height * .85f).coerceAtLeast(4.dp.toPx())
                    drawRoundRect(color = if (index == values.lastIndex) Color(0xFF176B52) else Color(0xFFDCEBE3), topLeft = androidx.compose.ui.geometry.Offset(index * (barWidth + gap), size.height - h), size = androidx.compose.ui.geometry.Size(barWidth, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                months.forEach { Text(it.month.name.take(3).lowercase().replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            val thisMonth = values.lastOrNull()?.toLong() ?: 0L
            Text("This month: ${Money.format(thisMonth, currency)} spent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CategoryBreakdown(entries: List<LedgerEntry>, currency: String, budgets: List<CategoryBudget>) {
    val spend = entries.filter { it.type == EntryType.EXPENSE }
        .groupBy { it.category }
        .mapValues { (_, values) -> values.sumOf { it.amountMinor } }
        .toList().sortedByDescending { it.second }
    if (spend.isEmpty()) return
    val total = spend.sumOf { it.second }.coerceAtLeast(1L)
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Text("Where your money goes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            spend.take(6).forEachIndexed { index, (category, amount) ->
                val fraction = amount.toFloat() / total
                val budget = budgets.firstOrNull { it.category == category }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(category, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(Money.format(amount, currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    LinearProgressIndicator(
                        progress = { fraction.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                        color = listOf(Color(0xFF176B52), Color(0xFF4C8CBA), Color(0xFFB47B42), Color(0xFF8A70B5), Color(0xFF3C9C9A), Color(0xFFB56A75))[index],
                        trackColor = Color(0xFFE8EEE9)
                    )
                    if (budget != null) {
                        val remaining = budget.limitMinor - amount
                        Text(
                            if (remaining >= 0) "${Money.format(remaining, currency)} left in budget" else "${Money.format(-remaining, currency)} over budget",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (remaining >= 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            Text("Top ${minOf(6, spend.size)} categories · ${Money.format(total, currency)} total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TransactionsScreen(entries: List<LedgerEntry>, currency: String, onEdit: (LedgerEntry) -> Unit, onDelete: (Long) -> Unit, onDuplicate: (LedgerEntry) -> Unit) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var pendingDelete by remember { mutableStateOf<LedgerEntry?>(null) }
    val filtered = entries.filter { e ->
        (query.isBlank() || listOf(e.title, e.category, e.note, e.account).any { it.contains(query, true) }) &&
            (filter == "All" || e.type.name.equals(filter, true))
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), placeholder = { Text("Search transactions") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Income", "Expense").forEach { option ->
                FilterChip(selected = filter == option, onClick = { filter = option }, label = { Text(option) })
            }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { EmptyState("Nothing found", "Try another search or add a transaction.") }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val grouped = filtered.groupBy { it.date }
                grouped.forEach { (date, dayEntries) ->
                    item(key = "date-$date") {
                        Text(date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 3.dp))
                    }
                    items(dayEntries, key = { it.id }) { entry ->
                        EntryRow(entry, currency, onClick = { onEdit(entry) }, onDelete = { pendingDelete = entry }, onDuplicate = { onDuplicate(entry) })
                    }
                }
            }
        }
    }
    pendingDelete?.let { entry ->
        AlertDialog(onDismissRequest = { pendingDelete = null }, title = { Text("Delete transaction?") }, text = { Text("${entry.title} · ${Money.format(entry.amountMinor, currency)} will be permanently removed from this device.") }, confirmButton = { TextButton(onClick = { onDelete(entry.id); pendingDelete = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } })
    }
}

@Composable
private fun EntryRow(entry: LedgerEntry, currency: String, onClick: () -> Unit, onDelete: (() -> Unit)? = null, onDuplicate: (() -> Unit)? = null) {
    val isIncome = entry.type == EntryType.INCOME
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(if (isIncome) Color(0xFFE4F3EB) else Color(0xFFFCECE9)), contentAlignment = Alignment.Center) {
            Icon(if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward, null, tint = if (isIncome) Color(0xFF176B52) else Color(0xFFB34C3F))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(entry.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("${entry.category} · ${entry.account}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text((if (isIncome) "+" else "−") + Money.format(entry.amountMinor, currency), fontWeight = FontWeight.Bold, color = if (isIncome) Color(0xFF176B52) else MaterialTheme.colorScheme.onSurface)
            if (onDelete != null) Row {
                if (onDuplicate != null) IconButton(onClick = onDuplicate, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.ContentCopy, "Duplicate for today", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp)) }
            }
            else Text(entry.date.format(DateTimeFormatter.ofPattern("d MMM")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BudgetsScreen(budgets: List<CategoryBudget>, entries: List<LedgerEntry>, currency: String, onSave: (String, Long) -> Unit, onDeleteBudget: (String) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    var selectedBudget by remember { mutableStateOf<CategoryBudget?>(null) }
    LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Monthly budgets", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Keep spending on track", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalButton(onClick = { selectedBudget = null; showDialog = true }) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(5.dp)); Text("Add") }
            }
        }
        if (budgets.isEmpty()) item { EmptyState("No budgets set", "Create a category budget to track your monthly spending.", onAdd = { selectedBudget = null; showDialog = true }) }
        items(budgets, key = { it.category }) { budget ->
            val spent = entries.filter { it.type == EntryType.EXPENSE && it.category == budget.category && YearMonth.from(it.date) == YearMonth.now() }.sumOf { it.amountMinor }
            val fraction = (spent.toFloat() / budget.limitMinor.coerceAtLeast(1)).coerceIn(0f, 1f)
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Category, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp)); Text(budget.category, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${(fraction * 100).toInt()}%", color = if (spent > budget.limitMinor) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), color = if (spent > budget.limitMinor) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, trackColor = Color(0xFFE8EEE9))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${Money.format(spent, currency)} spent", style = MaterialTheme.typography.bodySmall)
                        Text("of ${Money.format(budget.limitMinor, currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (spent > budget.limitMinor) Text("Over budget by ${Money.format(spent - budget.limitMinor, currency)}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    Row {
                        TextButton(onClick = { selectedBudget = budget; showDialog = true }) { Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("Edit budget") }
                        TextButton(onClick = { onDeleteBudget(budget.category) }) { Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(5.dp)); Text("Remove", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    if (showDialog) BudgetDialog(existing = budgets.map { it.category }, initialBudget = selectedBudget, currency = currency, onDismiss = { showDialog = false }, onSave = { category, amount -> onSave(category, amount); showDialog = false })
}

@Composable
private fun SettingsScreen(currency: String, onCurrency: (String) -> Unit, onExport: () -> Unit, onImport: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val currencies = listOf("SGD", "USD", "EUR", "GBP", "AUD", "INR", "JPY")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Preferences", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("Display currency", fontWeight = FontWeight.SemiBold)
                Text("Amounts are stored as entered; changing this setting changes the display currency only.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                Box {
                    OutlinedButton(onClick = { expanded = true }) { Text(currency); Spacer(Modifier.width(8.dp)); Text("Change") }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        currencies.forEach { code -> DropdownMenuItem(text = { Text(code) }, onClick = { onCurrency(code); expanded = false }) }
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Data & backup", fontWeight = FontWeight.SemiBold)
                Text("Your ledger is stored locally on this device. Export a CSV backup regularly if you want a portable copy.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = onExport, modifier = Modifier.fillMaxWidth()) { Text("Export transactions to CSV") }
                OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("Import transactions from CSV") }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("About PocketLedger", fontWeight = FontWeight.SemiBold)
                Text("Version 1.2.0", style = MaterialTheme.typography.bodySmall)
                Text("Private by design · Offline-first · No account required", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, body: String, onAdd: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.AccountBalanceWallet, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onAdd != null) TextButton(onClick = onAdd) { Text("Get started") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionDialog(initial: LedgerEntry?, currency: String, onDismiss: () -> Unit, onSave: (LedgerEntry) -> Unit) {
    var type by remember(initial?.id) { mutableStateOf(initial?.type ?: EntryType.EXPENSE) }
    var title by remember(initial?.id) { mutableStateOf(initial?.title ?: "") }
    var amount by remember(initial?.id) { mutableStateOf(initial?.amountMinor?.let { "%.2f".format(java.util.Locale.US, it / 100.0) } ?: "") }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: expenseCategories.first()) }
    var date by remember(initial?.id) { mutableStateOf(initial?.date?.toString() ?: LocalDate.now().toString()) }
    var account by remember(initial?.id) { mutableStateOf(initial?.account ?: "Main account") }
    var note by remember(initial?.id) { mutableStateOf(initial?.note ?: "") }
    var categoryExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val categories = if (type == EntryType.EXPENSE) expenseCategories else incomeCategories

    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (initial == null) "Add transaction" else "Edit transaction", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == EntryType.EXPENSE, onClick = { type = EntryType.EXPENSE; category = expenseCategories.first() }, label = { Text("Expense") }, modifier = Modifier.weight(1f))
                    FilterChip(selected = type == EntryType.INCOME, onClick = { type = EntryType.INCOME; category = incomeCategories.first() }, label = { Text("Income") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = amount, onValueChange = { amount = it; error = null }, label = { Text("Amount") }, prefix = { Text(Money.symbol(currency)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedTextField(value = category, onValueChange = {}, readOnly = true, label = { Text("Category") }, trailingIcon = { TextButton(onClick = { categoryExpanded = true }) { Text("Choose") } }, modifier = Modifier.fillMaxWidth())
                    DropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                        categories.forEach { item -> DropdownMenuItem(text = { Text(item) }, onClick = { category = item; categoryExpanded = false }) }
                    }
                }
                OutlinedTextField(value = date, onValueChange = { date = it; error = null }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = account, onValueChange = { account = it }, label = { Text("Account") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val minor = Money.parseMinor(amount)
                val parsedDate = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
                when {
                    title.isBlank() -> error = "Enter a description."
                    minor == null -> error = "Enter an amount greater than zero (up to 2 decimal places)."
                    parsedDate == null -> error = "Enter a valid date in YYYY-MM-DD format."
                    account.isBlank() -> error = "Enter an account name."
                    else -> onSave(LedgerEntry(id = initial?.id ?: 0, title = title.trim(), amountMinor = minor, type = type, category = category, date = parsedDate, account = account.trim(), note = note.trim()))
                }
            }) { Text("Save") }
        }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun BudgetDialog(existing: List<String>, initialBudget: CategoryBudget?, currency: String, onDismiss: () -> Unit, onSave: (String, Long) -> Unit) {
    var category by remember(initialBudget?.category) { mutableStateOf(initialBudget?.category ?: (expenseCategories - existing.toSet()).firstOrNull() ?: expenseCategories.first()) }
    var amount by remember(initialBudget?.limitMinor) { mutableStateOf(initialBudget?.limitMinor?.let { "%.2f".format(java.util.Locale.US, it / 100.0) } ?: "") }
    var expanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Set monthly budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(category); Spacer(Modifier.weight(1f)); Text("⌄") }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        expenseCategories.forEach { item -> DropdownMenuItem(text = { Text(item) }, onClick = { category = item; expanded = false }) }
                    }
                }
                OutlinedTextField(value = amount, onValueChange = { amount = it; error = null }, label = { Text("Monthly limit ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { Button(onClick = { val minor = Money.parseMinor(amount); if (minor == null) error = "Enter a valid positive amount." else onSave(category, minor) }) { Text("Save budget") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
