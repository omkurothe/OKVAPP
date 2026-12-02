package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import java.util.Locale

@Composable
fun ExamsResultsScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    val context = LocalContext.current
    var showCreateExam by remember { mutableStateOf(false) }
    var selectedExamId by remember(state.exams) { mutableStateOf(state.exams.firstOrNull()?.id ?: "") }
    var enteringMarksForExam by remember { mutableStateOf<ExamRecord?>(null) }
    var deletingExam by remember { mutableStateOf<ExamRecord?>(null) }

    val selectedExam = state.exams.firstOrNull { it.id == selectedExamId } ?: state.exams.firstOrNull()
    val results = remember(selectedExam, state.examMarks) {
        if (selectedExam != null) InstituteAnalytics.computeExamResults(selectedExam, state.examMarks) else emptyList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("exams_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Examinations & Results",
                subtitle = "Tests, marks entry, auto grading, rank lists & printable report cards",
                actionLabel = "Create Exam",
                onAction = { showCreateExam = true }
            )
        }

        if (state.exams.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Assignment,
                    title = "No Examinations Scheduled",
                    description = "Create Unit Tests, Monthly Tests, Half-Yearly, or Annual Exams to enter marks and generate report cards.",
                    actionLabel = "Create First Exam",
                    onAction = { showCreateExam = true }
                )
            }
        } else {
            item {
                SaasCard(contentPadding = PaddingValues(12.dp)) {
                    DropdownField(
                        label = "Select Examination",
                        selected = selectedExam?.let { "${it.title} (${it.className})" } ?: "",
                        options = state.exams.map { "${it.title} (${it.className})" },
                        onSelect = { label ->
                            selectedExamId = state.exams.firstOrNull { "${it.title} (${it.className})" == label }?.id ?: ""
                        }
                    )
                    if (selectedExam != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "${selectedExam.examType} • ${selectedExam.startDate} to ${selectedExam.endDate.ifBlank { selectedExam.startDate }} • Subjects: ${selectedExam.subjects.joinToString(", ")} • Max ${selectedExam.maxMarksPerSubject}/subject",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { enteringMarksForExam = selectedExam }, shape = RoundedCornerShape(8.dp)) {
                                Icon(Icons.Outlined.EditNote, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Enter Student Marks")
                            }
                            OutlinedButton(
                                onClick = { deletingExam = selectedExam },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Delete Exam", color = RoseText)
                            }
                        }
                    }
                }
            }

            if (selectedExam != null) {
                val passedCount = results.count { it.passed }
                val failedCount = results.count { !it.passed && !it.absentFlag }
                val absentCount = results.count { it.absentFlag }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMetricCard("Passed", passedCount.toString(), "Met >= ${selectedExam.passPercent}%", Icons.Outlined.CheckCircle, Modifier.weight(1f), EmeraldText, EmeraldBg)
                        KpiMetricCard("Failed", failedCount.toString(), "Needs support", Icons.Outlined.Cancel, Modifier.weight(1f), RoseText, RoseBg)
                        KpiMetricCard("Absent", absentCount.toString(), "Missed exam", Icons.Outlined.PersonOff, Modifier.weight(1f), AmberText, AmberBg)
                    }
                }

                // Subject-wise performance analysis
                if (results.isNotEmpty() && selectedExam.subjects.isNotEmpty()) {
                    item {
                        val subjectAvg = selectedExam.subjects.map { subj ->
                            val presentMarks = results.filter { !it.absentFlag }.mapNotNull { it.subjectMarks[subj] }
                            val avg = if (presentMarks.isEmpty()) 0f else presentMarks.average().toFloat()
                            subj to avg
                        }
                        SaasCard {
                            Text("Subject-Wise Average Marks (out of ${selectedExam.maxMarksPerSubject})", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                            Spacer(Modifier.height(10.dp))
                            IceBlueBarChart(items = subjectAvg, chartHeight = 120.dp)
                        }
                    }
                }

                // Rank List & Report Cards
                if (results.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Grading,
                            title = "No Marks Entered Yet",
                            description = "Tap 'Enter Student Marks' above to record scores for ${selectedExam.className}.",
                            actionLabel = "Enter Marks",
                            onAction = { enteringMarksForExam = selectedExam }
                        )
                    }
                } else {
                    items(results, key = { it.markId }) { res ->
                        val statusText = when {
                            res.absentFlag -> "Absent"
                            res.passed -> "Passed"
                            else -> "Failed"
                        }
                        val (bg, fg) = statusColorsFor(if (res.passed) "Completed" else statusText)
                        SaasCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${if (res.rank > 0) "#${res.rank} " else ""}${res.studentName} (${res.studentCode})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CharcoalInk
                                    )
                                    Text(
                                        if (res.absentFlag) "Marked Absent"
                                        else "${res.totalObtained}/${res.totalMax} (${String.format(Locale.US, "%.1f", res.percentage)}%) • Grade ${res.grade}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = IceBluePrimary
                                    )
                                    val subjBreakdown = res.subjectMarks.entries.joinToString(" • ") { "${it.key}: ${it.value}" }
                                    if (subjBreakdown.isNotBlank()) {
                                        Text(subjBreakdown, style = MaterialTheme.typography.labelSmall, color = SlateSecondary)
                                    }
                                }
                                StatusPill(statusText, containerColor = bg, contentColor = fg)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val pdf = DocumentExportEngine.generateReportCardPdf(context, state.settings, selectedExam, res)
                                        DocumentExportEngine.printPdfFile(context, pdf, "ReportCard_${res.studentCode}")
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Outlined.Print, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Print Report Card")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val pdf = DocumentExportEngine.generateReportCardPdf(context, state.settings, selectedExam, res)
                                        DocumentExportEngine.shareFile(context, pdf, "application/pdf", "Report Card - ${res.studentName}")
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
        }
    }

    if (showCreateExam) {
        CreateExamDialog(
            state = state,
            onDismiss = { showCreateExam = false },
            onSave = { viewModel.saveExam(it); showCreateExam = false }
        )
    }

    enteringMarksForExam?.let { exam ->
        EnterMarksDialog(
            exam = exam,
            students = state.students.filter { it.className == exam.className && it.status == "Active" },
            existingMarks = state.examMarks.filter { it.examId == exam.id },
            onDismiss = { enteringMarksForExam = null },
            onSave = { mark ->
                viewModel.saveExamMark(mark)
                enteringMarksForExam = null
            }
        )
    }

    deletingExam?.let { ex ->
        ConfirmActionDialog(
            title = "Delete ${ex.title}?",
            message = "Remove this examination from schedule?",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteExam(ex.id); deletingExam = null },
            onDismiss = { deletingExam = null }
        )
    }
}

