package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.domain.DocumentExportEngine
import com.example.domain.InstituteAnalytics
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.InstituteUiState
import com.example.viewmodel.InstituteViewModel

@Composable
fun AnnouncementsScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    val context = LocalContext.current
    var categoryFilter by remember { mutableStateOf("All") }
    var showCreate by remember { mutableStateOf(false) }

    val filtered = remember(state.announcements, categoryFilter) {
        state.announcements.filter { categoryFilter == "All" || it.category == categoryFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("announcements_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Announcements & Notices",
                subtitle = "Publish institute notices & share WhatsApp-ready messages for parents",
                actionLabel = "New Notice",
                actionIcon = Icons.Outlined.Campaign,
                onAction = { showCreate = true }
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All") + AnnouncementRecord.CATEGORIES) { cat ->
                    FilterChip(selected = categoryFilter == cat, onClick = { categoryFilter = cat }, label = { Text(cat) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Campaign,
                    title = "No Announcements Yet",
                    description = "Create exam updates, holiday notices, fee reminders, and class circulars with ready-to-send WhatsApp formatting.",
                    actionLabel = "Post First Notice",
                    onAction = { showCreate = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { ann ->
                val waText = ann.whatsappReadyText.ifBlank {
                    InstituteAnalytics.buildWhatsAppAnnouncement(state.settings.instituteName, ann.title, ann.category, ann.targetClass, ann.message)
                }
                SaasCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(ann.title, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                if (ann.demoData) DemoBadge()
                            }
                            Text("${ann.targetClass} • Published ${ann.publishedDate}", style = MaterialTheme.typography.bodySmall, color = IceBluePrimary)
                        }
                        StatusPill(ann.category)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(ann.message, style = MaterialTheme.typography.bodyMedium, color = CharcoalInk)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            DocumentExportEngine.copyToClipboard(context, "WhatsApp Notice", waText)
                            viewModel.emitMessage("Copied WhatsApp-ready message")
                        }, shape = RoundedCornerShape(8.dp)) {
                            Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy WhatsApp")
                        }
                        OutlinedButton(onClick = {
                            DocumentExportEngine.sharePlainText(context, ann.title, waText)
                        }, shape = RoundedCornerShape(8.dp)) {
                            Icon(Icons.Outlined.Share, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                        TextButton(onClick = { viewModel.deleteAnnouncement(ann.id) }) { Text("Delete", color = RoseText) }
                    }
                }
            }
        }
    }

    if (showCreate) {
        AnnouncementDialog(
            instituteName = state.settings.instituteName,
            onDismiss = { showCreate = false },
            onSave = { viewModel.saveAnnouncement(it); showCreate = false }
        )
    }
}

