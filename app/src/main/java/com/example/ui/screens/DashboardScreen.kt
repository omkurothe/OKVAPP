package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.InstituteAnalytics
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.InstituteUiState
import com.example.viewmodel.InstituteViewModel
import com.example.viewmodel.NavSection

@Composable
fun DashboardScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel,
    isWide: Boolean
) {
    val m = state.metrics
    val sym = state.settings.currencySymbol
    val today = remember { InstituteAnalytics.todayIso() }
    val dayName = remember { InstituteAnalytics.todayDayOfWeek() }
    var showClearDemoConfirm by remember { mutableStateOf(false) }

    val kpis = listOf(
        KpiSpec("Total Students", m.totalStudents.toString(), "${m.activeStudents} active", Icons.Outlined.Groups, IceBluePrimary, IceBlueContainer, NavSection.STUDENTS),
        KpiSpec("Active Students", m.activeStudents.toString(), "Enrolled this session", Icons.Outlined.HowToReg, EmeraldText, EmeraldBg, NavSection.STUDENTS),
        KpiSpec("New Admissions", m.newAdmissionsThisMonth.toString(), "Joined this month", Icons.Outlined.PersonAdd, IceBluePrimary, IceBlueContainer, NavSection.ADMISSIONS),
        KpiSpec("Total Teachers", m.totalTeachers.toString(), "${state.teachers.count { it.status == "Active" }} active faculty", Icons.Outlined.School, IndigoText, IndigoBg, NavSection.TEACHERS_STAFF),
        KpiSpec("Today's Attendance", "${m.todayAttendancePercent}%", "${m.todayPresentCount}/${m.todayMarkedCount} marked", Icons.Outlined.FactCheck, EmeraldText, EmeraldBg, NavSection.ATTENDANCE),
        KpiSpec("Today's Classes", m.todayClassesCount.toString(), "$dayName schedule", Icons.Outlined.CalendarToday, IceBluePrimary, IceBlueContainer, NavSection.TIMETABLE_CALENDAR),
        KpiSpec("Pending Fees", InstituteAnalytics.formatInr(m.pendingFeeAmount, sym), "${m.overduePlansCount} overdue plans", Icons.Outlined.AccountBalanceWallet, AmberText, AmberBg, NavSection.FEES_PAYMENTS),
        KpiSpec("Monthly Collection", InstituteAnalytics.formatInr(m.monthlyFeeCollection, sym), "Fees collected this month", Icons.Outlined.Payments, EmeraldText, EmeraldBg, NavSection.FEES_PAYMENTS),
        KpiSpec("Monthly Expenses", InstituteAnalytics.formatInr(m.monthlyExpenses, sym), "Salaries & operations", Icons.Outlined.ReceiptLong, RoseText, RoseBg, NavSection.EXPENSES_ACCOUNTS),
        KpiSpec("Net Monthly Income", InstituteAnalytics.formatInr(m.netMonthlyIncome, sym), if (m.netMonthlyIncome >= 0L) "Monthly surplus" else "Monthly deficit", Icons.Outlined.TrendingUp, if (m.netMonthlyIncome >= 0L) IceBluePrimary else RoseText, if (m.netMonthlyIncome >= 0L) IceBlueContainer else RoseBg, NavSection.REPORTS_ANALYTICS)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = state.settings.instituteName,
                subtitle = "Academic Session ${state.settings.activeSession} • $dayName, $today",
                actionLabel = "New Admission",
                actionIcon = Icons.Outlined.PersonAdd,
                actionTag = "dashboard_new_admission_btn",
                onAction = { viewModel.selectSection(NavSection.ADMISSIONS) }
            )
        }

        // First-launch empty state / optional Demo Data banner
        if (state.students.isEmpty() && state.classes.isEmpty() && state.teachers.isEmpty() && !state.isLoading) {
            item {
                SaasCard(
                    containerColor = IceBlueContainer,
                    borderColor = IceBlueBorder
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Welcome to OK Vision Institute IMS",
                                style = MaterialTheme.typography.titleMedium,
                                color = IceBlueDeep
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Your live workspace starts clean with zero fake data. Begin by adding classes and students, or load clearly labeled demo records to explore all 17 modules.",
                                style = MaterialTheme.typography.bodySmall,
                                color = IceBlueDeep
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { viewModel.loadDemoData() },
                            enabled = !state.isMutating,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("load_demo_data_button")
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Load Demo Data")
                        }
                        OutlinedButton(
                            onClick = { viewModel.selectSection(NavSection.CLASSES_SUBJECTS) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Set Up Classes")
                        }
                    }
                }
            }
        } else if (state.hasDemoData) {
            item {
                SaasCard(
                    containerColor = AmberBg,
                    borderColor = AmberText.copy(alpha = 0.25f),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            DemoBadge()
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Demonstration records are active and marked with DEMO.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberText
                            )
                        }
                        TextButton(
                            onClick = { showClearDemoConfirm = true },
                            modifier = Modifier.testTag("clear_demo_data_button")
                        ) {
                            Text("Remove Demo", color = RoseText)
                        }
                    }
                }
            }
        }

        // Quick Action Buttons
        item {
            SaasCard(contentPadding = PaddingValues(12.dp)) {
                Text("Quick Actions", style = MaterialTheme.typography.titleSmall, color = SlateSecondary)
                Spacer(Modifier.height(10.dp))
                val quickActions = listOf(
                    Triple("Admit Student", Icons.Outlined.PersonAdd, NavSection.ADMISSIONS),
                    Triple("Mark Attendance", Icons.Outlined.FactCheck, NavSection.ATTENDANCE),
                    Triple("Collect Fee", Icons.Outlined.Payments, NavSection.FEES_PAYMENTS),
                    Triple("Schedule Exam", Icons.Outlined.Assignment, NavSection.EXAMS_RESULTS),
                    Triple("Post Notice", Icons.Outlined.Campaign, NavSection.ANNOUNCEMENTS),
                    Triple("Log Expense", Icons.Outlined.ReceiptLong, NavSection.EXPENSES_ACCOUNTS)
                )
                val cols = if (isWide) 6 else 3
                quickActions.chunked(cols).forEachIndexed { rIdx, row ->
                    if (rIdx > 0) Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { (label, icon, target) ->
                            OutlinedButton(
                                onClick = { viewModel.selectSection(target) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(icon, contentDescription = label, tint = IceBluePrimary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = CharcoalInk, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 10 Real-Time KPI Cards Grid
        item {
            val cols = if (isWide) 5 else 2
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                kpis.chunked(cols).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { k ->
                            KpiMetricCard(
                                title = k.title,
                                value = k.value,
                                subtitle = k.subtitle,
                                icon = k.icon,
                                accentColor = k.accent,
                                accentContainer = k.container,
                                onClick = { viewModel.selectSection(k.target) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        // Daily Attendance Summary + Admission Overview
        item {
            val strengthByClass = state.students
                .filter { it.status == "Active" }
                .groupingBy { it.className }
                .eachCount()
                .entries
                .sortedBy { it.key }
                .take(6)
                .map { it.key.removePrefix("Class ") to it.value.toFloat() }

            if (isWide) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AttendanceOverviewCard(state, Modifier.weight(1f)) { viewModel.selectSection(NavSection.ATTENDANCE) }
                    AdmissionOverviewCard(strengthByClass, state.students.size, Modifier.weight(1f)) { viewModel.selectSection(NavSection.STUDENTS) }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AttendanceOverviewCard(state, Modifier.fillMaxWidth()) { viewModel.selectSection(NavSection.ATTENDANCE) }
                    AdmissionOverviewCard(strengthByClass, state.students.size, Modifier.fillMaxWidth()) { viewModel.selectSection(NavSection.STUDENTS) }
                }
            }
        }

        // Today's Timetable & Upcoming Examinations
        item {
            val todayClasses = state.timetable.filter { it.dayOfWeek.equals(dayName, ignoreCase = true) }
            val upcomingExams = state.exams.filter { it.startDate >= today }.sortedBy { it.startDate }.take(4)

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SaasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Today's Timetable ($dayName)", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                        TextButton(onClick = { viewModel.selectSection(NavSection.TIMETABLE_CALENDAR) }) { Text("View Full") }
                    }
                    if (todayClasses.isEmpty()) {
                        Text("No classes scheduled for $dayName yet.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    } else {
                        todayClasses.take(5).forEach { entry ->
                            HorizontalDivider(color = SurfaceMist, modifier = Modifier.padding(vertical = 8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${entry.className} • ${entry.subjectName}", style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                                    Text("${entry.startTime}–${entry.endTime} • ${entry.teacherName.ifBlank { "Unassigned" }} • ${entry.classroom.ifBlank { "Classroom" }}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                }
                                val (bg, fg) = statusColorsFor(entry.status)
                                StatusPill(entry.status, containerColor = bg, contentColor = fg)
                            }
                        }
                    }
                }

                SaasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Upcoming Tests & Examinations", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                        TextButton(onClick = { viewModel.selectSection(NavSection.EXAMS_RESULTS) }) { Text("Manage") }
                    }
                    if (upcomingExams.isEmpty()) {
                        Text("No upcoming exams scheduled.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    } else {
                        upcomingExams.forEach { exam ->
                            HorizontalDivider(color = SurfaceMist, modifier = Modifier.padding(vertical = 8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(exam.title, style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                                    Text("${exam.className} • ${exam.examType} • Starts ${exam.startDate}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                }
                                StatusPill("${exam.maxMarksPerSubject} Marks")
                            }
                        }
                    }
                }
            }
        }

        // Recent Fee Transactions & Pending Fee Reminders
        item {
            val pendingPlans = state.feePlans.filter { it.pendingAmount > 0L }.sortedBy { it.dueDate }.take(4)
            val recentPayments = state.feePayments.take(4)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SaasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent Fee Transactions", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                        TextButton(onClick = { viewModel.selectSection(NavSection.FEES_PAYMENTS) }) { Text("All Payments") }
                    }
                    if (recentPayments.isEmpty()) {
                        Text("No fee payments recorded yet.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    } else {
                        recentPayments.forEach { pay ->
                            HorizontalDivider(color = SurfaceMist, modifier = Modifier.padding(vertical = 8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(pay.studentName, style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                                    Text("${pay.receiptNumber} • ${pay.paymentMethod} • ${pay.paymentDate}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                }
                                Text(
                                    text = InstituteAnalytics.formatInr(pay.amount, sym),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = EmeraldText
                                )
                            }
                        }
                    }
                }

                SaasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Pending Fee Reminders", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                        TextButton(onClick = { viewModel.selectSection(NavSection.FEES_PAYMENTS) }) { Text("Collect") }
                    }
                    if (pendingPlans.isEmpty()) {
                        Text("All student fee plans are cleared.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    } else {
                        pendingPlans.forEach { plan ->
                            val overdue = InstituteAnalytics.isOverdue(plan, today)
                            HorizontalDivider(color = SurfaceMist, modifier = Modifier.padding(vertical = 8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${plan.studentName} (${plan.className})", style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                                    Text("${plan.planTitle} • Due ${plan.dueDate}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        InstituteAnalytics.formatInr(plan.pendingAmount, sym),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                        color = if (overdue) RoseText else AmberText
                                    )
                                    StatusPill(
                                        if (overdue) "Overdue" else "Pending",
                                        containerColor = if (overdue) RoseBg else AmberBg,
                                        contentColor = if (overdue) RoseText else AmberText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Important Announcements
        item {
            SaasCard(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Important Announcements", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                    TextButton(onClick = { viewModel.selectSection(NavSection.ANNOUNCEMENTS) }) { Text("View All") }
                }
                if (state.announcements.isEmpty()) {
                    Text("No notices posted yet.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                } else {
                    state.announcements.take(3).forEach { ann ->
                        HorizontalDivider(color = SurfaceMist, modifier = Modifier.padding(vertical = 8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(ann.title, style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                                Spacer(Modifier.height(2.dp))
                                Text(ann.message, style = MaterialTheme.typography.bodySmall, color = SlateSecondary, maxLines = 2)
                            }
                            Spacer(Modifier.width(8.dp))
                            StatusPill(ann.category)
                        }
                    }
                }
            }
        }
    }

    if (showClearDemoConfirm) {
        ConfirmActionDialog(
            title = "Remove All Demo Data?",
            message = "This will permanently delete all records marked with DEMO across every module. Any real institute records you entered will remain untouched.",
            confirmLabel = "Remove Demo Data",
            onConfirm = {
                showClearDemoConfirm = false
                viewModel.clearDemoData()
            },
            onDismiss = { showClearDemoConfirm = false }
        )
    }
}

@Composable
private fun AttendanceOverviewCard(
    state: InstituteUiState,
    modifier: Modifier,
    onOpen: () -> Unit
) {
    val today = remember { InstituteAnalytics.todayIso() }
    val todayRecs = state.attendance.filter { it.targetType == "Student" && it.date == today }
    val present = todayRecs.count { it.status == "Present" }
    val absent = todayRecs.count { it.status == "Absent" }
    val leave = todayRecs.count { it.status == "Leave" }
    SaasCard(modifier = modifier, onClick = onOpen) {
        Text("Daily Attendance Summary", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            DonutProgressChart(
                percentage = state.metrics.todayAttendancePercent,
                label = "Present",
                accentColor = EmeraldText
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Present: $present", style = MaterialTheme.typography.bodyMedium, color = EmeraldText)
                Text("Absent: $absent", style = MaterialTheme.typography.bodyMedium, color = RoseText)
                Text("On Leave: $leave", style = MaterialTheme.typography.bodyMedium, color = AmberText)
                Text("Marked Total: ${todayRecs.size}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
            }
        }
    }
}

@Composable
private fun AdmissionOverviewCard(
    strengthByClass: List<Pair<String, Float>>,
    totalCount: Int,
    modifier: Modifier,
    onOpen: () -> Unit
) {
    SaasCard(modifier = modifier, onClick = onOpen) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Student Strength by Class", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
            StatusPill("$totalCount Total")
        }
        Spacer(Modifier.height(10.dp))
        IceBlueBarChart(items = strengthByClass, chartHeight = 110.dp)
    }
}

private data class KpiSpec(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val accent: androidx.compose.ui.graphics.Color,
    val container: androidx.compose.ui.graphics.Color,
    val target: NavSection
)