@Composable
fun HomeworkScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    var classFilter by remember { mutableStateOf("All") }
    var teacherFilter by remember { mutableStateOf("All") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val classOptions = remember(state.classes, state.homework) {
        listOf("All") + (state.classes.map { it.name } + state.homework.map { it.className } + STANDARD_CLASSES).distinct()
    }
    val teacherOptions = remember(state.teachers, state.homework) {
        listOf("All") + (state.teachers.map { it.fullName } + state.homework.map { it.teacherName }).filter { it.isNotBlank() }.distinct()
    }

    val filtered = remember(state.homework, classFilter, teacherFilter) {
        state.homework.filter {
            (classFilter == "All" || it.className == classFilter) &&
                (teacherFilter == "All" || it.teacherName == teacherFilter)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("homework_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Homework & Assignments",
                subtitle = "Assign class-wise work, set deadlines & track completion",
                actionLabel = "Assign Work",
                onAction = { showCreateDialog = true }
            )
        }

        item {
            SaasCard(contentPadding = PaddingValues(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownField("Class", classFilter, classOptions, { classFilter = it }, modifier = Modifier.weight(1f))
                    DropdownField("Teacher", teacherFilter, teacherOptions, { teacherFilter = it }, modifier = Modifier.weight(1f))
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.EditCalendar,
                    title = "No Homework Assigned",
                    description = "Create homework with subject instructions, due dates, and document attachments.",
                    actionLabel = "Create Assignment",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { hw ->
                val (bg, fg) = statusColorsFor(hw.status)
                val classTotal = state.students.count { it.className == hw.className && it.status == "Active" }
                SaasCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(hw.title, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                if (hw.demoData) DemoBadge()
                            }
                            Text("${hw.className} • ${hw.subjectName} • Due ${hw.dueDate}", style = MaterialTheme.typography.bodySmall, color = IceBluePrimary)
                            Text("Teacher: ${hw.teacherName.ifBlank { "Admin" }} • Completed: ${hw.completedStudentIds.size}/$classTotal", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                            if (hw.instructions.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(hw.instructions, style = MaterialTheme.typography.bodySmall, color = CharcoalInk)
                            }
                            if (hw.attachmentName.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Attachment: ${hw.attachmentName}", style = MaterialTheme.typography.labelSmall, color = IceBlueDeep)
                            }
                        }
                        StatusPill(hw.status, containerColor = bg, contentColor = fg)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hw.status != "Completed") {
                            OutlinedButton(
                                onClick = { viewModel.saveHomework(hw.copy(status = "Completed")) },
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("Mark Completed") }
                        }
                        TextButton(onClick = { viewModel.deleteHomework(hw.id) }) { Text("Delete", color = RoseText) }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        HomeworkFormDialog(
            state = state,
            onDismiss = { showCreateDialog = false },
            onSave = { viewModel.saveHomework(it); showCreateDialog = false }
        )
    }
}

@Composable
private fun CreateExamDialog(
    state: InstituteUiState,
    onDismiss: () -> Unit,
    onSave: (ExamRecord) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var examType by remember { mutableStateOf("Unit Test") }
    var className by remember { mutableStateOf(state.classes.firstOrNull()?.name ?: "Class 10th") }
    var startDate by remember { mutableStateOf(InstituteAnalytics.todayIso()) }
    var endDate by remember { mutableStateOf(InstituteAnalytics.todayIso()) }
    var subjectsText by remember { mutableStateOf("Mathematics, Science") }
    var maxMarks by remember { mutableStateOf("100") }
    var passPct by remember { mutableStateOf("35") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Create Examination") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormInputField("Examination Title *", title, { title = it }, placeholder = "Monthly Test - December")
                DropdownField("Exam Type", examType, ExamRecord.EXAM_TYPES, { examType = it })
                DropdownField("Class", className, STANDARD_CLASSES, { className = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Start Date", startDate, { startDate = it }, modifier = Modifier.weight(1f))
                    FormInputField("End Date", endDate, { endDate = it }, modifier = Modifier.weight(1f))
                }
                FormInputField("Subjects (comma separated)", subjectsText, { subjectsText = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Max Marks/Subject", maxMarks, { maxMarks = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                    FormInputField("Pass %", passPct, { passPct = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    val subjects = subjectsText.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("General") }
                    onSave(
                        ExamRecord(
                            title = title.trim(),
                            examType = examType,
                            className = className,
                            academicSession = state.settings.activeSession,
                            startDate = startDate.trim(),
                            endDate = endDate.trim(),
                            subjects = subjects,
                            maxMarksPerSubject = (maxMarks.toLongOrNull() ?: 100L).coerceIn(1L, 1000L),
                            passPercent = (passPct.toLongOrNull() ?: 35L).coerceIn(1L, 100L)
                        )
                    )
                }
            ) { Text("Create Exam") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EnterMarksDialog(
    exam: ExamRecord,
    students: List<StudentRecord>,
    existingMarks: List<ExamMarkRecord>,
    onDismiss: () -> Unit,
    onSave: (ExamMarkRecord) -> Unit
) {
    var selectedStudent by remember { mutableStateOf(students.firstOrNull()) }
    val existing = existingMarks.firstOrNull { it.studentId == selectedStudent?.id }
    val marksDraft = remember(selectedStudent?.id, existing?.id) {
        mutableStateMapOf<String, String>().apply {
            exam.subjects.forEach { s ->
                put(s, (existing?.subjectMarks?.get(s) ?: 0L).toString())
            }
        }
    }
    var absentFlag by remember(selectedStudent?.id, existing?.id) { mutableStateOf(existing?.absentFlag ?: false) }
    var remarks by remember(selectedStudent?.id, existing?.id) { mutableStateOf(existing?.remarks ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Enter Marks — ${exam.title}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (students.isEmpty()) {
                    Text("No active students enrolled in ${exam.className}.", color = RoseText)
                } else {
                    DropdownField(
                        label = "Student",
                        selected = selectedStudent?.let { "${it.fullName} (${it.studentCode})" } ?: "",
                        options = students.map { "${it.fullName} (${it.studentCode})" },
                        onSelect = { label ->
                            selectedStudent = students.firstOrNull { "${it.fullName} (${it.studentCode})" == label }
                        }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = absentFlag, onCheckedChange = { absentFlag = it })
                        Text("Student was absent for this exam", style = MaterialTheme.typography.bodySmall)
                    }
                    if (!absentFlag) {
                        exam.subjects.forEach { subj ->
                            FormInputField(
                                label = "$subj (Max ${exam.maxMarksPerSubject})",
                                value = marksDraft[subj] ?: "0",
                                onValueChange = { marksDraft[subj] = it },
                                keyboardType = KeyboardType.Number
                            )
                        }
                    }
                    FormInputField("Remarks", remarks, { remarks = it }, placeholder = "Good progress")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedStudent != null,
                onClick = {
                    val st = selectedStudent ?: return@Button
                    val parsed = exam.subjects.associateWith { s ->
                        (marksDraft[s]?.toLongOrNull() ?: 0L).coerceIn(0L, exam.maxMarksPerSubject)
                    }
                    onSave(
                        (existing ?: ExamMarkRecord()).copy(
                            examId = exam.id,
                            examTitle = exam.title,
                            studentId = st.id,
                            studentName = st.fullName,
                            studentCode = st.studentCode,
                            className = exam.className,
                            subjectMarks = if (absentFlag) emptyMap() else parsed,
                            maxMarksPerSubject = exam.maxMarksPerSubject,
                            absentFlag = absentFlag,
                            remarks = remarks.trim()
                        )
                    )
                }
            ) { Text("Save Marks") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun HomeworkFormDialog(
    state: InstituteUiState,
    onDismiss: () -> Unit,
    onSave: (HomeworkRecord) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var className by remember { mutableStateOf(state.classes.firstOrNull()?.name ?: "Class 10th") }
    var subjectName by remember { mutableStateOf("Mathematics") }
    var teacherName by remember { mutableStateOf(state.teachers.firstOrNull()?.fullName ?: "") }
    var dueDate by remember { mutableStateOf(InstituteAnalytics.todayIso()) }
    var instructions by remember { mutableStateOf("") }
    var attachmentName by remember { mutableStateOf("") }
    var attachmentUri by remember { mutableStateOf("") }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            attachmentUri = uri.toString()
            attachmentName = uri.lastPathSegment?.substringAfterLast("/") ?: "attachment.pdf"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Create Homework / Assignment") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormInputField("Title *", title, { title = it })
                DropdownField("Class", className, STANDARD_CLASSES, { className = it })
                FormInputField("Subject *", subjectName, { subjectName = it })
                if (state.teachers.isNotEmpty()) {
                    DropdownField("Assigned By", teacherName, state.teachers.map { it.fullName }, { teacherName = it })
                } else {
                    FormInputField("Assigned By", teacherName, { teacherName = it })
                }
                FormInputField("Submission Deadline (YYYY-MM-DD)", dueDate, { dueDate = it })
                FormInputField("Instructions", instructions, { instructions = it }, singleLine = false, minLines = 3)
                OutlinedButton(onClick = { docPicker.launch(arrayOf("application/pdf", "image/*")) }) {
                    Icon(Icons.Outlined.AttachFile, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (attachmentName.isBlank()) "Attach Worksheet / PDF" else attachmentName)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && subjectName.isNotBlank(),
                onClick = {
                    onSave(
                        HomeworkRecord(
                            title = title.trim(),
                            className = className,
                            subjectName = subjectName.trim(),
                            teacherName = teacherName.trim(),
                            assignedDate = InstituteAnalytics.todayIso(),
                            dueDate = dueDate.trim(),
                            instructions = instructions.trim(),
                            attachmentName = attachmentName,
                            attachmentUri = attachmentUri,
                            status = "Open"
                        )
                    )
                }
            ) { Text("Assign") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