@Composable
fun ExpensesAccountsScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    val context = LocalContext.current
    val sym = state.settings.currencySymbol
    var categoryFilter by remember { mutableStateOf("All") }
    var showAddExpense by remember { mutableStateOf(false) }
    var showSalaryPayout by remember { mutableStateOf(false) }

    val filtered = remember(state.expenses, categoryFilter) {
        state.expenses.filter { categoryFilter == "All" || it.category == categoryFilter }
    }
    val totalIncomeAll = state.feePayments.sumOf { it.amount }
    val totalExpenseAll = state.expenses.sumOf { it.amount }
    val netProfit = totalIncomeAll - totalExpenseAll

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("expenses_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Expenses & Accounts",
                subtitle = "Daily expenses, staff salary payouts, profit/loss & cash flow",
                actionLabel = "Add Expense",
                onAction = { showAddExpense = true }
            )
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiMetricCard("Total Income", InstituteAnalytics.formatInr(totalIncomeAll, sym), "Fee collections", Icons.Outlined.ArrowDownward, Modifier.weight(1f), EmeraldText, EmeraldBg)
                KpiMetricCard("Total Expenses", InstituteAnalytics.formatInr(totalExpenseAll, sym), "All recorded payouts", Icons.Outlined.ArrowUpward, Modifier.weight(1f), RoseText, RoseBg)
                KpiMetricCard("Net Profit/Loss", InstituteAnalytics.formatInr(netProfit, sym), if (netProfit >= 0L) "Net surplus" else "Net deficit", Icons.Outlined.AccountBalance, Modifier.weight(1f), if (netProfit >= 0L) IceBluePrimary else RoseText, if (netProfit >= 0L) IceBlueContainer else RoseBg)
            }
        }

        item {
            SaasCard(contentPadding = PaddingValues(12.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("All") + ExpenseRecord.CATEGORIES) { cat ->
                        FilterChip(selected = categoryFilter == cat, onClick = { categoryFilter = cat }, label = { Text(cat) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showSalaryPayout = true }, shape = RoundedCornerShape(8.dp)) {
                        Icon(Icons.Outlined.Badge, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pay Staff Salary")
                    }
                    OutlinedButton(
                        onClick = {
                            val headers = listOf("Date", "Title", "Category", "Paid To", "Method", "Amount")
                            val rows = filtered.map { listOf(it.expenseDate, it.title, it.category, it.paidTo, it.paymentMethod, it.amount.toString()) }
                            val file = DocumentExportEngine.writeCsvFile(context, "OKVision_Expenses.csv", headers, rows)
                            DocumentExportEngine.shareFile(context, file, "text/csv", "Export Expenses CSV")
                        },
                        enabled = filtered.isNotEmpty(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export CSV")
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "No Expenses Recorded",
                    description = "Log rent, electricity, staff salaries, stationery, and maintenance to track monthly cash flow and profit/loss.",
                    actionLabel = "Record Expense",
                    onAction = { showAddExpense = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { exp ->
                SaasCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(exp.title, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                if (exp.demoData) DemoBadge()
                            }
                            Text("${exp.category} • ${exp.paymentMethod} • ${exp.expenseDate}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                            if (exp.paidTo.isNotBlank()) {
                                Text("Paid To: ${exp.paidTo}${if (exp.referenceNo.isNotBlank()) " • Ref: ${exp.referenceNo}" else ""}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                InstituteAnalytics.formatInr(exp.amount, sym),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                color = RoseText
                            )
                            IconButton(onClick = { viewModel.deleteExpense(exp.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete expense", tint = RoseText, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddExpense) {
        ExpenseDialog(
            onDismiss = { showAddExpense = false },
            onSave = { viewModel.saveExpense(it); showAddExpense = false }
        )
    }

    if (showSalaryPayout) {
        SalaryPayoutDialog(
            teachers = state.teachers,
            onDismiss = { showSalaryPayout = false },
            onPay = { exp -> viewModel.saveExpense(exp); showSalaryPayout = false }
        )
    }
}

@Composable
fun InventoryScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    val sym = state.settings.currencySymbol
    var categoryFilter by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<InventoryItemRecord?>(null) }
    var maintenanceItem by remember { mutableStateOf<InventoryItemRecord?>(null) }

    val filtered = remember(state.inventory, categoryFilter) {
        state.inventory.filter { categoryFilter == "All" || it.category == categoryFilter }
    }
    val totalValue = state.inventory.sumOf { it.quantity * it.unitCost }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("inventory_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Inventory & Assets",
                subtitle = "${state.inventory.sumOf { it.quantity }} units • Asset Value: ${InstituteAnalytics.formatInr(totalValue, sym)}",
                actionLabel = "Add Asset",
                onAction = { editingItem = null; showAddDialog = true }
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All") + InventoryItemRecord.CATEGORIES) { cat ->
                    FilterChip(selected = categoryFilter == cat, onClick = { categoryFilter = cat }, label = { Text(cat) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Inventory2,
                    title = "No Inventory Assets Logged",
                    description = "Track classroom desks, computers, furniture, stationery, books, and maintenance history.",
                    actionLabel = "Add First Asset",
                    onAction = { editingItem = null; showAddDialog = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val (bg, fg) = statusColorsFor(item.condition)
                SaasCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                if (item.demoData) DemoBadge()
                            }
                            Text("${item.category} • Qty: ${item.quantity} • Unit: ${InstituteAnalytics.formatInr(item.unitCost, sym)}", style = MaterialTheme.typography.bodySmall, color = IceBluePrimary)
                            Text("Location: ${item.location.ifBlank { "-" }} • Vendor: ${item.vendor.ifBlank { "-" }} • Purchased: ${item.purchaseDate.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                            if (item.maintenanceHistory.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Latest Maintenance: ${item.maintenanceHistory.last()}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                        }
                        StatusPill(item.condition, containerColor = bg, contentColor = fg)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { maintenanceItem = item }, shape = RoundedCornerShape(8.dp)) {
                            Icon(Icons.Outlined.Build, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Log Maintenance")
                        }
                        TextButton(onClick = { editingItem = item; showAddDialog = true }) { Text("Edit") }
                        TextButton(onClick = { viewModel.deleteInventoryItem(item.id) }) { Text("Delete", color = RoseText) }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        InventoryDialog(
            initial = editingItem,
            onDismiss = { showAddDialog = false },
            onSave = { viewModel.saveInventoryItem(it); showAddDialog = false }
        )
    }

    maintenanceItem?.let { asset ->
        var logNote by remember { mutableStateOf("") }
        var newCond by remember { mutableStateOf(asset.condition) }
        AlertDialog(
            onDismissRequest = { maintenanceItem = null },
            containerColor = PureWhite,
            title = { Text("Log Maintenance — ${asset.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DropdownField("Updated Condition", newCond, InventoryItemRecord.CONDITIONS, { newCond = it })
                    FormInputField("Maintenance Note *", logNote, { logNote = it }, placeholder = "Repaired hinges / Serviced AC", singleLine = false, minLines = 2)
                }
            },
            confirmButton = {
                Button(enabled = logNote.isNotBlank(), onClick = {
                    val entry = "${InstituteAnalytics.todayIso()}: ${logNote.trim()}"
                    viewModel.saveInventoryItem(asset.copy(condition = newCond, maintenanceHistory = (asset.maintenanceHistory + entry).takeLast(50)))
                    maintenanceItem = null
                }) { Text("Save Log") }
            },
            dismissButton = { TextButton(onClick = { maintenanceItem = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AnnouncementDialog(
    instituteName: String,
    onDismiss: () -> Unit,
    onSave: (AnnouncementRecord) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("General") }
    var targetClass by remember { mutableStateOf("All Classes") }
    var message by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Publish Announcement") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormInputField("Notice Title *", title, { title = it })
                DropdownField("Category", category, AnnouncementRecord.CATEGORIES, { category = it })
                DropdownField("Target Audience", targetClass, listOf("All Classes") + STANDARD_CLASSES, { targetClass = it })
                FormInputField("Message *", message, { message = it }, singleLine = false, minLines = 4)
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && message.isNotBlank(),
                onClick = {
                    val wa = InstituteAnalytics.buildWhatsAppAnnouncement(instituteName, title, category, targetClass, message)
                    onSave(
                        AnnouncementRecord(
                            title = title.trim(),
                            category = category,
                            targetClass = targetClass,
                            message = message.trim(),
                            publishedDate = InstituteAnalytics.todayIso(),
                            whatsappReadyText = wa
                        )
                    )
                }
            ) { Text("Publish") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ExpenseDialog(onDismiss: () -> Unit, onSave: (ExpenseRecord) -> Unit) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Electricity") }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(InstituteAnalytics.todayIso()) }
    var method by remember { mutableStateOf("UPI") }
    var paidTo by remember { mutableStateOf("") }
    var refNo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Record Expense") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormInputField("Expense Title *", title, { title = it }, placeholder = "Monthly Electricity Bill")
                DropdownField("Category", category, ExpenseRecord.CATEGORIES, { category = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Amount (₹) *", amount, { amount = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                    FormInputField("Date", date, { date = it }, modifier = Modifier.weight(1f))
                }
                DropdownField("Payment Method", method, FeePaymentRecord.PAYMENT_METHODS, { method = it })
                FormInputField("Paid To", paidTo, { paidTo = it })
                FormInputField("Reference No.", refNo, { refNo = it })
                FormInputField("Notes", notes, { notes = it })
            }
        },
        confirmButton = {
            val amt = amount.toLongOrNull() ?: 0L
            Button(
                enabled = title.isNotBlank() && amt > 0L,
                onClick = {
                    onSave(
                        ExpenseRecord(
                            title = title.trim(),
                            category = category,
                            amount = amt,
                            expenseDate = date.trim(),
                            paymentMethod = method,
                            paidTo = paidTo.trim(),
                            referenceNo = refNo.trim(),
                            notes = notes.trim()
                        )
                    )
                }
            ) { Text("Record Expense") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SalaryPayoutDialog(
    teachers: List<TeacherRecord>,
    onDismiss: () -> Unit,
    onPay: (ExpenseRecord) -> Unit
) {
    var selected by remember { mutableStateOf(teachers.firstOrNull()) }
    var amount by remember(selected) { mutableStateOf((selected?.monthlySalary ?: 0L).toString()) }
    var method by remember { mutableStateOf("Bank Transfer") }
    var refNo by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Record Staff Salary Payout") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (teachers.isEmpty()) {
                    Text("No teachers registered yet.", color = RoseText)
                } else {
                    DropdownField(
                        label = "Select Staff Member",
                        selected = selected?.fullName ?: "",
                        options = teachers.map { it.fullName },
                        onSelect = { name -> selected = teachers.firstOrNull { it.fullName == name } }
                    )
                    FormInputField("Salary Amount (₹)", amount, { amount = it }, keyboardType = KeyboardType.Number)
                    DropdownField("Payment Method", method, FeePaymentRecord.PAYMENT_METHODS, { method = it })
                    FormInputField("Bank / UPI Reference", refNo, { refNo = it })
                }
            }
        },
        confirmButton = {
            val amt = amount.toLongOrNull() ?: 0L
            Button(
                enabled = selected != null && amt > 0L,
                onClick = {
                    val t = selected ?: return@Button
                    onPay(
                        ExpenseRecord(
                            title = "Salary — ${t.fullName} (${InstituteAnalytics.currentYearMonth()})",
                            category = "Salary",
                            amount = amt,
                            expenseDate = InstituteAnalytics.todayIso(),
                            paymentMethod = method,
                            paidTo = t.fullName,
                            referenceNo = refNo.trim(),
                            notes = "Employee ${t.employeeCode}"
                        )
                    )
                }
            ) { Text("Record Salary") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun InventoryDialog(
    initial: InventoryItemRecord?,
    onDismiss: () -> Unit,
    onSave: (InventoryItemRecord) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Furniture") }
    var quantity by remember { mutableStateOf((initial?.quantity ?: 1L).toString()) }
    var unitCost by remember { mutableStateOf((initial?.unitCost ?: 0L).toString()) }
    var purchaseDate by remember { mutableStateOf(initial?.purchaseDate ?: InstituteAnalytics.todayIso()) }
    var vendor by remember { mutableStateOf(initial?.vendor ?: "") }
    var condition by remember { mutableStateOf(initial?.condition ?: "Good") }
    var location by remember { mutableStateOf(initial?.location ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(if (initial == null) "Add Inventory Asset" else "Edit Asset") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormInputField("Item Name *", name, { name = it })
                DropdownField("Category", category, InventoryItemRecord.CATEGORIES, { category = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Quantity", quantity, { quantity = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                    FormInputField("Unit Cost (₹)", unitCost, { unitCost = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                }
                DropdownField("Condition", condition, InventoryItemRecord.CONDITIONS, { condition = it })
                FormInputField("Purchase Date", purchaseDate, { purchaseDate = it })
                FormInputField("Vendor / Supplier", vendor, { vendor = it })
                FormInputField("Classroom / Location", location, { location = it })
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        (initial ?: InventoryItemRecord()).copy(
                            name = name.trim(),
                            category = category,
                            quantity = (quantity.toLongOrNull() ?: 1L).coerceAtLeast(0L),
                            unitCost = (unitCost.toLongOrNull() ?: 0L).coerceAtLeast(0L),
                            purchaseDate = purchaseDate.trim(),
                            vendor = vendor.trim(),
                            condition = condition,
                            location = location.trim()
                        )
                    )
                }
            ) { Text("Save Asset") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
