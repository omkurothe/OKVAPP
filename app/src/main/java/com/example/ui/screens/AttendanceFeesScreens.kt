package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
fun AttendanceScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    val context = LocalContext.current
    var targetType by remember { mutableStateOf("Student") }
    var date by remember { mutableStateOf(InstituteAnalytics.todayIso()) }
    var selectedClass by remember { mutableStateOf("All") }
    var selectedBatch by remember { mutableStateOf("All") }
    var viewTab by remember { mutableIntStateOf(0) } // 0 = Mark Daily, 1 = Monthly Summary

    val classOptions = remember(state.classes, state.students) {
        listOf("All") + (state.classes.map { it.name } + state.students.map { it.className }).filter { it.isNotBlank() }.distinct()
    }
    val batchOptions = remember(state.classes, state.students) {
        listOf("All") + (state.classes.flatMap { it.batches } + state.students.map { it.batch }).filter { it.isNotBlank() }.distinct()
    }

    val activePeople: List<Triple<String, String, Pair<String, String>>> = remember(targetType, state.students, state.teachers, selectedClass, selectedBatch) {
        if (targetType == "Student") {
            state.students.filter {
                it.status == "Active" &&
                    (selectedClass == "All" || it.className == selectedClass) &&
                    (selectedBatch == "All" || it.batch == selectedBatch)
            }.map { Triple(it.id, it.fullName, it.className to it.batch) }
        } else {
            state.teachers.filter { it.status != "Inactive" }
                .map { Triple(it.id, it.fullName, "Staff" to it.roleName) }
        }
    }

    // Map personId -> existing AttendanceRecord on selected date
    val existingForDate = remember(state.attendance, targetType, date) {
        state.attendance
            .filter { it.targetType == targetType && it.date == date }
            .associateBy { it.personId }
    }

    // Local draft status map for minimal-click marking
    val draftStatuses = remember(targetType, date, selectedClass, selectedBatch, existingForDate, activePeople) {
        mutableStateMapOf<String, String>().apply {
            activePeople.forEach { (id, _, _) ->
                put(id, existingForDate[id]?.status ?: "Present")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("attendance_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Attendance Management",
                subtitle = "Fast daily marking with edit history & monthly attendance tracking",
                actionLabel = "Save Attendance",
                actionIcon = Icons.Outlined.CheckCircle,
                actionTag = "save_attendance_button",
                onAction = {
                    val nowStamp = InstituteAnalytics.todayIso()
                    val payload = activePeople.map { (pid, pname, meta) ->
                        val prev = existingForDate[pid]
                        val newStatus = draftStatuses[pid] ?: "Present"
                        val history = if (prev != null && prev.status != newStatus) {
                            (prev.editHistory + "$nowStamp: ${prev.status} -> $newStatus").takeLast(30)
                        } else {
                            prev?.editHistory ?: emptyList()
                        }
                        prev?.id to AttendanceRecord(
                            targetType = targetType,
                            date = date.trim().ifBlank { InstituteAnalytics.todayIso() },
                            className = meta.first,
                            batch = meta.second,
                            personId = pid,
                            personName = pname,
                            status = newStatus,
                            editHistory = history
                        )
                    }
                    if (payload.isEmpty()) {
                        viewModel.emitMessage("No active ${targetType.lowercase()}s to mark for the chosen filter")
                    } else {
                        viewModel.saveAttendanceBatch(payload)
                    }
                }
            )
        }

        item {
            SaasCard(contentPadding = PaddingValues(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = viewTab == 0, onClick = { viewTab = 0 }, label = { Text("Mark Daily") })
                    FilterChip(selected = viewTab == 1, onClick = { viewTab = 1 }, label = { Text("Monthly Report") })
                    Spacer(Modifier.weight(1f))
                    FilterChip(selected = targetType == "Student", onClick = { targetType = "Student" }, label = { Text("Students") })
                    FilterChip(selected = targetType == "Staff", onClick = { targetType = "Staff" }, label = { Text("Staff") })
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Date (YYYY-MM-DD)", date, { date = it }, modifier = Modifier.weight(1f))
                    if (targetType == "Student") {
                        DropdownField("Class", selectedClass, classOptions, { selectedClass = it }, modifier = Modifier.weight(1f))
                    }
                }
                if (targetType == "Student") {
                    Spacer(Modifier.height(8.dp))
                    DropdownField("Batch", selectedBatch, batchOptions, { selectedBatch = it })
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (viewTab == 0) {
                        OutlinedButton(
                            onClick = { activePeople.forEach { (id, _, _) -> draftStatuses[id] = "Present" } },
                            shape = RoundedCornerShape(8.dp)
                        ) { Text("All Present") }
                        OutlinedButton(
                            onClick = { activePeople.forEach { (id, _, _) -> draftStatuses[id] = "Absent" } },
                            shape = RoundedCornerShape(8.dp)
                        ) { Text("All Absent") }
                    }
                    OutlinedButton(
                        onClick = {
                            val ym = date.take(7)
                            val recs = state.attendance.filter { it.targetType == targetType && it.date.startsWith(ym) }
                            val headers = listOf("Date", "Name", "Class/Role", "Batch", "Status", "Edit History")
                            val rows = recs.map { listOf(it.date, it.personName, it.className, it.batch, it.status, it.editHistory.joinToString("; ")) }
                            val file = DocumentExportEngine.writeCsvFile(context, "Attendance_${targetType}_$ym.csv", headers, rows)
                            DocumentExportEngine.shareFile(context, file, "text/csv", "Export Attendance CSV")
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV")
                    }
                    OutlinedButton(
                        onClick = {
                            val ym = date.take(7)
                            val recs = state.attendance.filter { it.targetType == targetType && it.date.startsWith(ym) }
                            val headers = listOf("Date", "Name", "Class", "Status")
                            val rows = recs.map { listOf(it.date, it.personName, it.className, it.status) }
                            val pdf = DocumentExportEngine.generateTabularReportPdf(context, state.settings, "Attendance Report ($targetType - $ym)", headers, rows)
                            DocumentExportEngine.printPdfFile(context, pdf, "Attendance_$ym")
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF")
                    }
                }
            }
        }

        if (viewTab == 0) {
            if (activePeople.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.FactCheck,
                        title = "No Active ${targetType}s Found",
                        description = "Add students or staff first (or broaden the class/batch filter) to record daily attendance."
                    )
                }
            } else {
                items(activePeople, key = { it.first }) { (pid, pname, meta) ->
                    val currentStatus = draftStatuses[pid] ?: "Present"
                    val prevRec = existingForDate[pid]
                    SaasCard(contentPadding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(pname, style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                                Text("${meta.first} • ${meta.second}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                if (prevRec != null && prevRec.editHistory.isNotEmpty()) {
                                    Text("Edited: ${prevRec.editHistory.last()}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("Present" to "P", "Absent" to "A", "Leave" to "L").forEach { (full, short) ->
                                    val selected = currentStatus == full
                                    val (bg, fg) = statusColorsFor(full)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { draftStatuses[pid] = full },
                                        label = { Text(short, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = bg,
                                            selectedLabelColor = fg
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val ym = date.take(7)
            val monthRecords = state.attendance.filter { it.targetType == targetType && it.date.startsWith(ym) }
            val byPerson = monthRecords.groupBy { it.personId }
            if (byPerson.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.CalendarMonth,
                        title = "No Attendance Recorded for $ym",
                        description = "Switch to 'Mark Daily' to record attendance and build monthly percentages automatically."
                    )
                }
            } else {
                items(byPerson.entries.toList(), key = { it.key }) { (_, list) ->
                    val present = list.count { it.status == "Present" }
                    val absent = list.count { it.status == "Absent" }
                    val leave = list.count { it.status == "Leave" }
                    val pct = ((present * 100.0) / list.size).toInt()
                    val belowThreshold = pct < state.settings.attendanceThreshold
                    SaasCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(list.first().personName, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                Text("${list.first().className} • P: $present  A: $absent  L: $leave (Total ${list.size} days)", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                            }
                            StatusPill(
                                text = "$pct%",
                                containerColor = if (belowThreshold) RoseBg else EmeraldBg,
                                contentColor = if (belowThreshold) RoseText else EmeraldText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FeesPaymentsScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    val context = LocalContext.current
    val sym = state.settings.currencySymbol
    val today = remember { InstituteAnalytics.todayIso() }
    var tab by remember { mutableIntStateOf(0) } // 0 = Fee Plans & Dues, 1 = Payment Receipts, 2 = Class Structures
    var search by remember { mutableStateOf("") }
    var onlyOverdue by remember { mutableStateOf(false) }

    var showStructureDialog by remember { mutableStateOf(false) }
    var showPlanDialog by remember { mutableStateOf(false) }
    var collectingPlan by remember { mutableStateOf<StudentFeePlan?>(null) }

    val filteredPlans = remember(state.feePlans, search, onlyOverdue, today) {
        val q = search.trim().lowercase()
        state.feePlans.filter { p ->
            val matchQ = q.isBlank() || p.studentName.lowercase().contains(q) || p.className.lowercase().contains(q) || p.studentCode.lowercase().contains(q)
            val matchO = !onlyOverdue || InstituteAnalytics.isOverdue(p, today)
            matchQ && matchO
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("fees_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Fees & Payments",
                subtitle = "Manual verified fee collection, receipts, dues & class fee structures",
                actionLabel = when (tab) {
                    2 -> "Add Structure"
                    else -> "Assign Plan"
                },
                onAction = {
                    if (tab == 2) showStructureDialog = true else showPlanDialog = true
                }
            )
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiMetricCard(
                    title = "Monthly Collection",
                    value = InstituteAnalytics.formatInr(state.metrics.monthlyFeeCollection, sym),
                    subtitle = "${state.feePayments.size} total receipts",
                    icon = Icons.Outlined.Payments,
                    accentColor = EmeraldText,
                    accentContainer = EmeraldBg,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Pending Balance",
                    value = InstituteAnalytics.formatInr(state.metrics.pendingFeeAmount, sym),
                    subtitle = "${state.metrics.overduePlansCount} overdue plans",
                    icon = Icons.Outlined.WarningAmber,
                    accentColor = RoseText,
                    accentContainer = RoseBg,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Fee Plans (${state.feePlans.size})") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Receipts (${state.feePayments.size})") })
                FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Structures (${state.feeStructures.size})") })
            }
        }

        when (tab) {
            0 -> {
                item {
                    SaasCard(contentPadding = PaddingValues(12.dp)) {
                        SearchField(value = search, onValueChange = { search = it }, placeholder = "Search student name, ID, or class...")
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = onlyOverdue, onClick = { onlyOverdue = !onlyOverdue }, label = { Text("Overdue Only") })
                            OutlinedButton(
                                onClick = {
                                    val headers = listOf("Student", "ID", "Class", "Plan", "Payable", "Paid", "Pending", "Due Date")
                                    val rows = filteredPlans.map { listOf(it.studentName, it.studentCode, it.className, it.planTitle, it.totalPayable.toString(), it.paidAmount.toString(), it.pendingAmount.toString(), it.dueDate) }
                                    val file = DocumentExportEngine.writeCsvFile(context, "Outstanding_Fees.csv", headers, rows)
                                    DocumentExportEngine.shareFile(context, file, "text/csv", "Export Fees CSV")
                                },
                                enabled = filteredPlans.isNotEmpty(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export Dues")
                            }
                        }
                    }
                }
                if (filteredPlans.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.AccountBalanceWallet,
                            title = "No Student Fee Plans",
                            description = "Assign fee plans to students with optional scholarships or discounts. Fees are never marked paid automatically.",
                            actionLabel = "Assign Fee Plan",
                            onAction = { showPlanDialog = true }
                        )
                    }
                } else {
                    items(filteredPlans, key = { it.id }) { plan ->
                        val overdue = InstituteAnalytics.isOverdue(plan, today)
                        val statusLabel = when {
                            plan.pendingAmount == 0L -> "Paid"
                            overdue -> "Overdue"
                            plan.paidAmount > 0L -> "Partial"
                            else -> "Pending"
                        }
                        val (bg, fg) = statusColorsFor(statusLabel)
                        SaasCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                Column(Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(plan.studentName, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                        if (plan.demoData) DemoBadge()
                                    }
                                    Text("${plan.className} • ${plan.planTitle} (${plan.frequency})", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                    Text(
                                        "Payable: ${InstituteAnalytics.formatInr(plan.totalPayable, sym)} • Paid: ${InstituteAnalytics.formatInr(plan.paidAmount, sym)} • Pending: ${InstituteAnalytics.formatInr(plan.pendingAmount, sym)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = if (plan.pendingAmount > 0L) RoseText else EmeraldText
                                    )
                                    Text("Due Date: ${plan.dueDate}${if (plan.discountAmount > 0L) " • Concession: ${InstituteAnalytics.formatInr(plan.discountAmount, sym)}" else ""}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                }
                                StatusPill(statusLabel, containerColor = bg, contentColor = fg)
                            }
                            if (plan.pendingAmount > 0L) {
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { collectingPlan = plan },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Outlined.Payments, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Record Payment")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val reminder = InstituteAnalytics.buildWhatsAppFeeReminder(state.settings.instituteName, plan, sym)
                                            DocumentExportEngine.sharePlainText(context, "Fee Reminder - ${plan.studentName}", reminder)
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Outlined.Share, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reminder")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (state.feePayments.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Receipt,
                            title = "No Payment Receipts Yet",
                            description = "Record a payment from a student fee plan to generate numbered receipts."
                        )
                    }
                } else {
                    items(state.feePayments, key = { it.id }) { pay ->
                        SaasCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${pay.receiptNumber} • ${pay.studentName}", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                    Text("${pay.className} • ${pay.paymentMethod} • ${pay.paymentDate}${if (pay.referenceNo.isNotBlank()) " • Ref: ${pay.referenceNo}" else ""}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                }
                                Text(
                                    InstituteAnalytics.formatInr(pay.amount, sym),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = EmeraldText
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val plan = state.feePlans.firstOrNull { it.id == pay.feePlanId }
                                        val pdf = DocumentExportEngine.generateFeeReceiptPdf(context, state.settings, pay, plan)
                                        DocumentExportEngine.printPdfFile(context, pdf, "Receipt_${pay.receiptNumber}")
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Outlined.Print, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Print Receipt")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val plan = state.feePlans.firstOrNull { it.id == pay.feePlanId }
                                        val pdf = DocumentExportEngine.generateFeeReceiptPdf(context, state.settings, pay, plan)
                                        DocumentExportEngine.shareFile(context, pdf, "application/pdf", "Fee Receipt ${pay.receiptNumber}")
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Outlined.Share, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share PDF")
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (state.feeStructures.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.RequestQuote,
                            title = "No Class Fee Structures",
                            description = "Define standard monthly, quarterly, half-yearly, or annual fees per class.",
                            actionLabel = "Add Fee Structure",
                            onAction = { showStructureDialog = true }
                        )
                    }
                } else {
                    items(state.feeStructures, key = { it.id }) { fs ->
                        SaasCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${fs.className} • ${fs.frequency}", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                    Text(
                                        "Tuition: ${InstituteAnalytics.formatInr(fs.tuitionFee, sym)} • Admission: ${InstituteAnalytics.formatInr(fs.admissionFee, sym)} • Exam: ${InstituteAnalytics.formatInr(fs.examFee, sym)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateSecondary
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteFeeStructure(fs.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete structure", tint = RoseText)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStructureDialog) {
        FeeStructureDialog(
            session = state.settings.activeSession,
            onDismiss = { showStructureDialog = false },
            onSave = { viewModel.saveFeeStructure(it); showStructureDialog = false }
        )
    }

    if (showPlanDialog) {
        FeePlanDialog(
            state = state,
            onDismiss = { showPlanDialog = false },
            onSave = { viewModel.saveFeePlan(it); showPlanDialog = false }
        )
    }

    collectingPlan?.let { plan ->
        RecordPaymentDialog(
            plan = plan,
            currencySymbol = sym,
            onDismiss = { collectingPlan = null },
            onRecord = { amt, method, payDate, refNo, remarks ->
                viewModel.recordManualFeePayment(plan, amt, method, payDate, refNo, remarks, "Institute Admin")
                collectingPlan = null
            }
        )
    }
}

@Composable
private fun FeeStructureDialog(
    session: String,
    onDismiss: () -> Unit,
    onSave: (FeeStructureRecord) -> Unit
) {
    var className by remember { mutableStateOf("Class 10th") }
    var frequency by remember { mutableStateOf("Monthly") }
    var tuition by remember { mutableStateOf("2500") }
    var admission by remember { mutableStateOf("1000") }
    var exam by remember { mutableStateOf("300") }
    var other by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Add Class Fee Structure") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DropdownField("Class", className, STANDARD_CLASSES, { className = it })
                DropdownField("Billing Frequency", frequency, FeeStructureRecord.FEE_FREQUENCIES, { frequency = it })
                FormInputField("Tuition Fee (₹)", tuition, { tuition = it }, keyboardType = KeyboardType.Number)
                FormInputField("Admission Fee (₹)", admission, { admission = it }, keyboardType = KeyboardType.Number)
                FormInputField("Exam Fee (₹)", exam, { exam = it }, keyboardType = KeyboardType.Number)
                FormInputField("Other Charges (₹)", other, { other = it }, keyboardType = KeyboardType.Number)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    FeeStructureRecord(
                        className = className,
                        academicSession = session,
                        frequency = frequency,
                        tuitionFee = tuition.toLongOrNull() ?: 0L,
                        admissionFee = admission.toLongOrNull() ?: 0L,
                        examFee = exam.toLongOrNull() ?: 0L,
                        otherFee = other.toLongOrNull() ?: 0L
                    )
                )
            }) { Text("Save Structure") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun FeePlanDialog(
    state: InstituteUiState,
    onDismiss: () -> Unit,
    onSave: (StudentFeePlan) -> Unit
) {
    val students = state.students
    var selectedStudent by remember { mutableStateOf(students.firstOrNull()) }
    var planTitle by remember { mutableStateOf("Monthly Tuition Fee") }
    var frequency by remember { mutableStateOf("Monthly") }
    var baseAmt by remember { mutableStateOf("2500") }
    var admAmt by remember { mutableStateOf("0") }
    var extraAmt by remember { mutableStateOf("0") }
    var discAmt by remember { mutableStateOf("0") }
    var concessionReason by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(InstituteAnalytics.todayIso()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Assign Student Fee Plan") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (students.isEmpty()) {
                    Text("Please add at least one student first.", color = RoseText)
                } else {
                    DropdownField(
                        label = "Select Student",
                        selected = selectedStudent?.let { "${it.fullName} (${it.className})" } ?: "",
                        options = students.map { "${it.fullName} (${it.className})" },
                        onSelect = { label ->
                            selectedStudent = students.firstOrNull { "${it.fullName} (${it.className})" == label }
                            val fs = state.feeStructures.firstOrNull { it.className == selectedStudent?.className }
                            if (fs != null) {
                                baseAmt = fs.tuitionFee.toString()
                                frequency = fs.frequency
                            }
                        }
                    )
                    FormInputField("Fee Plan Title", planTitle, { planTitle = it })
                    DropdownField("Frequency", frequency, FeeStructureRecord.FEE_FREQUENCIES, { frequency = it })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FormInputField("Base Fee (₹)", baseAmt, { baseAmt = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                        FormInputField("Admission (₹)", admAmt, { admAmt = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FormInputField("Extra Charges (₹)", extraAmt, { extraAmt = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                        FormInputField("Discount/Scholarship (₹)", discAmt, { discAmt = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                    }
                    FormInputField("Concession Reason", concessionReason, { concessionReason = it }, placeholder = "Merit Scholarship / Sibling Discount")
                    FormInputField("Due Date (YYYY-MM-DD)", dueDate, { dueDate = it })
                    val net = ((baseAmt.toLongOrNull() ?: 0L) + (admAmt.toLongOrNull() ?: 0L) + (extraAmt.toLongOrNull() ?: 0L) - (discAmt.toLongOrNull() ?: 0L)).coerceAtLeast(0L)
                    Text("Total Payable: ${InstituteAnalytics.formatInr(net, state.settings.currencySymbol)} (Paid starts at ₹0)", style = MaterialTheme.typography.titleSmall, color = IceBluePrimary)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedStudent != null && planTitle.isNotBlank(),
                onClick = {
                    val st = selectedStudent ?: return@Button
                    val base = baseAmt.toLongOrNull() ?: 0L
                    val adm = admAmt.toLongOrNull() ?: 0L
                    val extra = extraAmt.toLongOrNull() ?: 0L
                    val disc = discAmt.toLongOrNull() ?: 0L
                    val total = (base + adm + extra - disc).coerceAtLeast(0L)
                    onSave(
                        StudentFeePlan(
                            studentId = st.id,
                            studentName = st.fullName,
                            studentCode = st.studentCode,
                            className = st.className,
                            academicSession = state.settings.activeSession,
                            planTitle = planTitle.trim(),
                            frequency = frequency,
                            baseAmount = base,
                            admissionFee = adm,
                            extraCharges = extra,
                            discountAmount = disc,
                            concessionReason = concessionReason.trim(),
                            totalPayable = total,
                            paidAmount = 0L, // Never auto-marked paid
                            dueDate = dueDate.trim().ifBlank { InstituteAnalytics.todayIso() }
                        )
                    )
                }
            ) { Text("Assign Plan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RecordPaymentDialog(
    plan: StudentFeePlan,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onRecord: (Long, String, String, String, String) -> Unit
) {
    var amountText by remember { mutableStateOf(plan.pendingAmount.toString()) }
    var method by remember { mutableStateOf("UPI") }
    var date by remember { mutableStateOf(InstituteAnalytics.todayIso()) }
    var refNo by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Record Fee Payment") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${plan.studentName} • ${plan.planTitle}", style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                Text("Pending Balance: ${InstituteAnalytics.formatInr(plan.pendingAmount, currencySymbol)}", style = MaterialTheme.typography.bodySmall, color = RoseText)
                FormInputField("Amount Received (₹) *", amountText, { amountText = it }, keyboardType = KeyboardType.Number)
                DropdownField("Payment Method", method, FeePaymentRecord.PAYMENT_METHODS, { method = it })
                FormInputField("Payment Date (YYYY-MM-DD)", date, { date = it })
                FormInputField("Transaction / UTR Reference", refNo, { refNo = it }, placeholder = "Optional for Cash")
                FormInputField("Remarks", remarks, { remarks = it }, placeholder = "Installment 1 / Cleared")
            }
        },
        confirmButton = {
            val amt = amountText.toLongOrNull() ?: 0L
            Button(
                enabled = amt > 0L,
                onClick = { onRecord(amt, method, date.trim(), refNo.trim(), remarks.trim()) }
            ) { Text("Confirm & Issue Receipt") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
