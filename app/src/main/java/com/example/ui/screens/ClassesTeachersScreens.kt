package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.domain.InstituteAnalytics
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.InstituteUiState
import com.example.viewmodel.InstituteViewModel

@Composable
fun ClassesSubjectsScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showClassDialog by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<SchoolClass?>(null) }
    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectRecord?>(null) }
    var showPromoteDialog by remember { mutableStateOf(false) }
    var viewingClassStudents by remember { mutableStateOf<String?>(null) }
    var deletingClass by remember { mutableStateOf<SchoolClass?>(null) }
    var deletingSubject by remember { mutableStateOf<SubjectRecord?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("classes_subjects_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Classes & Academics",
                subtitle = "Manage Classes 1st–12th, sections, batches, subjects & promotions",
                actionLabel = if (selectedTab == 0) "Add Class" else "Add Subject",
                onAction = {
                    if (selectedTab == 0) {
                        editingClass = null; showClassDialog = true
                    } else {
                        editingSubject = null; showSubjectDialog = true
                    }
                }
            )
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedTab == 0, onClick = { selectedTab = 0 }, label = { Text("Classes (${state.classes.size})") })
                    FilterChip(selected = selectedTab == 1, onClick = { selectedTab = 1 }, label = { Text("Subjects (${state.subjects.size})") })
                }
                OutlinedButton(onClick = { showPromoteDialog = true }, shape = RoundedCornerShape(8.dp)) {
                    Icon(Icons.Outlined.Upgrade, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Promote Class")
                }
            }
        }

        if (selectedTab == 0) {
            if (state.classes.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Class,
                        title = "No Classes Configured",
                        description = "Create classes from 1st to 12th with sections, batches, and classrooms.",
                        actionLabel = "Add First Class",
                        onAction = { editingClass = null; showClassDialog = true }
                    )
                }
            } else {
                items(state.classes, key = { it.id }) { cls ->
                    val studentCount = state.students.count { it.className == cls.name && it.status == "Active" }
                    val subCount = state.subjects.count { it.className == cls.name }
                    SaasCard(onClick = { viewingClassStudents = cls.name }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(cls.name, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                    if (cls.demoData) DemoBadge()
                                }
                                Text(
                                    "Sections: ${cls.sections.joinToString(", ").ifBlank { "A" }} • Batches: ${cls.batches.joinToString(", ").ifBlank { "Standard" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateSecondary
                                )
                                Text(
                                    "Room: ${cls.classroom.ifBlank { "-" }} • Class Teacher: ${cls.classTeacherName.ifBlank { "Unassigned" }} • Session ${cls.academicSession}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatusPill("$studentCount Active Students")
                                    StatusPill("$subCount Subjects", containerColor = SurfaceMist, contentColor = SlateSecondary)
                                }
                            }
                            Row {
                                IconButton(onClick = { editingClass = cls; showClassDialog = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit class", tint = SlateSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deletingClass = cls }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete class", tint = RoseText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (state.subjects.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.MenuBook,
                        title = "No Subjects Added",
                        description = "Assign subjects to each class and link responsible faculty members.",
                        actionLabel = "Add Subject",
                        onAction = { editingSubject = null; showSubjectDialog = true }
                    )
                }
            } else {
                items(state.subjects, key = { it.id }) { sub ->
                    SaasCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${sub.name} ${if (sub.code.isNotBlank()) "(${sub.code})" else ""}", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                Text("${sub.className} • Teacher: ${sub.teacherName.ifBlank { "Unassigned" }} • Max Marks: ${sub.maxMarks}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                            }
                            Row {
                                IconButton(onClick = { editingSubject = sub; showSubjectDialog = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit subject", tint = SlateSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deletingSubject = sub }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete subject", tint = RoseText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClassDialog) {
        ClassFormDialog(
            initial = editingClass,
            state = state,
            onDismiss = { showClassDialog = false },
            onSave = { viewModel.saveClass(it); showClassDialog = false }
        )
    }

    if (showSubjectDialog) {
        SubjectFormDialog(
            initial = editingSubject,
            state = state,
            onDismiss = { showSubjectDialog = false },
            onSave = { viewModel.saveSubject(it); showSubjectDialog = false }
        )
    }

    if (showPromoteDialog) {
        ClassPromotionDialog(
            state = state,
            onDismiss = { showPromoteDialog = false },
            onPromote = { from, to, sess ->
                viewModel.promoteClass(from, to, sess)
                showPromoteDialog = false
            }
        )
    }

    viewingClassStudents?.let { clsName ->
        val classStudents = state.students.filter { it.className == clsName }
        AlertDialog(
            onDismissRequest = { viewingClassStudents = null },
            containerColor = PureWhite,
            title = { Text("$clsName — Student List (${classStudents.size})") },
            text = {
                if (classStudents.isEmpty()) {
                    Text("No students enrolled in $clsName yet.", color = SlateSecondary)
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        classStudents.forEach { st ->
                            Text("${st.studentCode} • ${st.fullName} (${st.section} / ${st.batch}) — ${st.status}", style = MaterialTheme.typography.bodySmall, color = CharcoalInk)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewingClassStudents = null }) { Text("Close") } }
        )
    }

    deletingClass?.let { cls ->
        ConfirmActionDialog(
            title = "Delete ${cls.name}?",
            message = "Remove this class record? Existing student records will keep their class label.",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteClass(cls.id); deletingClass = null },
            onDismiss = { deletingClass = null }
        )
    }

    deletingSubject?.let { sub ->
        ConfirmActionDialog(
            title = "Delete ${sub.name}?",
            message = "Remove subject ${sub.name} from ${sub.className}?",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteSubject(sub.id); deletingSubject = null },
            onDismiss = { deletingSubject = null }
        )
    }
}

@Composable
fun TeachersStaffScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var editingTeacher by remember { mutableStateOf<TeacherRecord?>(null) }
    var showTeacherDialog by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var deletingTeacher by remember { mutableStateOf<TeacherRecord?>(null) }

    val filteredTeachers = remember(state.teachers, search) {
        val q = search.trim().lowercase()
        state.teachers.filter {
            q.isBlank() || it.fullName.lowercase().contains(q) || it.specialization.lowercase().contains(q) || it.employeeCode.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("teachers_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Teachers & Staff",
                subtitle = "${state.teachers.size} staff members • Monthly Payroll: ${InstituteAnalytics.formatInr(state.teachers.filter { it.status == "Active" }.sumOf { it.monthlySalary }, state.settings.currencySymbol)}",
                actionLabel = if (selectedTab == 0) "Add Teacher" else "Log Leave",
                onAction = {
                    if (selectedTab == 0) {
                        editingTeacher = null; showTeacherDialog = true
                    } else {
                        showLeaveDialog = true
                    }
                }
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selectedTab == 0, onClick = { selectedTab = 0 }, label = { Text("Directory (${state.teachers.size})") })
                FilterChip(selected = selectedTab == 1, onClick = { selectedTab = 1 }, label = { Text("Leaves (${state.staffLeaves.size})") })
            }
        }

        if (selectedTab == 0) {
            item {
                SearchField(value = search, onValueChange = { search = it }, placeholder = "Search teachers by name, code, or subject...")
            }
            if (filteredTeachers.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.School,
                        title = "No Teachers Added",
                        description = "Add faculty members with qualifications, subjects, monthly salary, and future staff role assignment.",
                        actionLabel = "Add Teacher",
                        onAction = { editingTeacher = null; showTeacherDialog = true }
                    )
                }
            } else {
                items(filteredTeachers, key = { it.id }) { t ->
                    val (bg, fg) = statusColorsFor(t.status)
                    val tLectures = state.timetable.count { it.teacherName.equals(t.fullName, ignoreCase = true) && it.status != "Cancelled" }
                    SaasCard {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            StudentAvatar(t.fullName, t.photoUri)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(t.fullName, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                    if (t.demoData) DemoBadge()
                                }
                                Text("${t.employeeCode} • ${t.qualification.ifBlank { "Faculty" }} (${t.specialization.ifBlank { "General" }})", style = MaterialTheme.typography.bodySmall, color = IceBluePrimary)
                                Text("Subjects: ${t.assignedSubjects.joinToString(", ").ifBlank { "-" }} • Classes: ${t.assignedClasses.joinToString(", ").ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                Text(
                                    "Salary: ${InstituteAnalytics.formatInr(t.monthlySalary, state.settings.currencySymbol)}/mo • Joined ${t.joiningDate} • $tLectures lectures/wk • Role: ${t.roleName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMuted
                                )
                                if (t.performanceNotes.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("Notes: ${t.performanceNotes}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                StatusPill(t.status, containerColor = bg, contentColor = fg)
                                Row {
                                    IconButton(onClick = { editingTeacher = t; showTeacherDialog = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit teacher", tint = SlateSecondary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { deletingTeacher = t }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete teacher", tint = RoseText, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (state.staffLeaves.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.EventBusy,
                        title = "No Staff Leave Records",
                        description = "Record and approve teacher or staff leave requests here.",
                        actionLabel = "Record Leave",
                        onAction = { showLeaveDialog = true }
                    )
                }
            } else {
                items(state.staffLeaves, key = { it.id }) { lv ->
                    val (bg, fg) = statusColorsFor(lv.status)
                    SaasCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(lv.teacherName, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                Text("${lv.fromDate} to ${lv.toDate} • ${lv.reason.ifBlank { "No reason specified" }}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                StatusPill(lv.status, containerColor = bg, contentColor = fg)
                                if (lv.status == "Pending") {
                                    Row {
                                        TextButton(onClick = { viewModel.saveStaffLeave(lv.copy(status = "Approved")) }) { Text("Approve", color = EmeraldText) }
                                        TextButton(onClick = { viewModel.saveStaffLeave(lv.copy(status = "Rejected")) }) { Text("Reject", color = RoseText) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTeacherDialog) {
        TeacherFormDialog(
            initial = editingTeacher,
            state = state,
            onDismiss = { showTeacherDialog = false },
            onSave = { viewModel.saveTeacher(it); showTeacherDialog = false }
        )
    }

    if (showLeaveDialog) {
        StaffLeaveDialog(
            teachers = state.teachers,
            onDismiss = { showLeaveDialog = false },
            onSave = { viewModel.saveStaffLeave(it); showLeaveDialog = false }
        )
    }

    deletingTeacher?.let { t ->
        ConfirmActionDialog(
            title = "Delete ${t.fullName}?",
            message = "Remove staff record ${t.employeeCode} permanently?",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteTeacher(t.id); deletingTeacher = null },
            onDismiss = { deletingTeacher = null }
        )
    }
}

@Composable
private fun ClassFormDialog(
    initial: SchoolClass?,
    state: InstituteUiState,
    onDismiss: () -> Unit,
    onSave: (SchoolClass) -> Unit
) {
    var className by remember { mutableStateOf(initial?.name ?: "Class 10th") }
    var sections by remember { mutableStateOf(initial?.sections?.joinToString(", ") ?: "A, B") }
    var batches by remember { mutableStateOf(initial?.batches?.joinToString(", ") ?: "Morning, Evening") }
    var classroom by remember { mutableStateOf(initial?.classroom ?: "") }
    var classTeacher by remember { mutableStateOf(initial?.classTeacherName ?: "") }
    var session by remember { mutableStateOf(initial?.academicSession ?: state.settings.activeSession) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(if (initial == null) "Add Class" else "Edit Class") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DropdownField("Class Name", className, STANDARD_CLASSES, { className = it })
                FormInputField("Sections (comma separated)", sections, { sections = it })
                FormInputField("Batches (comma separated)", batches, { batches = it })
                FormInputField("Classroom", classroom, { classroom = it }, placeholder = "Room 201")
                FormInputField("Class Teacher", classTeacher, { classTeacher = it })
                FormInputField("Academic Session", session, { session = it })
            }
        },
        confirmButton = {
            Button(onClick = {
                val grade = (STANDARD_CLASSES.indexOf(className) + 1).coerceIn(1, 12).toLong()
                onSave(
                    (initial ?: SchoolClass()).copy(
                        name = className,
                        gradeNumber = grade,
                        sections = sections.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("A") },
                        batches = batches.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("Morning") },
                        classroom = classroom.trim(),
                        classTeacherName = classTeacher.trim(),
                        academicSession = session.trim().ifBlank { state.settings.activeSession }
                    )
                )
            }) { Text("Save Class") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SubjectFormDialog(
    initial: SubjectRecord?,
    state: InstituteUiState,
    onDismiss: () -> Unit,
    onSave: (SubjectRecord) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var code by remember { mutableStateOf(initial?.code ?: "") }
    var className by remember { mutableStateOf(initial?.className ?: (state.classes.firstOrNull()?.name ?: "Class 10th")) }
    var teacherName by remember { mutableStateOf(initial?.teacherName ?: (state.teachers.firstOrNull()?.fullName ?: "")) }
    var maxMarks by remember { mutableStateOf((initial?.maxMarks ?: 100L).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(if (initial == null) "Add Subject" else "Edit Subject") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormInputField("Subject Name *", name, { name = it }, placeholder = "Mathematics")
                FormInputField("Subject Code", code, { code = it }, placeholder = "MTH-10")
                DropdownField("Class", className, STANDARD_CLASSES, { className = it })
                if (state.teachers.isNotEmpty()) {
                    DropdownField("Assigned Teacher", teacherName, listOf("") + state.teachers.map { it.fullName }, { teacherName = it })
                } else {
                    FormInputField("Assigned Teacher", teacherName, { teacherName = it })
                }
                FormInputField("Maximum Marks", maxMarks, { maxMarks = it }, keyboardType = KeyboardType.Number)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val tid = state.teachers.firstOrNull { it.fullName == teacherName }?.id ?: ""
                        onSave(
                            (initial ?: SubjectRecord()).copy(
                                name = name.trim(),
                                code = code.trim(),
                                className = className,
                                teacherId = tid,
                                teacherName = teacherName.trim(),
                                maxMarks = (maxMarks.toLongOrNull() ?: 100L).coerceIn(1L, 1000L)
                            )
                        )
                    }
                }
            ) { Text("Save Subject") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ClassPromotionDialog(
    state: InstituteUiState,
    onDismiss: () -> Unit,
    onPromote: (String, String, String) -> Unit
) {
    var fromClass by remember { mutableStateOf(state.classes.firstOrNull()?.name ?: "Class 9th") }
    var toClass by remember(fromClass) { mutableStateOf(InstituteAnalytics.nextClassName(fromClass)) }
    var nextSession by remember { mutableStateOf("2027-28") }
    val count = state.students.count { it.className == fromClass && it.status == "Active" }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Promote Class to Next Session") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DropdownField("Current Class", fromClass, STANDARD_CLASSES, { fromClass = it })
                DropdownField("Promote To", toClass, STANDARD_CLASSES + "Graduated", { toClass = it })
                FormInputField("Next Academic Session", nextSession, { nextSession = it })
                Text("$count active student(s) in $fromClass will be promoted to $toClass ($nextSession).", style = MaterialTheme.typography.bodySmall, color = IceBlueDeep)
            }
        },
        confirmButton = {
            Button(
                onClick = { onPromote(fromClass, toClass, nextSession.trim().ifBlank { "2027-28" }) },
                enabled = count > 0
            ) { Text("Promote ($count)") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun TeacherFormDialog(
    initial: TeacherRecord?,
    state: InstituteUiState,
    onDismiss: () -> Unit,
    onSave: (TeacherRecord) -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var photoUri by remember { mutableStateOf(initial?.photoUri ?: "") }
    var qualification by remember { mutableStateOf(initial?.qualification ?: "") }
    var specialization by remember { mutableStateOf(initial?.specialization ?: "") }
    var subjectsText by remember { mutableStateOf(initial?.assignedSubjects?.joinToString(", ") ?: "") }
    var classesText by remember { mutableStateOf(initial?.assignedClasses?.joinToString(", ") ?: "") }
    var joiningDate by remember { mutableStateOf(initial?.joiningDate ?: InstituteAnalytics.todayIso()) }
    var salary by remember { mutableStateOf((initial?.monthlySalary ?: 25000L).toString()) }
    var status by remember { mutableStateOf(initial?.status ?: "Active") }
    var roleName by remember { mutableStateOf(initial?.roleName ?: "Faculty") }
    var notes by remember { mutableStateOf(initial?.performanceNotes ?: "") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(if (initial == null) "Add Teacher / Staff" else "Edit Staff Profile") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudentAvatar(fullName.ifBlank { "T" }, photoUri, sizeDp = 48)
                    OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (photoUri.isBlank()) "Pick Photo" else "Change Photo")
                    }
                }
                FormInputField("Full Name *", fullName, { fullName = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Phone", phone, { phone = it }, keyboardType = KeyboardType.Phone, modifier = Modifier.weight(1f))
                    FormInputField("Email", email, { email = it }, keyboardType = KeyboardType.Email, modifier = Modifier.weight(1f))
                }
                FormInputField("Qualification", qualification, { qualification = it }, placeholder = "M.Sc., B.Ed.")
                FormInputField("Specialization", specialization, { specialization = it }, placeholder = "Physics & Mathematics")
                FormInputField("Assigned Subjects (comma separated)", subjectsText, { subjectsText = it })
                FormInputField("Assigned Classes (comma separated)", classesText, { classesText = it }, placeholder = "Class 10th, Class 12th")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Joining Date", joiningDate, { joiningDate = it }, modifier = Modifier.weight(1f))
                    FormInputField("Monthly Salary (₹)", salary, { salary = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                }
                val roles = (listOf("Faculty", "Senior Faculty", "Front Desk Coordinator", "Accountant") + state.staffRoles.map { it.roleName }).distinct()
                DropdownField("Future Staff Role", roleName, roles, { roleName = it })
                DropdownField("Employment Status", status, TeacherRecord.TEACHER_STATUSES, { status = it })
                FormInputField("Performance Notes", notes, { notes = it }, singleLine = false, minLines = 2)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (fullName.isNotBlank()) {
                    onSave(
                        (initial ?: TeacherRecord()).copy(
                            fullName = fullName.trim(),
                            phone = phone.trim(),
                            email = email.trim(),
                            photoUri = photoUri,
                            qualification = qualification.trim(),
                            specialization = specialization.trim(),
                            assignedSubjects = subjectsText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            assignedClasses = classesText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            joiningDate = joiningDate.trim().ifBlank { InstituteAnalytics.todayIso() },
                            monthlySalary = (salary.toLongOrNull() ?: 0L).coerceAtLeast(0L),
                            status = status,
                            roleName = roleName,
                            performanceNotes = notes.trim()
                        )
                    )
                }
            }) { Text("Save Staff") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun StaffLeaveDialog(
    teachers: List<TeacherRecord>,
    onDismiss: () -> Unit,
    onSave: (StaffLeaveRecord) -> Unit
) {
    var selectedTeacher by remember { mutableStateOf(teachers.firstOrNull()?.fullName ?: "") }
    var fromDate by remember { mutableStateOf(InstituteAnalytics.todayIso()) }
    var toDate by remember { mutableStateOf(InstituteAnalytics.todayIso()) }
    var reason by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Approved") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Record Staff Leave") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (teachers.isNotEmpty()) {
                    DropdownField("Teacher / Staff", selectedTeacher, teachers.map { it.fullName }, { selectedTeacher = it })
                } else {
                    FormInputField("Teacher / Staff Name *", selectedTeacher, { selectedTeacher = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("From Date", fromDate, { fromDate = it }, modifier = Modifier.weight(1f))
                    FormInputField("To Date", toDate, { toDate = it }, modifier = Modifier.weight(1f))
                }
                FormInputField("Reason", reason, { reason = it }, singleLine = false, minLines = 2)
                DropdownField("Status", status, listOf("Pending", "Approved", "Rejected"), { status = it })
            }
        },
        confirmButton = {
            Button(onClick = {
                if (selectedTeacher.isNotBlank()) {
                    val tId = teachers.firstOrNull { it.fullName == selectedTeacher }?.id ?: "manual_staff"
                    onSave(
                        StaffLeaveRecord(
                            teacherId = tId,
                            teacherName = selectedTeacher.trim(),
                            fromDate = fromDate.trim(),
                            toDate = toDate.trim(),
                            reason = reason.trim(),
                            status = status
                        )
                    )
                }
            }) { Text("Save Leave") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
