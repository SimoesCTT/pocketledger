package com.simoesctt.pocketledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.simoesctt.pocketledger.data.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * Business tab: profile, clients, quotations, tax invoices, issued receipts
 * and contracts. Everything is stored locally; PDFs/text are exported or
 * shared only when the user taps export/share.
 */
@Composable
internal fun BusinessScreen(
    clients: List<Client>,
    docs: List<BusinessDocument>,
    contracts: List<Contract>,
    profile: BusinessProfile,
    currency: String,
    onSaveProfile: (BusinessProfile) -> Unit,
    onSaveClient: (Client) -> Unit,
    onDeleteClient: (Long) -> Unit,
    onSaveDoc: (BusinessDocument) -> Unit,
    onDeleteDoc: (Long) -> Unit,
    onConvertQuote: (BusinessDocument) -> Unit,
    onIssueReceipt: (BusinessDocument, String) -> Unit,
    onSaveContract: (Contract) -> Unit,
    onDeleteContract: (Long) -> Unit,
    onExportPdf: (List<String>, String) -> Unit,
    onShareText: (String, String) -> Unit
) {
    var filter by remember { mutableStateOf("All") }
    var showProfile by remember { mutableStateOf(false) }
    var clientEditor by remember { mutableStateOf<Client?>(null) }
    var showClientEditor by remember { mutableStateOf(false) }
    var docEditor by remember { mutableStateOf<BusinessDocument?>(null) }
    var showDocEditor by remember { mutableStateOf(false) }
    var contractEditor by remember { mutableStateOf<Contract?>(null) }
    var showContractEditor by remember { mutableStateOf(false) }
    var receiptFor by remember { mutableStateOf<BusinessDocument?>(null) }
    var signFor by remember { mutableStateOf<Contract?>(null) }
    var deleteDoc by remember { mutableStateOf<BusinessDocument?>(null) }
    var deleteContract by remember { mutableStateOf<Contract?>(null) }
    var deleteClient by remember { mutableStateOf<Client?>(null) }

    fun newDoc(kind: DocKind, client: Client? = null) {
        docEditor = BusinessDocument(
            kind = kind,
            clientName = client?.name ?: "", clientEmail = client?.email ?: "",
            clientAddress = client?.address ?: "", clientTaxId = client?.taxId ?: "",
            taxLabel = profile.taxLabel, taxRateBps = profile.taxRateBps,
            terms = profile.defaultTerms
        )
        showDocEditor = true
    }

    val outstanding = BusinessCalc.outstandingMinor(docs)
    val paidThisMonth = BusinessCalc.paidInMonthMinor(docs, YearMonth.now())
    val overdue = docs.count { it.isOverdue() }
    val filteredDocs = docs.filter {
        filter == "All" || it.kind.name.equals(filter.removeSuffix("s"), ignoreCase = true)
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Business", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Quotes, tax invoices, receipts, clients and contracts — offline, on this phone.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("OUTSTANDING", color = Color.White.copy(alpha = .78f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(Money.format(outstanding, currency), color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Paid this month: ${Money.format(paidThisMonth, currency)}" +
                        if (overdue > 0) "  ·  $overdue overdue" else "",
                        color = Color.White.copy(alpha = .88f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.BusinessCenter, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(profile.businessName.ifBlank { "Set up your business" }, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { showProfile = true }) { Text(if (profile.businessName.isBlank()) "Set up" else "Edit") }
                    }
                    Text(
                        if (profile.businessName.isBlank()) "Add your business name, tax ID (UEN/GST), ${profile.taxLabel} rate and payment instructions so invoices print correctly."
                        else listOf(
                            profile.taxId.takeIf { it.isNotBlank() }?.let { "Tax ID $it" },
                            "${profile.taxLabel} ${"%.2f".format(java.util.Locale.US, profile.taxRateBps / 100.0).trimEnd('0').trimEnd('.')}%",
                            profile.email.takeIf { it.isNotBlank() }
                        ).filterNotNull().joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { newDoc(DocKind.INVOICE) }, modifier = Modifier.weight(1f)) { Text("Invoice", maxLines = 1, softWrap = false) }
                OutlinedButton(onClick = { newDoc(DocKind.QUOTE) }, modifier = Modifier.weight(1f)) { Text("Quote", maxLines = 1, softWrap = false) }
                OutlinedButton(onClick = { newDoc(DocKind.RECEIPT) }, modifier = Modifier.weight(1f)) { Text("Receipt", maxLines = 1, softWrap = false) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Invoices", "Quotes", "Receipts").forEach { option ->
                    FilterChip(selected = filter == option, onClick = { filter = option }, label = { Text(option, maxLines = 1, softWrap = false) })
                }
            }
        }
        if (filteredDocs.isEmpty()) item {
            Text("No ${filter.lowercase()} yet. Create one above — numbering (INV/QUO/RCT), ${profile.taxLabel} and totals are automatic.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp))
        }
        items(filteredDocs, key = { "doc-${it.id}" }) { doc ->
            val totals = doc.totals
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.ReceiptLong, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text("${doc.number} · ${doc.clientName.ifBlank { "No client" }}", fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text("${doc.kind.name.lowercase().replaceFirstChar(Char::uppercase)} · ${doc.issueDate} · due ${doc.dueDate}",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Money.format(totals.totalMinor, currency), fontWeight = FontWeight.Bold)
                            Text(
                                when {
                                    doc.isOverdue() -> "OVERDUE"
                                    doc.kind == DocKind.INVOICE && doc.balanceDueMinor > 0 -> "Due ${Money.format(doc.balanceDueMinor, currency)}"
                                    else -> doc.status.name.lowercase().replaceFirstChar(Char::uppercase)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (doc.isOverdue()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (doc.taxRateBps > 0) Text("${doc.taxLabel} included in total: ${Money.format(totals.taxMinor, currency)}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = {
                            onExportPdf(BusinessDocuments.documentLines(doc, profile, currency), "${doc.number}.pdf")
                        }) { Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("PDF") }
                        TextButton(onClick = {
                            onShareText(BusinessDocuments.documentLines(doc, profile, currency).joinToString("\n"), doc.number)
                        }) { Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Share") }
                        TextButton(onClick = { docEditor = doc; showDocEditor = true }) {
                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Edit")
                        }
                        TextButton(onClick = { deleteDoc = doc }) {
                            Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (doc.kind == DocKind.QUOTE && doc.status != DocStatus.ACCEPTED) {
                            OutlinedButton(onClick = { onConvertQuote(doc) }) { Text("Convert to invoice") }
                        }
                        if (doc.kind == DocKind.INVOICE && doc.balanceDueMinor > 0 && doc.status != DocStatus.VOID) {
                            Button(onClick = { receiptFor = doc }) { Text("Mark paid · issue receipt") }
                        }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Contracts", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                FilledTonalButton(onClick = { contractEditor = null; showContractEditor = true }) {
                    Icon(Icons.Default.Add, null); Spacer(Modifier.width(5.dp)); Text("New contract")
                }
            }
        }
        if (contracts.isEmpty()) item {
            Text("No contracts yet. Generate a service agreement from a template — scope, fees, IP, confidentiality, termination, governing law and signature blocks.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(contracts, key = { "contract-${it.id}" }) { contract ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(contract.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text("${contract.clientName} · from ${contract.startDate}" +
                                (contract.endDate?.let { " to $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (contract.valueMinor > 0) Text(Money.format(contract.valueMinor, currency), fontWeight = FontWeight.Bold)
                            Text(contract.status.name.lowercase().replaceFirstChar(Char::uppercase),
                                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
                                color = if (contract.status == ContractStatus.SIGNED || contract.status == ContractStatus.ACTIVE)
                                    Color(0xFF176B52) else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (contract.signedBy.isNotBlank()) Text("Signed by ${contract.signedBy} on ${contract.signedDate}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = {
                            onExportPdf(BusinessDocuments.contractLines(contract, profile, currency),
                                "contract-${contract.title.replace(Regex("[^A-Za-z0-9]+"), "-").take(40)}.pdf")
                        }) { Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("PDF") }
                        TextButton(onClick = {
                            onShareText(BusinessDocuments.contractLines(contract, profile, currency).joinToString("\n"), contract.title)
                        }) { Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Share") }
                        TextButton(onClick = { contractEditor = contract; showContractEditor = true }) {
                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Edit")
                        }
                        TextButton(onClick = { deleteContract = contract }) {
                            Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (contract.status == ContractStatus.DRAFT || contract.status == ContractStatus.SENT) {
                        OutlinedButton(onClick = { signFor = contract }) { Text("Record signature") }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Clients", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                FilledTonalButton(onClick = { clientEditor = null; showClientEditor = true }) {
                    Icon(Icons.Default.Add, null); Spacer(Modifier.width(5.dp)); Text("Add client")
                }
            }
        }
        if (clients.isEmpty()) item {
            Text("No clients saved yet. Clients pre-fill invoices, quotes, receipts and contracts.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(clients, key = { "client-${it.id}" }) { client ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(client.name, fontWeight = FontWeight.SemiBold)
                    listOf(client.email, client.phone, client.address, client.taxId.takeIf { it.isNotBlank() }?.let { "Tax ID $it" } ?: "")
                        .filter { it.isNotBlank() }.forEach {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = { newDoc(DocKind.INVOICE, client) }) { Text("Invoice") }
                        TextButton(onClick = { newDoc(DocKind.QUOTE, client) }) { Text("Quote") }
                        TextButton(onClick = { clientEditor = client; showClientEditor = true }) {
                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Edit")
                        }
                        TextButton(onClick = { deleteClient = client }) {
                            Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }

    if (showProfile) ProfileDialog(profile, onDismiss = { showProfile = false }) { onSaveProfile(it); showProfile = false }
    if (showClientEditor) ClientDialog(clientEditor, onDismiss = { showClientEditor = false }) { onSaveClient(it); showClientEditor = false }
    if (showDocEditor) DocumentDialog(docEditor, clients, profile, currency, onDismiss = { showDocEditor = false }) {
        onSaveDoc(it); showDocEditor = false
    }
    if (showContractEditor) ContractDialog(contractEditor, clients, currency, onDismiss = { showContractEditor = false }) {
        onSaveContract(it); showContractEditor = false
    }
    receiptFor?.let { doc ->
        var method by remember(doc.id) { mutableStateOf("PayNow") }
        AlertDialog(onDismissRequest = { receiptFor = null }, title = { Text("Issue receipt for ${doc.number}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${doc.clientName} · ${Money.format(doc.totals.totalMinor, currency)} paid in full today. " +
                        "A numbered receipt is issued and the income is recorded in your ledger (Business account).",
                        style = MaterialTheme.typography.bodySmall)
                    listOf("PayNow", "Bank transfer", "Cash", "Card", "Other").chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { option ->
                                FilterChip(selected = method == option, onClick = { method = option }, label = { Text(option, maxLines = 1, softWrap = false) })
                            }
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { onIssueReceipt(doc, method); receiptFor = null }) { Text("Issue receipt") } },
            dismissButton = { TextButton(onClick = { receiptFor = null }) { Text("Cancel") } })
    }
    signFor?.let { contract ->
        var signer by remember(contract.id) { mutableStateOf(contract.clientName) }
        AlertDialog(onDismissRequest = { signFor = null }, title = { Text("Record signature") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Typed-name acceptance, recorded with today's date on the contract PDF. For high-value work, also get a signed copy back.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = signer, onValueChange = { signer = it }, label = { Text("Signed by (full name)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveContract(contract.copy(status = ContractStatus.SIGNED, signedBy = signer.trim(), signedDate = LocalDate.now()))
                    signFor = null
                }, enabled = signer.isNotBlank()) { Text("Mark signed") }
            },
            dismissButton = { TextButton(onClick = { signFor = null }) { Text("Cancel") } })
    }
    deleteDoc?.let { doc ->
        ConfirmDelete("${doc.number} will be permanently deleted.", { deleteDoc = null }) { onDeleteDoc(doc.id); deleteDoc = null }
    }
    deleteContract?.let { contract ->
        ConfirmDelete("Contract \"${contract.title}\" will be permanently deleted.", { deleteContract = null }) {
            onDeleteContract(contract.id); deleteContract = null
        }
    }
    deleteClient?.let { client ->
        ConfirmDelete("Client \"${client.name}\" will be deleted. Existing documents keep their details.", { deleteClient = null }) {
            onDeleteClient(client.id); deleteClient = null
        }
    }
}

@Composable
private fun ConfirmDelete(text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Delete?") }, text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

private fun moneyText(minor: Long): String = "%.2f".format(java.util.Locale.US, minor / 100.0)
private fun rateText(bps: Int): String = "%.2f".format(java.util.Locale.US, bps / 100.0).trimEnd('0').trimEnd('.')
private fun parseRateBps(text: String): Int? =
    text.trim().toDoubleOrNull()?.takeIf { it in 0.0..100.0 }?.let { kotlin.math.round(it * 100).toInt() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileDialog(initial: BusinessProfile, onDismiss: () -> Unit, onSave: (BusinessProfile) -> Unit) {
    var name by remember { mutableStateOf(initial.businessName) }
    var email by remember { mutableStateOf(initial.email) }
    var phone by remember { mutableStateOf(initial.phone) }
    var address by remember { mutableStateOf(initial.address) }
    var taxId by remember { mutableStateOf(initial.taxId) }
    var taxLabel by remember { mutableStateOf(initial.taxLabel) }
    var taxRate by remember { mutableStateOf(rateText(initial.taxRateBps)) }
    var payment by remember { mutableStateOf(initial.paymentInstructions) }
    var terms by remember { mutableStateOf(initial.defaultTerms) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Business profile", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 580.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Business name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(address, { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(taxId, { taxId = it }, label = { Text("Tax ID / UEN / GST registration no.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(taxLabel, { taxLabel = it }, label = { Text("Tax label") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(taxRate, { taxRate = it; error = null }, label = { Text("Tax rate %") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Text("Singapore GST is 9%. Set 0 if you are not tax-registered — documents then print as plain invoices.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(payment, { payment = it }, label = { Text("Payment instructions (PayNow/bank)") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(terms, { terms = it }, label = { Text("Default invoice terms") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val bps = parseRateBps(taxRate)
                if (name.isBlank()) error = "Enter your business name."
                else if (bps == null) error = "Enter a tax rate between 0 and 100%."
                else onSave(BusinessProfile(name.trim(), email.trim(), phone.trim(), address.trim(), taxId.trim(),
                    taxLabel.trim().ifBlank { "GST" }, bps, payment.trim(), terms.trim()))
            }) { Text("Save profile") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClientDialog(initial: Client?, onDismiss: () -> Unit, onSave: (Client) -> Unit) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var email by remember(initial?.id) { mutableStateOf(initial?.email ?: "") }
    var phone by remember(initial?.id) { mutableStateOf(initial?.phone ?: "") }
    var address by remember(initial?.id) { mutableStateOf(initial?.address ?: "") }
    var taxId by remember(initial?.id) { mutableStateOf(initial?.taxId ?: "") }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (initial == null) "Add client" else "Edit client", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Client / company name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(address, { address = it }, label = { Text("Billing address") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(taxId, { taxId = it }, label = { Text("Client tax ID (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) error = "Enter the client name."
                else onSave(Client(initial?.id ?: 0, name.trim(), email.trim(), phone.trim(), address.trim(), taxId.trim(), notes.trim()))
            }) { Text("Save client") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

private data class ItemDraft(var description: String, var quantity: String, var price: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentDialog(
    initial: BusinessDocument?, clients: List<Client>, profile: BusinessProfile, currency: String,
    onDismiss: () -> Unit, onSave: (BusinessDocument) -> Unit
) {
    var kind by remember(initial?.id, initial?.kind) { mutableStateOf(initial?.kind ?: DocKind.INVOICE) }
    var clientName by remember(initial?.id) { mutableStateOf(initial?.clientName ?: "") }
    var clientEmail by remember(initial?.id) { mutableStateOf(initial?.clientEmail ?: "") }
    var clientAddress by remember(initial?.id) { mutableStateOf(initial?.clientAddress ?: "") }
    var clientTaxId by remember(initial?.id) { mutableStateOf(initial?.clientTaxId ?: "") }
    var issueDate by remember(initial?.id) { mutableStateOf((initial?.issueDate ?: LocalDate.now()).toString()) }
    var dueDate by remember(initial?.id) { mutableStateOf((initial?.dueDate ?: LocalDate.now().plusDays(14)).toString()) }
    var status by remember(initial?.id) { mutableStateOf(initial?.status ?: DocStatus.DRAFT) }
    var discount by remember(initial?.id) { mutableStateOf(initial?.discountMinor?.takeIf { it > 0 }?.let { moneyText(it) } ?: "") }
    var taxLabel by remember(initial?.id) { mutableStateOf(initial?.taxLabel ?: profile.taxLabel) }
    var taxRate by remember(initial?.id) { mutableStateOf(rateText(initial?.taxRateBps ?: profile.taxRateBps)) }
    var taxInclusive by remember(initial?.id) { mutableStateOf(initial?.taxInclusive ?: false) }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes ?: "") }
    var terms by remember(initial?.id) { mutableStateOf(initial?.terms ?: profile.defaultTerms) }
    var clientExpanded by remember { mutableStateOf(false) }
    var statusExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val items = remember(initial?.id, initial?.kind) {
        mutableStateListOf<ItemDraft>().apply {
            val existing = initial?.items?.takeIf { it.isNotEmpty() }
            if (existing != null) addAll(existing.map { ItemDraft(it.description, it.quantity.toString().removeSuffix(".0"), moneyText(it.unitPriceMinor)) })
            else add(ItemDraft("", "1", ""))
        }
    }

    fun parsedItems(): List<DocItem> = items.mapNotNull { draft ->
        val price = Money.parseMinor(draft.price)
        val qty = draft.quantity.toDoubleOrNull()
        if (draft.description.isBlank() || price == null || qty == null || qty <= 0) null
        else DocItem(draft.description.trim(), qty, price)
    }
    val totals = BusinessCalc.totals(
        parsedItems(), discount.takeIf { it.isNotBlank() }?.let { Money.parseMinor(it) } ?: 0,
        parseRateBps(taxRate) ?: 0, taxInclusive
    )

    AlertDialog(onDismissRequest = onDismiss,
        title = { Text((if (initial == null || initial.id == 0L) "New " else "Edit ") +
            kind.name.lowercase().replaceFirstChar(Char::uppercase) +
            (initial?.number?.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DocKind.entries.forEach { option ->
                        FilterChip(selected = kind == option, onClick = { kind = option },
                            label = { Text(option.name.lowercase().replaceFirstChar(Char::uppercase)) }, modifier = Modifier.weight(1f))
                    }
                }
                if (clients.isNotEmpty()) {
                    Box {
                        OutlinedButton(onClick = { clientExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Pick saved client"); Spacer(Modifier.weight(1f)); Text("⌄")
                        }
                        DropdownMenu(expanded = clientExpanded, onDismissRequest = { clientExpanded = false }) {
                            clients.forEach { client ->
                                DropdownMenuItem(text = { Text(client.name) }, onClick = {
                                    clientName = client.name; clientEmail = client.email
                                    clientAddress = client.address; clientTaxId = client.taxId
                                    clientExpanded = false
                                })
                            }
                        }
                    }
                }
                OutlinedTextField(clientName, { clientName = it }, label = { Text("Client name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(clientEmail, { clientEmail = it }, label = { Text("Client email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(clientAddress, { clientAddress = it }, label = { Text("Client address") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(clientTaxId, { clientTaxId = it }, label = { Text("Client tax ID (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(issueDate, { issueDate = it }, label = { Text("Issue date") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(dueDate, { dueDate = it }, label = { Text("Due date") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Dates as YYYY-MM-DD", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box {
                    OutlinedButton(onClick = { statusExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Status: ${status.name.lowercase().replaceFirstChar(Char::uppercase)}"); Spacer(Modifier.weight(1f)); Text("⌄")
                    }
                    DropdownMenu(expanded = statusExpanded, onDismissRequest = { statusExpanded = false }) {
                        DocStatus.entries.forEach { option ->
                            DropdownMenuItem(text = { Text(option.name.lowercase().replaceFirstChar(Char::uppercase)) },
                                onClick = { status = option; statusExpanded = false })
                        }
                    }
                }
                Text("Line items", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                items.forEachIndexed { index, draft ->
                    Column(Modifier.background(Color(0xFFF4F7F5), RoundedCornerShape(12.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(draft.description, { items[index] = draft.copy(description = it) },
                            label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(draft.quantity, { items[index] = draft.copy(quantity = it) }, label = { Text("Qty") },
                                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            OutlinedTextField(draft.price, { items[index] = draft.copy(price = it) }, label = { Text("Unit price") },
                                prefix = { Text(Money.symbol(currency)) }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(2f))
                            if (items.size > 1) IconButton(onClick = { items.removeAt(index) }) {
                                Icon(Icons.Default.Delete, "Remove item", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                OutlinedButton(onClick = { items.add(ItemDraft("", "1", "")) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Add line item")
                }
                OutlinedTextField(discount, { discount = it }, label = { Text("Discount (optional)") },
                    prefix = { Text(Money.symbol(currency)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(taxLabel, { taxLabel = it }, label = { Text("Tax label") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(taxRate, { taxRate = it }, label = { Text("Tax rate %") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Prices include tax", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
                }
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE4F3EB)), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Subtotal: ${Money.format(totals.subtotalMinor, currency)}", style = MaterialTheme.typography.bodyMedium)
                        if (totals.discountMinor > 0) Text("Discount: -${Money.format(totals.discountMinor, currency)}", style = MaterialTheme.typography.bodyMedium)
                        if ((parseRateBps(taxRate) ?: 0) > 0) Text("${taxLabel.ifBlank { "Tax" }}: ${Money.format(totals.taxMinor, currency)}", style = MaterialTheme.typography.bodyMedium)
                        Text("Total: ${Money.format(totals.totalMinor, currency)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                }
                OutlinedTextField(terms, { terms = it }, label = { Text("Terms") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = parsedItems()
                val issue = runCatching { LocalDate.parse(issueDate.trim()) }.getOrNull()
                val due = runCatching { LocalDate.parse(dueDate.trim()) }.getOrNull()
                val bps = parseRateBps(taxRate)
                when {
                    clientName.isBlank() -> error = "Enter the client name."
                    parsed.isEmpty() -> error = "Add at least one line item with description, quantity and price."
                    issue == null || due == null -> error = "Enter valid dates as YYYY-MM-DD."
                    bps == null -> error = "Enter a tax rate between 0 and 100%."
                    discount.isNotBlank() && Money.parseMinor(discount) == null -> error = "Enter a valid discount amount."
                    else -> onSave(BusinessDocument(
                        id = initial?.id ?: 0, kind = kind,
                        number = if (initial?.kind == kind) initial.number else "",
                        clientName = clientName.trim(), clientEmail = clientEmail.trim(),
                        clientAddress = clientAddress.trim(), clientTaxId = clientTaxId.trim(),
                        issueDate = issue, dueDate = due, status = status, items = parsed,
                        discountMinor = discount.takeIf { it.isNotBlank() }?.let { Money.parseMinor(it) } ?: 0,
                        taxLabel = taxLabel.trim().ifBlank { "GST" }, taxRateBps = bps, taxInclusive = taxInclusive,
                        amountPaidMinor = initial?.amountPaidMinor ?: 0,
                        paymentMethod = initial?.paymentMethod ?: "", paidDate = initial?.paidDate,
                        notes = notes.trim(), terms = terms.trim()
                    ))
                }
            }) { Text("Save ${kind.name.lowercase()}") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContractDialog(
    initial: Contract?, clients: List<Client>, currency: String,
    onDismiss: () -> Unit, onSave: (Contract) -> Unit
) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title ?: "") }
    var clientName by remember(initial?.id) { mutableStateOf(initial?.clientName ?: "") }
    var clientEmail by remember(initial?.id) { mutableStateOf(initial?.clientEmail ?: "") }
    var startDate by remember(initial?.id) { mutableStateOf((initial?.startDate ?: LocalDate.now()).toString()) }
    var endDate by remember(initial?.id) { mutableStateOf(initial?.endDate?.toString() ?: "") }
    var value by remember(initial?.id) { mutableStateOf(initial?.valueMinor?.takeIf { it > 0 }?.let { moneyText(it) } ?: "") }
    var status by remember(initial?.id) { mutableStateOf(initial?.status ?: ContractStatus.DRAFT) }
    var scope by remember(initial?.id) { mutableStateOf(initial?.scope ?: "") }
    var paymentTerms by remember(initial?.id) {
        mutableStateOf(initial?.paymentTerms ?: "50% deposit to begin, balance on delivery. Invoices payable within 14 days.")
    }
    var governingLaw by remember(initial?.id) { mutableStateOf(initial?.governingLaw ?: "Singapore") }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes ?: "") }
    var clientExpanded by remember { mutableStateOf(false) }
    var statusExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (initial == null) "New contract" else "Edit contract", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Generates a service agreement PDF: scope, term, fees, IP, confidentiality, termination, liability, governing law, signature blocks. Template only — not legal advice.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(title, { title = it }, label = { Text("Contract title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (clients.isNotEmpty()) {
                    Box {
                        OutlinedButton(onClick = { clientExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Pick saved client"); Spacer(Modifier.weight(1f)); Text("⌄")
                        }
                        DropdownMenu(expanded = clientExpanded, onDismissRequest = { clientExpanded = false }) {
                            clients.forEach { client ->
                                DropdownMenuItem(text = { Text(client.name) }, onClick = {
                                    clientName = client.name; clientEmail = client.email; clientExpanded = false
                                })
                            }
                        }
                    }
                }
                OutlinedTextField(clientName, { clientName = it }, label = { Text("Client name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(clientEmail, { clientEmail = it }, label = { Text("Client email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(startDate, { startDate = it }, label = { Text("Start date") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(endDate, { endDate = it }, label = { Text("End date (optional)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value, { value = it }, label = { Text("Contract value (optional)") },
                    prefix = { Text(Money.symbol(currency)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { statusExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Status: ${status.name.lowercase().replaceFirstChar(Char::uppercase)}"); Spacer(Modifier.weight(1f)); Text("⌄")
                    }
                    DropdownMenu(expanded = statusExpanded, onDismissRequest = { statusExpanded = false }) {
                        ContractStatus.entries.forEach { option ->
                            DropdownMenuItem(text = { Text(option.name.lowercase().replaceFirstChar(Char::uppercase)) },
                                onClick = { status = option; statusExpanded = false })
                        }
                    }
                }
                OutlinedTextField(scope, { scope = it }, label = { Text("Scope of work / deliverables") },
                    modifier = Modifier.fillMaxWidth(), minLines = 4)
                OutlinedTextField(paymentTerms, { paymentTerms = it }, label = { Text("Payment terms") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(governingLaw, { governingLaw = it }, label = { Text("Governing law") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(notes, { notes = it }, label = { Text("Additional terms (optional)") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val start = runCatching { LocalDate.parse(startDate.trim()) }.getOrNull()
                val end = if (endDate.isBlank()) null else runCatching { LocalDate.parse(endDate.trim()) }.getOrNull()
                when {
                    title.isBlank() -> error = "Enter a contract title."
                    clientName.isBlank() -> error = "Enter the client name."
                    start == null -> error = "Enter a valid start date as YYYY-MM-DD."
                    endDate.isNotBlank() && end == null -> error = "Enter a valid end date or leave it blank."
                    value.isNotBlank() && Money.parseMinor(value) == null -> error = "Enter a valid contract value."
                    else -> onSave(Contract(
                        id = initial?.id ?: 0, title = title.trim(), clientName = clientName.trim(),
                        clientEmail = clientEmail.trim(), startDate = start, endDate = end,
                        valueMinor = value.takeIf { it.isNotBlank() }?.let { Money.parseMinor(it) } ?: 0,
                        status = status, scope = scope.trim(), paymentTerms = paymentTerms.trim(),
                        governingLaw = governingLaw.trim().ifBlank { "Singapore" },
                        signedBy = initial?.signedBy ?: "", signedDate = initial?.signedDate, notes = notes.trim()
                    ))
                }
            }) { Text("Save contract") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
