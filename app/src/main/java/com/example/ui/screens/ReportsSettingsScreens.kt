package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.*
import com.example.domain.DocumentExportEngine
import com.example.domain.InstituteAnalytics
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.InstituteUiState
import com.example.viewmodel.InstituteViewModel
import com.example.viewmodel.NavSection
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private val REPORT_CATEGORIES = listOf(
    "Overview",
    "Admissions",
    "Class Strength",
    "Attendance",
    "Fee Collection",
    "Pending Dues",
    "Expenses",
    "Profit & Loss",
    "Exams",
    "Teachers & Staff",
    "Academic Progress"
)

@Composable
fun ReportsAnalyticsScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    val context = LocalContext.current
    val sym = state.settings.currencySymbol
    val sessionOptions = remember(state.settings.sessions, state.settings.activeSession) {
        (listOf("All", state.settings.activeSession) + state.settings.sessions).distinct()
    }
    var selectedSession by remember(state.settings.activeSession) { mutableStateOf("All") }
    var selectedClass by remember { mutableStateOf("All") }
    var monthFilter by remember { mutableStateOf(InstituteAnalytics.currentYearMonth()) }
    var selectedCategory by remember { mutableStateOf("Overview") }

    val filteredStudents = remember(state.students, selectedSession, selectedClass) {
        state.students.filter { st ->
            (selectedSession == "All" || st.academicSession == selectedSession) &&
                (selectedClass == "All" || st.className == selectedClass)
        }
    }
    val filteredAttendance = remember(state.attendance, selectedClass, monthFilter) {
        state.attendance.filter { rec ->
            rec.targetType == "Student" &&
                (selectedClass == "All" || rec.className == selectedClass) &&
                (monthFilter.isBlank() || rec.date.startsWith(monthFilter.trim()))
        }
    }
    val filteredPlans = remember(state.feePlans, selectedSession, selectedClass) {
        state.feePlans.filter { p ->
            (selectedSession == "All" || p.academicSession == selectedSession) &&
                (selectedClass == "All" || p.className == selectedClass)
        }
    }
    val filteredPayments = remember(state.feePayments, selectedClass, monthFilter) {
        state.feePayments.filter { p ->
            (selectedClass == "All" || p.className == selectedClass) &&
                (monthFilter.isBlank() || p.paymentDate.startsWith(monthFilter.trim()))
        }
    }
    val filteredExpenses = remember(state.expenses, monthFilter) {
        state.expenses.filter { e ->
            monthFilter.isBlank() || e.expenseDate.startsWith(monthFilter.trim())
        }
    }
    val filteredExams = remember(state.exams, selectedSession, selectedClass) {
        state.exams.filter { ex ->
            (selectedSession == "All" || ex.academicSession == selectedSession) &&
                (selectedClass == "All" || ex.className == selectedClass)
        }
    }

    val totalCollected = filteredPayments.sumOf { it.amount }
    val totalPending = filteredPlans.sumOf { it.pendingAmount }
    val totalExpenses = filteredExpenses.sumOf { it.amount }
    val netProfit = totalCollected - totalExpenses
    val presentCount = filteredAttendance.count { it.status == "Present" }
    val attendancePct = if (filteredAttendance.isEmpty()) 0 else ((presentCount * 100.0) / filteredAttendance.size).toInt()
    val totalPayroll = state.teachers.filter { it.status == "Active" }.sumOf { it.monthlySalary }

    val classStrengthData = remember(filteredStudents) {
        filteredStudents.groupBy { it.className }
            .map { (cls, list) -> cls.replace("Class ", "C") to list.size.toFloat() }
            .sortedByDescending { it.second }
            .take(8)
    }
    val expenseByCategoryData = remember(filteredExpenses) {
        filteredExpenses.groupBy { it.category }
            .map { (cat, list) -> cat to list.sumOf { it.amount }.toFloat() }
            .sortedByDescending { it.second }
            .take(6)
    }

    fun buildCurrentReportTable(): Triple<String, List<String>, List<List<String>>> = when (selectedCategory) {
        "Admissions" -> Triple(
            "Student Admissions Report",
            listOf("Code", "Name", "Class", "Session", "Admission Date", "Status"),
            filteredStudents.map { listOf(it.studentCode, it.fullName, it.className, it.academicSession, it.admissionDate, it.status) }
        )
        "Class Strength" -> Triple(
            "Class Strength Report",
            listOf("Class", "Active", "Total", "Batches"),
            filteredStudents.groupBy { it.className }.map { (cls, list) ->
                listOf(cls, list.count { it.status == "Active" }.toString(), list.size.toString(), list.map { it.batch }.distinct().joinToString("/"))
            }
        )
        "Attendance" -> Triple(
            "Attendance Summary Report",
            listOf("Date", "Student", "Class", "Batch", "Status"),
            filteredAttendance.map { listOf(it.date, it.personName, it.className, it.batch, it.status) }
        )
        "Fee Collection" -> Triple(
            "Fee Collection Report",
            listOf("Receipt", "Date", "Student", "Class", "Method", "Amount"),
            filteredPayments.map { listOf(it.receiptNumber, it.paymentDate, it.studentName, it.className, it.paymentMethod, InstituteAnalytics.formatInr(it.amount, sym)) }
        )
        "Pending Dues" -> Triple(
            "Pending Fee Dues Report",
            listOf("Student", "Class", "Plan", "Due Date", "Pending"),
            filteredPlans.filter { it.pendingAmount > 0L }.map {
                listOf(it.studentName, it.className, it.planTitle, it.dueDate, InstituteAnalytics.formatInr(it.pendingAmount, sym))
            }
        )
        "Expenses" -> Triple(
            "Expenses Report",
            listOf("Date", "Title", "Category", "Method", "Amount"),
            filteredExpenses.map { listOf(it.expenseDate, it.title, it.category, it.paymentMethod, InstituteAnalytics.formatInr(it.amount, sym)) }
        )
        "Profit & Loss" -> Triple(
            "Income vs Profit & Loss Report",
            listOf("Metric", "Scope", "Amount"),
            listOf(
                listOf("Fee Collection", monthFilter.ifBlank { "All Dates" }, InstituteAnalytics.formatInr(totalCollected, sym)),
                listOf("Total Expenses", monthFilter.ifBlank { "All Dates" }, InstituteAnalytics.formatInr(totalExpenses, sym)),
                listOf("Net Surplus / Deficit", monthFilter.ifBlank { "All Dates" }, InstituteAnalytics.formatInr(netProfit, sym)),
                listOf("Pending Fee Receivables", selectedSession, InstituteAnalytics.formatInr(totalPending, sym))
            )
        )
        "Exams" -> Triple(
            "Examination Performance Report",
            listOf("Exam", "Class", "Students", "Pass Rate", "Avg %"),
            filteredExams.map { ex ->
                val res = InstituteAnalytics.computeExamResults(ex, state.examMarks)
                val evaluated = res.filter { !it.absentFlag }
                val passPct = if (evaluated.isEmpty()) 0 else ((evaluated.count { it.passed } * 100.0) / evaluated.size).toInt()
                val avgPct = if (evaluated.isEmpty()) 0.0 else evaluated.map { it.percentage }.average()
                listOf(ex.title, ex.className, res.size.toString(), "$passPct%", String.format(Locale.US, "%.1f%%", avgPct))
            }
        )
        "Teachers & Staff" -> Triple(
            "Teachers & Staff Payroll Report",
            listOf("Emp ID", "Name", "Role", "Status", "Monthly Salary"),
            state.teachers.map { listOf(it.employeeCode, it.fullName, it.roleName, it.status, InstituteAnalytics.formatInr(it.monthlySalary, sym)) }
        )
        "Academic Progress" -> Triple(
            "Academic Progress Report",
            listOf("Student", "Class", "Attendance %", "Pending Fee", "Status"),
            filteredStudents.map { st ->
                val att = InstituteAnalytics.studentAttendancePercent(st.id, state.attendance)
                val dues = state.feePlans.filter { it.studentId == st.id }.sumOf { it.pendingAmount }
                listOf(st.fullName, st.className, "$att%", InstituteAnalytics.formatInr(dues, sym), st.status)
            }
        )
        else -> Triple(
            "Executive Summary Report",
            listOf("Indicator", "Value"),
            listOf(
                listOf("Total Students (Filtered)", filteredStudents.size.toString()),
                listOf("Active Students", filteredStudents.count { it.status == "Active" }.toString()),
                listOf("Attendance Rate", "$attendancePct%"),
                listOf("Fee Collection", InstituteAnalytics.formatInr(totalCollected, sym)),
                listOf("Pending Dues", InstituteAnalytics.formatInr(totalPending, sym)),
                listOf("Total Expenses", InstituteAnalytics.formatInr(totalExpenses, sym)),
                listOf("Net Profit / Surplus", InstituteAnalytics.formatInr(netProfit, sym)),
                listOf("Active Faculty Payroll", InstituteAnalytics.formatInr(totalPayroll, sym))
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_analytics_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Reports & Analytics",
                subtitle = "Live academic, attendance, and financial intelligence across all modules"
            )
        }

        // Export & Filter Bar
        item {
            SaasCard {
                Text("Report Filters & Exports", style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DropdownField(
                        label = "Session",
                        selected = selectedSession,
                        options = sessionOptions,
                        onSelect = { selectedSession = it },
                        modifier = Modifier.weight(1f)
                    )
                    DropdownField(
                        label = "Class",
                        selected = selectedClass,
                        options = listOf("All") + STANDARD_CLASSES,
                        onSelect = { selectedClass = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FormInputField(
                        label = "Month Filter (YYYY-MM, blank = all)",
                        value = monthFilter,
                        onValueChange = { monthFilter = it },
                        placeholder = "2026-12",
                        modifier = Modifier.weight(1f)
                    )
                    if (monthFilter.isNotBlank()) {
                        OutlinedButton(
                            onClick = { monthFilter = "" },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Text("All Dates")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val (title, headers, rows) = buildCurrentReportTable()
                            val file = DocumentExportEngine.generateTabularReportPdf(
                                context,
                                state.settings,
                                "$title ($selectedCategory)",
                                headers,
                                rows
                            )
                            DocumentExportEngine.printPdfFile(context, file, title)
                            viewModel.emitMessage("Opened print/PDF dialog for $title")
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("export_report_pdf_button")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print / PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            val (title, headers, rows) = buildCurrentReportTable()
                            val safe = title.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
                            val file = DocumentExportEngine.writeCsvFile(context, "$safe.csv", headers, rows)
                            DocumentExportEngine.shareFile(context, file, "text/csv", "Share $title CSV")
                            viewModel.emitMessage("Exported $title CSV (${rows.size} rows)")
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("export_report_csv_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV")
                    }
                }
            }
        }

        // Category selector chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(REPORT_CATEGORIES) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IceBlueContainer,
                            selectedLabelColor = IceBlueDeep
                        )
                    )
                }
            }
        }

        // Top Financial & Academic KPI Strip
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiMetricCard(
                    title = "Fee Collection",
                    value = InstituteAnalytics.formatInr(totalCollected, sym),
                    subtitle = "${filteredPayments.size} receipts",
                    icon = Icons.Outlined.Payments,
                    accentColor = EmeraldText,
                    accentContainer = EmeraldBg,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Pending Dues",
                    value = InstituteAnalytics.formatInr(totalPending, sym),
                    subtitle = "${filteredPlans.count { it.pendingAmount > 0L }} open plans",
                    icon = Icons.Outlined.AccountBalanceWallet,
                    accentColor = AmberText,
                    accentContainer = AmberBg,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiMetricCard(
                    title = "Expenses",
                    value = InstituteAnalytics.formatInr(totalExpenses, sym),
                    subtitle = "${filteredExpenses.size} vouchers",
                    icon = Icons.Outlined.ReceiptLong,
                    accentColor = RoseText,
                    accentContainer = RoseBg,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Net Profit / Loss",
                    value = InstituteAnalytics.formatInr(netProfit, sym),
                    subtitle = if (netProfit >= 0L) "Surplus" else "Deficit",
                    icon = Icons.Outlined.TrendingUp,
                    accentColor = if (netProfit >= 0L) IceBluePrimary else RoseText,
                    accentContainer = if (netProfit >= 0L) IceBlueContainer else RoseBg,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Visual Charts Section
        if (selectedCategory in listOf("Overview", "Class Strength", "Admissions")) {
            item {
                SaasCard {
                    Text("Class-wise Student Strength", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                    Spacer(Modifier.height(4.dp))
                    Text("${filteredStudents.size} students across ${classStrengthData.size} active classes", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                    Spacer(Modifier.height(14.dp))
                    IceBlueBarChart(items = classStrengthData, barColor = IceBluePrimary)
                }
            }
        }

        if (selectedCategory in listOf("Overview", "Attendance", "Academic Progress")) {
            item {
                SaasCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        DonutProgressChart(
                            percentage = attendancePct,
                            label = "Present",
                            accentColor = if (attendancePct >= state.settings.attendanceThreshold) EmeraldText else AmberText,
                            sizeDp = 96.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Attendance Summary", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "$presentCount Present • ${filteredAttendance.count { it.status == "Absent" }} Absent • ${filteredAttendance.count { it.status == "Late" }} Late • ${filteredAttendance.count { it.status == "Leave" }} Leave",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateSecondary
                            )
                            Spacer(Modifier.height(6.dp))
                            val lowStudents = filteredStudents.count { st ->
                                val pct = InstituteAnalytics.studentAttendancePercent(st.id, state.attendance)
                                state.attendance.any { it.personId == st.id } && pct < state.settings.attendanceThreshold
                            }
                            StatusPill(
                                text = "$lowStudents below ${state.settings.attendanceThreshold}% threshold",
                                containerColor = if (lowStudents > 0) RoseBg else EmeraldBg,
                                contentColor = if (lowStudents > 0) RoseText else EmeraldText
                            )
                        }
                    }
                }
            }
        }

        if (selectedCategory in listOf("Overview", "Expenses", "Profit & Loss")) {
            item {
                SaasCard {
                    Text("Expenses by Category", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                    Spacer(Modifier.height(4.dp))
                    Text("Total operational spend: ${InstituteAnalytics.formatInr(totalExpenses, sym)}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                    Spacer(Modifier.height(14.dp))
                    IceBlueBarChart(items = expenseByCategoryData, barColor = IceBlueDeep)
                }
            }
        }

        if (selectedCategory in listOf("Overview", "Exams", "Academic Progress")) {
            item {
                SaasCard {
                    Text("Examination Performance", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                    Spacer(Modifier.height(10.dp))
                    if (filteredExams.isEmpty()) {
                        Text("No examinations scheduled for the selected filters.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filteredExams.take(6).forEach { ex ->
                                val results = InstituteAnalytics.computeExamResults(ex, state.examMarks)
                                val eval = results.filter { !it.absentFlag }
                                val passRate = if (eval.isEmpty()) 0 else ((eval.count { it.passed } * 100.0) / eval.size).toInt()
                                val avg = if (eval.isEmpty()) 0.0 else eval.map { it.percentage }.average()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SurfaceMist)
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ex.title, style = MaterialTheme.typography.labelLarge, color = CharcoalInk)
                                        Text("${ex.className} • ${eval.size} evaluated", style = MaterialTheme.typography.labelSmall, color = SlateSecondary)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            String.format(Locale.US, "Avg %.1f%%", avg),
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                            color = IceBluePrimary
                                        )
                                        Text("Pass: $passRate%", style = MaterialTheme.typography.labelSmall, color = EmeraldText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedCategory in listOf("Overview", "Teachers & Staff")) {
            item {
                SaasCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Teachers & Staff Summary", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                            Text(
                                "${state.teachers.size} total • ${state.teachers.count { it.status == "Active" }} active • ${state.staffLeaves.count { it.status == "Pending" }} pending leaves",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateSecondary
                            )
                        }
                        StatusPill(
                            text = "Payroll ${InstituteAnalytics.formatInr(totalPayroll, sym)}/mo",
                            containerColor = IceBlueContainer,
                            contentColor = IceBlueDeep
                        )
                    }
                }
            }
        }

        // Tabular Preview for the Active Report Category
        item {
            val (title, headers, rows) = buildCurrentReportTable()
            SaasCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                    StatusPill(text = "${rows.size} rows")
                }
                Spacer(Modifier.height(10.dp))
                if (rows.isEmpty()) {
                    Text("No matching records found for the current filters.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        rows.take(15).forEach { r ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CanvasOffWhite)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        r.take(2).joinToString(" • "),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CharcoalInk
                                    )
                                    if (r.size > 2) {
                                        Text(
                                            headers.drop(2).zip(r.drop(2)).joinToString(" • ") { (h, v) -> "$h: $v" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateSecondary
                                        )
                                    }
                                }
                            }
                        }
                        if (rows.size > 15) {
                            Text(
                                "Showing first 15 of ${rows.size} rows. Use Export CSV or Print / PDF for the complete report.",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel,
    adminName: String,
    adminEmail: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = state.settings

    var instituteName by remember(settings) { mutableStateOf(settings.instituteName) }
    var logoUri by remember(settings) { mutableStateOf(settings.logoUri) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var phone by remember(settings) { mutableStateOf(settings.phone) }
    var email by remember(settings) { mutableStateOf(settings.email) }
    var activeSession by remember(settings) { mutableStateOf(settings.activeSession) }
    var sessions by remember(settings) { mutableStateOf(settings.sessions.ifEmpty { listOf("2026-27") }) }
    var newSessionInput by remember { mutableStateOf("") }
    var receiptPrefix by remember(settings) { mutableStateOf(settings.receiptPrefix) }
    var receiptFooter by remember(settings) { mutableStateOf(settings.receiptFooter) }
    var idCardSubtitle by remember(settings) { mutableStateOf(settings.idCardSubtitle) }
    var attendanceThreshold by remember(settings) { mutableStateOf(settings.attendanceThreshold.toString()) }
    var notifyFees by remember(settings) { mutableStateOf(settings.notifyFees) }
    var notifyAttendance by remember(settings) { mutableStateOf(settings.notifyAttendance) }
    var notifyExams by remember(settings) { mutableStateOf(settings.notifyExams) }

    var showAddRoleDialog by remember { mutableStateOf(false) }
    var deleteRoleTarget by remember { mutableStateOf<StaffRoleRecord?>(null) }
    var showLoadDemoConfirm by remember { mutableStateOf(false) }
    var showClearDemoConfirm by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            logoUri = uri.toString()
            viewModel.emitMessage("Logo selected — tap Save Institute Profile to apply")
        }
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val jsonText = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!jsonText.isNullOrBlank()) {
                    viewModel.restoreBackupJson(jsonText)
                } else {
                    viewModel.emitMessage("Selected backup file is empty")
                }
            } catch (e: Exception) {
                viewModel.emitMessage("Unable to read backup file: ${e.localizedMessage}")
            }
        }
    }

    fun persistSettings() {
        val threshold = attendanceThreshold.toLongOrNull()?.coerceIn(10L, 100L) ?: 75L
        viewModel.saveSettings(
            settings.copy(
                instituteName = instituteName.trim().ifBlank { "OK Vision Institute" },
                logoUri = logoUri,
                address = address.trim(),
                phone = phone.trim(),
                email = email.trim(),
                activeSession = activeSession.trim().ifBlank { "2026-27" },
                sessions = (sessions + activeSession).distinct().filter { it.isNotBlank() },
                receiptPrefix = receiptPrefix.trim().ifBlank { "OVI-RCP" },
                receiptFooter = receiptFooter.trim(),
                idCardSubtitle = idCardSubtitle.trim(),
                attendanceThreshold = threshold,
                notifyFees = notifyFees,
                notifyAttendance = notifyAttendance,
                notifyExams = notifyExams
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Settings",
                subtitle = "Institute branding, academic sessions, templates, roles, backup & admin security",
                actionLabel = "Save All",
                actionIcon = Icons.Outlined.Save,
                actionTag = "save_settings_button",
                onAction = { persistSettings() }
            )
        }

        // 1. Institute Profile & Branding
        item {
            SaasCard {
                Text("Institute Profile & Branding", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (logoUri.isNotBlank()) {
                        AsyncImage(
                            model = logoUri,
                            contentDescription = "Institute logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(IceBlueContainer)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(IceBlueContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.School, contentDescription = "Institute Crest", tint = IceBluePrimary, modifier = Modifier.size(28.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(instituteName.ifBlank { "OK Vision Institute" }, style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                        Text("Shown on receipts, ID cards, report cards & PDFs", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                    }
                    OutlinedButton(
                        onClick = {
                            logoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("pick_logo_button")
                    ) {
                        Text("Logo")
                    }
                }
                Spacer(Modifier.height(12.dp))
                FormInputField("Institute Name", instituteName, { instituteName = it })
                Spacer(Modifier.height(10.dp))
                FormInputField("Address", address, { address = it }, singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FormInputField("Phone", phone, { phone = it }, keyboardType = KeyboardType.Phone, modifier = Modifier.weight(1f))
                    FormInputField("Email", email, { email = it }, keyboardType = KeyboardType.Email, modifier = Modifier.weight(1f))
                }
            }
        }

        // 2. Academic Sessions & Quick Links
        item {
            SaasCard {
                Text("Academic Sessions & Structure Shortcuts", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                Spacer(Modifier.height(10.dp))
                DropdownField(
                    label = "Active Academic Session (April – March)",
                    selected = activeSession,
                    options = (sessions + activeSession).distinct(),
                    onSelect = { activeSession = it }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FormInputField(
                        label = "Add New Session",
                        value = newSessionInput,
                        onValueChange = { newSessionInput = it },
                        placeholder = "e.g. 2027-28",
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = {
                            val trimmed = newSessionInput.trim()
                            if (trimmed.isNotBlank() && trimmed !in sessions) {
                                sessions = sessions + trimmed
                                activeSession = trimmed
                                newSessionInput = ""
                                persistSettings()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Text("Add")
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { viewModel.selectSection(NavSection.CLASSES_SUBJECTS) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Class, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Manage Classes")
                    }
                    OutlinedButton(
                        onClick = { viewModel.selectSection(NavSection.FEES_PAYMENTS) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Fee Structures")
                    }
                }
            }
        }

        // 3. Receipt Design, ID Card & Attendance / Notifications
        item {
            SaasCard {
                Text("Receipt Design, ID Card & Alert Preferences", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FormInputField("Receipt Prefix", receiptPrefix, { receiptPrefix = it }, placeholder = "OVI-RCP", modifier = Modifier.weight(1f))
                    FormInputField("Min Attendance (%)", attendanceThreshold, { attendanceThreshold = it.filter { c -> c.isDigit() } }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                FormInputField("Student ID Card Subtitle", idCardSubtitle, { idCardSubtitle = it })
                Spacer(Modifier.height(10.dp))
                FormInputField("Receipt Footer Note", receiptFooter, { receiptFooter = it }, singleLine = false, minLines = 2)
                Spacer(Modifier.height(12.dp))
                SettingToggleRow("Fee Due & Overdue Alerts", "Highlight pending and overdue fee plans on dashboard", notifyFees) { notifyFees = it }
                SettingToggleRow("Low Attendance Alerts", "Flag students dropping below minimum attendance %", notifyAttendance) { notifyAttendance = it }
                SettingToggleRow("Examination Reminders", "Show upcoming tests and result alerts on dashboard", notifyExams) { notifyExams = it }
            }
        }

        // 4. Staff Roles & Permissions (Ready for Future Staff Portals)
        item {
            SaasCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Staff Roles & Permissions", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                        Text("Access profiles ready for future multi-staff accounts", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                    }
                    FilledTonalButton(
                        onClick = { showAddRoleDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("add_staff_role_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Role")
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (state.staffRoles.isEmpty()) {
                    Text("No custom staff roles defined yet. Institute Admin has full access.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.staffRoles.forEach { role ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CanvasOffWhite,
                                border = BorderStroke(1.dp, SurfaceFog)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(role.roleName, style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                                            if (role.demoData) DemoBadge()
                                        }
                                        if (role.description.isNotBlank()) {
                                            Text(role.description, style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                        }
                                        if (role.permissions.isNotEmpty()) {
                                            Text(
                                                "Permissions: ${role.permissions.joinToString(", ")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = IceBluePrimary
                                            )
                                        }
                                    }
                                    IconButton(onClick = { deleteRoleTarget = role }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete role", tint = RoseText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Data Backup, Restore & Demo Data Mode
        item {
            SaasCard {
                Text("Data Backup, Restore & Demo Mode", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Export a full JSON snapshot of all institute records or restore from a saved backup file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateSecondary
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            scope.launch {
                                val res = viewModel.exportBackupJson()
                                res.fold(
                                    onSuccess = { json ->
                                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                        val file = File(dir, "OKVision_Backup_${InstituteAnalytics.todayIso()}.json")
                                        file.writeText(json)
                                        DocumentExportEngine.shareFile(context, file, "application/json", "Export OK Vision Backup JSON")
                                        viewModel.emitMessage("Backup exported (${file.name})")
                                    },
                                    onFailure = { e ->
                                        viewModel.emitMessage(e.localizedMessage ?: "Backup export failed")
                                    }
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("export_backup_button")
                    ) {
                        Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = { restoreJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("restore_backup_button")
                    ) {
                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore JSON")
                    }
                }
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = SurfaceFog)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Sample Demo Dataset", style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                            if (state.hasDemoData) DemoBadge()
                        }
                        Text(
                            if (state.hasDemoData) "Demo records are currently active and labeled with DEMO badges."
                            else "Load optional sample records to explore every module immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateSecondary
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { showLoadDemoConfirm = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("settings_load_demo_button")
                    ) {
                        Text("Load Demo Data")
                    }
                    if (state.hasDemoData) {
                        OutlinedButton(
                            onClick = { showClearDemoConfirm = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseText),
                            modifier = Modifier.weight(1f).testTag("settings_clear_demo_button")
                        ) {
                            Text("Clear Demo Data")
                        }
                    }
                }
            }
        }

        // 6. Admin Account & Security
        item {
            val isLocalMode = adminEmail.equals("Local Device Storage", ignoreCase = true)
            SaasCard {
                Text("Institute Admin Account", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(IceBlueContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.AdminPanelSettings, contentDescription = "Admin", tint = IceBluePrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(adminName.ifBlank { "Institute Admin" }, style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                        Text(
                            if (isLocalMode) "On-device institute storage" else adminEmail.ifBlank { "Signed in via Google" },
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateSecondary
                        )
                        Text(
                            if (isLocalMode) "Local storage active • Saved on this device"
                            else "Cloud sync active • Firebase Firestore",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLocalMode) IceBluePrimary else EmeraldText
                        )
                    }
                    if (isLocalMode) {
                        StatusPill(
                            text = "Offline Ready",
                            containerColor = IceBlueContainer,
                            contentColor = IceBlueDeep
                        )
                    } else {
                        OutlinedButton(
                            onClick = { showSignOutConfirm = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseText),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }
    }

    if (showAddRoleDialog) {
        AddStaffRoleDialog(
            onDismiss = { showAddRoleDialog = false },
            onSave = { role ->
                viewModel.saveStaffRole(role)
                showAddRoleDialog = false
            }
        )
    }

    deleteRoleTarget?.let { role ->
        ConfirmActionDialog(
            title = "Delete Staff Role",
            message = "Remove the '${role.roleName}' permission profile?",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deleteStaffRole(role.id)
                deleteRoleTarget = null
            },
            onDismiss = { deleteRoleTarget = null }
        )
    }

    if (showLoadDemoConfirm) {
        ConfirmActionDialog(
            title = "Load Demo Dataset",
            message = "This adds sample classes, students, teachers, attendance, fee plans, exams, and expenses tagged with a DEMO badge. You can clear all demo records in one tap anytime.",
            confirmLabel = "Load Demo Data",
            isDestructive = false,
            onConfirm = {
                showLoadDemoConfirm = false
                viewModel.loadDemoData()
            },
            onDismiss = { showLoadDemoConfirm = false }
        )
    }

    if (showClearDemoConfirm) {
        ConfirmActionDialog(
            title = "Clear All Demo Data",
            message = "Remove every record marked as DEMO while preserving your real institute data?",
            confirmLabel = "Clear Demo Data",
            isDestructive = true,
            onConfirm = {
                showClearDemoConfirm = false
                viewModel.clearDemoData()
            },
            onDismiss = { showClearDemoConfirm = false }
        )
    }

    if (showSignOutConfirm) {
        ConfirmActionDialog(
            title = "Sign Out",
            message = "Sign out of OK Vision Institute Admin Portal on this device?",
            confirmLabel = "Sign Out",
            isDestructive = true,
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false }
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AddStaffRoleDialog(
    onDismiss: () -> Unit,
    onSave: (StaffRoleRecord) -> Unit
) {
    var roleName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val allPermissions = listOf("Students", "Attendance", "Fees", "Exams", "Homework", "Library", "Timetable", "Reports")
    val selectedPerms = remember { mutableStateListOf("Students", "Attendance") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Create Staff Role Profile", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormInputField("Role Name", roleName, { roleName = it }, placeholder = "e.g. Fee Accountant / Senior Faculty")
                FormInputField("Description", description, { description = it }, placeholder = "Responsibilities summary")
                Text("Module Permissions", style = MaterialTheme.typography.labelLarge, color = CharcoalInk)
                allPermissions.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { perm ->
                            val active = perm in selectedPerms
                            FilterChip(
                                selected = active,
                                onClick = { if (active) selectedPerms.remove(perm) else selectedPerms.add(perm) },
                                label = { Text(perm) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = roleName.isNotBlank(),
                onClick = {
                    onSave(
                        StaffRoleRecord(
                            roleName = roleName.trim(),
                            description = description.trim(),
                            permissions = selectedPerms.toList()
                        )
                    )
                }
            ) {
                Text("Save Role")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
