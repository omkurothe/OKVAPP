package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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

@Composable
fun StudentsScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var selectedClass by remember { mutableStateOf("All") }
    var selectedBatch by remember { mutableStateOf("All") }
    var selectedStatus by remember { mutableStateOf("All") }
    var visibleLimit by remember { mutableIntStateOf(15) }

    var editingStudent by remember { mutableStateOf<StudentRecord?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var viewingStudent by remember { mutableStateOf<StudentRecord?>(null) }
    var deletingStudent by remember { mutableStateOf<StudentRecord?>(null) }

    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val imported = DocumentExportEngine.parseStudentsCsv(text, state.settings.activeSession)
                viewModel.importStudentsBulk(imported)
            } catch (e: Exception) {
                viewModel.emitMessage("CSV import failed: ${e.localizedMessage}")
            }
        }
    }

    val classOptions = remember(state.classes, state.students) {
        listOf("All") + (state.classes.map { it.name } + state.students.map { it.className } + STANDARD_CLASSES).distinct()
    }
    val batchOptions = remember(state.classes, state.students) {
        listOf("All") + (state.classes.flatMap { it.batches } + state.students.map { it.batch } + listOf("Morning", "Afternoon", "Evening")).filter { it.isNotBlank() }.distinct()
    }

    val filtered = remember(state.students, search, selectedClass, selectedBatch, selectedStatus) {
        state.students.filter { st ->
            val q = search.trim().lowercase()
            val matchQ = q.isBlank() ||
                st.fullName.lowercase().contains(q) ||
                st.studentCode.lowercase().contains(q) ||
                st.phone.contains(q) ||
                st.fatherName.lowercase().contains(q)
            val matchC = selectedClass == "All" || st.className == selectedClass
            val matchB = selectedBatch == "All" || st.batch == selectedBatch
            val matchS = selectedStatus == "All" || st.status == selectedStatus
            matchQ && matchC && matchB && matchS
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("students_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Students Directory",
                subtitle = "${filtered.size} matching • ${state.students.size} total enrolled",
                actionLabel = "Add Student",
                actionIcon = Icons.Outlined.PersonAdd,
                actionTag = "add_student_button",
                onAction = {
                    editingStudent = null
                    showFormDialog = true
                }
            )
        }

        // Toolbar: Search + CSV Import / Export
        item {
            SaasCard(contentPadding = PaddingValues(12.dp)) {
                SearchField(
                    value = search,
                    onValueChange = { search = it; visibleLimit = 15 },
                    placeholder = "Search by student name, ID, phone, or father's name..."
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DropdownField(
                        label = "Class",
                        selected = selectedClass,
                        options = classOptions,
                        onSelect = { selectedClass = it },
                        modifier = Modifier.weight(1f)
                    )
                    DropdownField(
                        label = "Batch",
                        selected = selectedBatch,
                        options = batchOptions,
                        onSelect = { selectedBatch = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("All") + StudentRecord.STUDENT_STATUSES) { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = status },
                            label = { Text(status) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain")) },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Outlined.UploadFile, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import CSV")
                    }
                    OutlinedButton(
                        onClick = {
                            val headers = listOf("Student ID", "Full Name", "Class", "Section", "Batch", "Phone", "Father Name", "Guardian Phone", "Admission Date", "Status")
                            val rows = filtered.map { listOf(it.studentCode, it.fullName, it.className, it.section, it.batch, it.phone, it.fatherName, it.guardianPhone, it.admissionDate, it.status) }
                            val file = DocumentExportEngine.writeCsvFile(context, "OKVision_Students.csv", headers, rows)
                            DocumentExportEngine.shareFile(context, file, "text/csv", "Export Students CSV")
                        },
                        enabled = filtered.isNotEmpty(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV")
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Groups,
                    title = "No Students Found",
                    description = "Add your first student or adjust the active search and class filters.",
                    actionLabel = "Add New Student",
                    onAction = { editingStudent = null; showFormDialog = true }
                )
            }
        } else {
            items(filtered.take(visibleLimit), key = { it.id }) { student ->
                val (bg, fg) = statusColorsFor(student.status)
                val attPct = InstituteAnalytics.studentAttendancePercent(student.id, state.attendance)
                SaasCard(onClick = { viewingStudent = student }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StudentAvatar(student.fullName, student.photoUri)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(student.fullName, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                if (student.demoData) DemoBadge()
                            }
                            Text(
                                "${student.studentCode} • ${student.className} (${student.section} • ${student.batch})",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = IceBluePrimary
                            )
                            Text(
                                "Guardian: ${student.fatherName.ifBlank { "-" }} • ${student.guardianPhone.ifBlank { student.phone }} • Att: $attPct%",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            StatusPill(student.status, containerColor = bg, contentColor = fg)
                            Row {
                                IconButton(onClick = { editingStudent = student; showFormDialog = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit student", tint = SlateSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deletingStudent = student }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete student", tint = RoseText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            if (filtered.size > visibleLimit) {
                item {
                    OutlinedButton(
                        onClick = { visibleLimit += 15 },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Load More (${filtered.size - visibleLimit} remaining)")
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        StudentFormDialog(
            initial = editingStudent,
            state = state,
            onDismiss = { showFormDialog = false },
            onSave = { student, optPlan ->
                viewModel.saveStudent(student, optPlan)
                showFormDialog = false
            }
        )
    }

    viewingStudent?.let { st ->
        StudentProfileDialog(
            student = st,
            state = state,
            onEdit = {
                viewingStudent = null
                editingStudent = st
                showFormDialog = true
            },
            onArchive = {
                viewModel.saveStudent(st.copy(status = "Inactive"))
                viewingStudent = null
            },
            onPrintProfile = {
                val att = InstituteAnalytics.studentAttendancePercent(st.id, state.attendance)
                val pending = state.feePlans.filter { it.studentId == st.id }.sumOf { it.pendingAmount }
                val pdf = DocumentExportEngine.generateStudentProfilePdf(context, state.settings, st, att, pending)
                DocumentExportEngine.printPdfFile(context, pdf, "Profile_${st.studentCode}")
            },
            onGenerateIdCard = {
                val pdf = DocumentExportEngine.generateStudentIdCardPdf(context, state.settings, st)
                DocumentExportEngine.printPdfFile(context, pdf, "IDCard_${st.studentCode}")
            },
            onShareIdCard = {
                val pdf = DocumentExportEngine.generateStudentIdCardPdf(context, state.settings, st)
                DocumentExportEngine.shareFile(context, pdf, "application/pdf", "Student ID Card - ${st.fullName}")
            },
            onDismiss = { viewingStudent = null }
        )
    }

    deletingStudent?.let { st ->
        ConfirmActionDialog(
            title = "Delete Student Record?",
            message = "Are you sure you want to permanently remove ${st.fullName} (${st.studentCode})? Consider setting status to Inactive if you want to archive them instead.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deleteStudent(st.id)
                deletingStudent = null
            },
            onDismiss = { deletingStudent = null }
        )
    }
}

@Composable
fun AdmissionsScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    var showAdmitDialog by remember { mutableStateOf(false) }
    var sessionFilter by remember { mutableStateOf("All") }
    val sessions = remember(state.settings.sessions, state.students) {
        listOf("All") + (state.settings.sessions + state.students.map { it.academicSession }).filter { it.isNotBlank() }.distinct()
    }
    val admissions = remember(state.students, sessionFilter) {
        state.students
            .filter { sessionFilter == "All" || it.academicSession == sessionFilter }
            .sortedByDescending { it.admissionDate }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admissions_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Admissions & Intake",
                subtitle = "Register new students with automatic ID generation & optional fee plan setup",
                actionLabel = "New Admission",
                actionIcon = Icons.Outlined.PersonAddAlt1,
                actionTag = "new_admission_button",
                onAction = { showAdmitDialog = true }
            )
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiMetricCard(
                    title = "Total Admissions",
                    value = admissions.size.toString(),
                    subtitle = "Session: $sessionFilter",
                    icon = Icons.Outlined.AssignmentInd,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "This Month",
                    value = state.metrics.newAdmissionsThisMonth.toString(),
                    subtitle = "New enrollments",
                    icon = Icons.Outlined.TrendingUp,
                    accentColor = EmeraldText,
                    accentContainer = EmeraldBg,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sessions) { sess ->
                    FilterChip(
                        selected = sessionFilter == sess,
                        onClick = { sessionFilter = sess },
                        label = { Text(sess) }
                    )
                }
            }
        }

        if (admissions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.HowToReg,
                    title = "No Admissions Recorded",
                    description = "Start admitting students for ${state.settings.activeSession} with automatic OK Vision Student IDs.",
                    actionLabel = "Admit First Student",
                    onAction = { showAdmitDialog = true }
                )
            }
        } else {
            items(admissions, key = { it.id }) { st ->
                val (bg, fg) = statusColorsFor(st.status)
                SaasCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(st.fullName, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                if (st.demoData) DemoBadge()
                            }
                            Text("${st.studentCode} • Admitted ${st.admissionDate} • Session ${st.academicSession}", style = MaterialTheme.typography.bodySmall, color = IceBluePrimary)
                            Text("${st.className} (Sec ${st.section}, ${st.batch}) • Guardian: ${st.fatherName.ifBlank { "-" }} (${st.guardianPhone})", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                            if (st.admissionHistory.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text("Latest History: ${st.admissionHistory.last()}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                        }
                        StatusPill(st.status, containerColor = bg, contentColor = fg)
                    }
                }
            }
        }
    }

    if (showAdmitDialog) {
        StudentFormDialog(
            initial = null,
            state = state,
            showFeeSetupByDefault = true,
            onDismiss = { showAdmitDialog = false },
            onSave = { st, plan ->
                viewModel.saveStudent(st, plan)
                showAdmitDialog = false
            }
        )
    }
}

@Composable
fun StudentAvatar(name: String, photoUri: String, sizeDp: Int = 44) {
    if (photoUri.isNotBlank()) {
        AsyncImage(
            model = photoUri,
            contentDescription = "$name photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(sizeDp.dp).clip(CircleShape)
        )
    } else {
        val initials = name.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("").ifBlank { "ST" }
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(IceBlueContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(initials, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = IceBluePrimary)
        }
    }
}

@Composable
private fun StudentFormDialog(
    initial: StudentRecord?,
    state: InstituteUiState,
    showFeeSetupByDefault: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (StudentRecord, StudentFeePlan?) -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var dob by remember { mutableStateOf(initial?.dob ?: "") }
    var gender by remember { mutableStateOf(initial?.gender ?: "Male") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var photoUri by remember { mutableStateOf(initial?.photoUri ?: "") }
    var fatherName by remember { mutableStateOf(initial?.fatherName ?: "") }
    var motherName by remember { mutableStateOf(initial?.motherName ?: "") }
    var guardianPhone by remember { mutableStateOf(initial?.guardianPhone ?: "") }
    var emergencyContact by remember { mutableStateOf(initial?.emergencyContact ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var className by remember { mutableStateOf(initial?.className ?: (state.classes.firstOrNull()?.name ?: "Class 10th")) }
    var section by remember { mutableStateOf(initial?.section ?: "A") }
    var batch by remember { mutableStateOf(initial?.batch ?: "Morning") }
    var admissionDate by remember { mutableStateOf(initial?.admissionDate ?: InstituteAnalytics.todayIso()) }
    var academicSession by remember { mutableStateOf(initial?.academicSession ?: state.settings.activeSession) }
    var subjectsText by remember { mutableStateOf(initial?.subjects?.joinToString(", ") ?: "") }
    var assignedTeacher by remember { mutableStateOf(initial?.assignedTeacher ?: (state.teachers.firstOrNull()?.fullName ?: "")) }
    var status by remember { mutableStateOf(initial?.status ?: "Active") }

    // Optional initial fee plan during admission
    var createInitialFeePlan by remember { mutableStateOf(initial == null && showFeeSetupByDefault) }
    val matchedStructure = state.feeStructures.firstOrNull { it.className == className }
    var feeTuition by remember(className) { mutableStateOf((matchedStructure?.tuitionFee ?: 2000L).toString()) }
    var feeAdmission by remember(className) { mutableStateOf((matchedStructure?.admissionFee ?: 1000L).toString()) }
    var feeDiscount by remember { mutableStateOf("0") }
    var feeDueDate by remember { mutableStateOf(InstituteAnalytics.todayIso()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(if (initial == null) "Admit New Student" else "Edit Student Profile", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StudentAvatar(fullName.ifBlank { "New" }, photoUri, sizeDp = 52)
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoUri.isBlank()) "Pick Student Photo" else "Change Photo")
                    }
                }
                FormInputField("Full Name *", fullName, { fullName = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Date of Birth", dob, { dob = it }, placeholder = "YYYY-MM-DD", modifier = Modifier.weight(1f))
                    DropdownField("Gender", gender, listOf("Male", "Female", "Other"), { gender = it }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Student Phone", phone, { phone = it }, keyboardType = KeyboardType.Phone, modifier = Modifier.weight(1f))
                    FormInputField("Email", email, { email = it }, keyboardType = KeyboardType.Email, modifier = Modifier.weight(1f))
                }
                FormInputField("Father's Name", fatherName, { fatherName = it })
                FormInputField("Mother's Name", motherName, { motherName = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Guardian Phone", guardianPhone, { guardianPhone = it }, keyboardType = KeyboardType.Phone, modifier = Modifier.weight(1f))
                    FormInputField("Emergency Contact", emergencyContact, { emergencyContact = it }, keyboardType = KeyboardType.Phone, modifier = Modifier.weight(1f))
                }
                FormInputField("Address", address, { address = it }, singleLine = false, minLines = 2)
                DropdownField("Class (1st to 12th)", className, STANDARD_CLASSES, { className = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Section", section, { section = it }, modifier = Modifier.weight(1f))
                    FormInputField("Batch", batch, { batch = it }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Admission Date", admissionDate, { admissionDate = it }, placeholder = "YYYY-MM-DD", modifier = Modifier.weight(1f))
                    FormInputField("Session", academicSession, { academicSession = it }, modifier = Modifier.weight(1f))
                }
                FormInputField("Enrolled Subjects (comma separated)", subjectsText, { subjectsText = it }, placeholder = "Mathematics, Science")
                val teacherOptions = (listOf("") + state.teachers.map { it.fullName }).distinct()
                if (teacherOptions.size > 1) {
                    DropdownField("Assigned Teacher", assignedTeacher, teacherOptions, { assignedTeacher = it })
                } else {
                    FormInputField("Assigned Teacher", assignedTeacher, { assignedTeacher = it })
                }
                DropdownField("Admission Status", status, StudentRecord.STUDENT_STATUSES, { status = it })

                if (initial == null) {
                    HorizontalDivider(color = SurfaceMist)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = createInitialFeePlan, onCheckedChange = { createInitialFeePlan = it })
                        Text("Create initial fee plan on admission", style = MaterialTheme.typography.bodySmall)
                    }
                    if (createInitialFeePlan) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FormInputField("Tuition (₹)", feeTuition, { feeTuition = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                            FormInputField("Admission (₹)", feeAdmission, { feeAdmission = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FormInputField("Discount (₹)", feeDiscount, { feeDiscount = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                            FormInputField("Due Date", feeDueDate, { feeDueDate = it }, modifier = Modifier.weight(1f))
                        }
                    }
                }

                if (!validationError.isNullOrBlank()) {
                    Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = RoseText)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (fullName.trim().isEmpty()) {
                    validationError = "Student full name is required."
                    return@Button
                }
                val subjects = subjectsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                val rec = (initial ?: StudentRecord()).copy(
                    fullName = fullName.trim(),
                    dob = dob.trim(),
                    gender = gender,
                    phone = phone.trim(),
                    email = email.trim(),
                    photoUri = photoUri,
                    fatherName = fatherName.trim(),
                    motherName = motherName.trim(),
                    guardianPhone = guardianPhone.trim().ifBlank { phone.trim() },
                    emergencyContact = emergencyContact.trim(),
                    address = address.trim(),
                    className = className,
                    section = section.trim().ifBlank { "A" },
                    batch = batch.trim().ifBlank { "Morning" },
                    admissionDate = admissionDate.trim().ifBlank { InstituteAnalytics.todayIso() },
                    academicSession = academicSession.trim().ifBlank { state.settings.activeSession },
                    subjects = subjects,
                    assignedTeacher = assignedTeacher.trim(),
                    status = status
                )
                val optPlan = if (initial == null && createInitialFeePlan) {
                    val base = feeTuition.toLongOrNull() ?: 0L
                    val adm = feeAdmission.toLongOrNull() ?: 0L
                    val disc = feeDiscount.toLongOrNull() ?: 0L
                    val total = (base + adm - disc).coerceAtLeast(0L)
                    StudentFeePlan(
                        planTitle = "Admission & Tuition Plan",
                        frequency = matchedStructure?.frequency ?: "Monthly",
                        baseAmount = base,
                        admissionFee = adm,
                        discountAmount = disc,
                        totalPayable = total,
                        paidAmount = 0L,
                        dueDate = feeDueDate.trim().ifBlank { InstituteAnalytics.todayIso() }
                    )
                } else null
                onSave(rec, optPlan)
            }) {
                Text(if (initial == null) "Admit Student" else "Save Changes")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun StudentProfileDialog(
    student: StudentRecord,
    state: InstituteUiState,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onPrintProfile: () -> Unit,
    onGenerateIdCard: () -> Unit,
    onShareIdCard: () -> Unit,
    onDismiss: () -> Unit
) {
    val attPct = InstituteAnalytics.studentAttendancePercent(student.id, state.attendance)
    val pending = state.feePlans.filter { it.studentId == student.id }.sumOf { it.pendingAmount }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StudentAvatar(student.fullName, student.photoUri, sizeDp = 48)
                Column {
                    Text(student.fullName, style = MaterialTheme.typography.titleLarge, color = CharcoalInk)
                    Text("${student.studentCode} • ${student.className} (${student.batch})", style = MaterialTheme.typography.bodySmall, color = IceBluePrimary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProfileRow("Status & Session", "${student.status} • ${student.academicSession}")
                ProfileRow("DOB & Gender", "${student.dob.ifBlank { "-" }} • ${student.gender}")
                ProfileRow("Contact", "${student.phone.ifBlank { "-" }} • ${student.email.ifBlank { "-" }}")
                ProfileRow("Parents", "Father: ${student.fatherName.ifBlank { "-" }} | Mother: ${student.motherName.ifBlank { "-" }}")
                ProfileRow("Guardian / Emergency", "${student.guardianPhone.ifBlank { "-" }} / ${student.emergencyContact.ifBlank { "-" }}")
                ProfileRow("Address", student.address.ifBlank { "-" })
                ProfileRow("Subjects", student.subjects.joinToString(", ").ifBlank { "-" })
                ProfileRow("Assigned Teacher", student.assignedTeacher.ifBlank { "-" })
                ProfileRow("Attendance & Dues", "$attPct% attendance • Pending ${InstituteAnalytics.formatInr(pending, state.settings.currencySymbol)}")

                if (student.admissionHistory.isNotEmpty()) {
                    HorizontalDivider(color = SurfaceMist)
                    Text("Admission History", style = MaterialTheme.typography.titleSmall, color = CharcoalInk)
                    student.admissionHistory.forEach { h ->
                        Text("• $h", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                    }
                }

                HorizontalDivider(color = SurfaceMist)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onPrintProfile, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Print, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print Profile", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(onClick = onGenerateIdCard, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Badge, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ID Card PDF", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onShareIdCard, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Share, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share ID", style = MaterialTheme.typography.labelMedium)
                    }
                    if (student.status == "Active") {
                        OutlinedButton(onClick = onArchive, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Archive, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Archive", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onEdit) { Text("Edit Profile") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = CharcoalInk)
    }
}
