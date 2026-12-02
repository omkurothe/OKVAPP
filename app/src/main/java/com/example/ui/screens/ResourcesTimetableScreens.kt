package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.domain.InstituteAnalytics
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.InstituteUiState
import com.example.viewmodel.InstituteViewModel

@Composable
fun StudyMaterialsScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    var classFilter by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(state.studyMaterials, search, categoryFilter, classFilter) {
        val q = search.trim().lowercase()
        state.studyMaterials.filter { m ->
            (q.isBlank() || m.title.lowercase().contains(q) || m.subjectName.lowercase().contains(q)) &&
                (categoryFilter == "All" || m.category == categoryFilter) &&
                (classFilter == "All" || m.className == classFilter)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("study_materials_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Study Materials",
                subtitle = "PDF notes, worksheets, question papers & reference documents",
                actionLabel = "Add Material",
                actionIcon = Icons.Outlined.UploadFile,
                onAction = { showAddDialog = true }
            )
        }

        item {
            SaasCard(contentPadding = PaddingValues(12.dp)) {
                SearchField(value = search, onValueChange = { search = it }, placeholder = "Search notes, worksheets, subjects...")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("All") + StudyMaterialRecord.CATEGORIES) { cat ->
                        FilterChip(selected = categoryFilter == cat, onClick = { categoryFilter = cat }, label = { Text(cat) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                DropdownField("Filter by Class", classFilter, listOf("All") + STANDARD_CLASSES, { classFilter = it })
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Description,
                    title = "No Study Materials Found",
                    description = "Upload PDF notes, question papers, and worksheets organized by class and subject.",
                    actionLabel = "Add First Material",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { mat ->
                SaasCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(mat.title, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                if (mat.demoData) DemoBadge()
                            }
                            Text("${mat.className} • ${mat.subjectName} • Uploaded ${mat.uploadDate}", style = MaterialTheme.typography.bodySmall, color = IceBluePrimary)
                            if (mat.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(mat.description, style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                            }
                            if (mat.fileName.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("File: ${mat.fileName}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                        }
                        StatusPill(mat.category)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (mat.fileUri.isNotBlank()) {
                            OutlinedButton(onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(mat.fileUri)).apply {
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    viewModel.emitMessage("Unable to open attached file on this device")
                                }
                            }, shape = RoundedCornerShape(8.dp)) {
                                Icon(Icons.Outlined.OpenInNew, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Open Document")
                            }
                        }
                        TextButton(onClick = { viewModel.deleteStudyMaterial(mat.id) }) { Text("Delete", color = RoseText) }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        StudyMaterialDialog(
            onDismiss = { showAddDialog = false },
            onSave = { viewModel.saveStudyMaterial(it); showAddDialog = false }
        )
    }
}

@Composable
fun LibraryScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Books Inventory, 1 = Issue & Return Records
    var search by remember { mutableStateOf("") }
    var showAddBook by remember { mutableStateOf(false) }
    var issuingBook by remember { mutableStateOf<LibraryBookRecord?>(null) }
    val today = remember { InstituteAnalytics.todayIso() }

    val filteredBooks = remember(state.libraryBooks, search) {
        val q = search.trim().lowercase()
        state.libraryBooks.filter { q.isBlank() || it.title.lowercase().contains(q) || it.author.lowercase().contains(q) || it.isbn.contains(q) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("library_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Library Management",
                subtitle = "${state.libraryBooks.sumOf { it.totalCopies }} total books • ${state.libraryIssues.count { it.status == "Issued" }} currently issued",
                actionLabel = "Add Book",
                onAction = { showAddBook = true }
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Books (${state.libraryBooks.size})") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Issue / Return (${state.libraryIssues.size})") })
            }
        }

        if (tab == 0) {
            item { SearchField(value = search, onValueChange = { search = it }, placeholder = "Search title, author, or ISBN...") }
            if (filteredBooks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.LocalLibrary,
                        title = "No Books in Catalog",
                        description = "Catalog textbooks, reference guides, and practice papers to track availability and circulation.",
                        actionLabel = "Add First Book",
                        onAction = { showAddBook = true }
                    )
                }
            } else {
                items(filteredBooks, key = { it.id }) { book ->
                    val available = book.availableCopies > 0L
                    SaasCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(book.title, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                    if (book.demoData) DemoBadge()
                                }
                                Text("${book.author} • ${book.category} • ${book.className}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                Text("ISBN: ${book.isbn.ifBlank { "-" }} • Shelf: ${book.shelfLocation.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                            StatusPill(
                                text = "${book.availableCopies}/${book.totalCopies} Avail",
                                containerColor = if (available) EmeraldBg else RoseBg,
                                contentColor = if (available) EmeraldText else RoseText
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { issuingBook = book },
                                enabled = available,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text("Issue Book") }
                            TextButton(onClick = { viewModel.deleteLibraryBook(book.id) }) { Text("Delete", color = RoseText) }
                        }
                    }
                }
            }
        } else {
            if (state.libraryIssues.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.SwapHoriz,
                        title = "No Circulation Records",
                        description = "Issue a book from the catalog to track due dates and returns."
                    )
                }
            } else {
                items(state.libraryIssues, key = { it.id }) { issue ->
                    val overdue = issue.status == "Issued" && issue.dueDate.isNotBlank() && issue.dueDate < today
                    val displayStatus = if (overdue) "Overdue" else issue.status
                    val (bg, fg) = statusColorsFor(displayStatus)
                    SaasCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(issue.bookTitle, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                Text("Borrower: ${issue.borrowerName} (${issue.borrowerType})", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                Text("Issued ${issue.issueDate} • Due ${issue.dueDate}${if (issue.returnDate.isNotBlank()) " • Returned ${issue.returnDate}" else ""}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                StatusPill(displayStatus, containerColor = bg, contentColor = fg)
                                if (issue.status == "Issued") {
                                    TextButton(onClick = { viewModel.returnBook(issue) }) { Text("Mark Returned") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddBook) {
        AddBookDialog(
            onDismiss = { showAddBook = false },
            onSave = { viewModel.saveLibraryBook(it); showAddBook = false }
        )
    }

    issuingBook?.let { bk ->
        IssueBookDialog(
            book = bk,
            students = state.students,
            teachers = state.teachers,
            onDismiss = { issuingBook = null },
            onIssue = { type, id, name, due ->
                viewModel.issueBook(bk, type, id, name, due)
                issuingBook = null
            }
        )
    }
}

@Composable
fun TimetableCalendarScreen(
    state: InstituteUiState,
    viewModel: InstituteViewModel
) {
    var mainTab by remember { mutableIntStateOf(0) } // 0 = Weekly Timetable, 1 = Academic Calendar
    var calendarViewMode by remember { mutableIntStateOf(0) } // 0 = Calendar Grid, 1 = List View
    var selectedDay by remember { mutableStateOf(InstituteAnalytics.todayDayOfWeek()) }
    var filterMode by remember { mutableStateOf("All") } // All, Class, Teacher
    var selectedClass by remember { mutableStateOf("All") }
    var selectedTeacher by remember { mutableStateOf("All") }

    var showAddLecture by remember { mutableStateOf(false) }
    var showAddEvent by remember { mutableStateOf(false) }

    val filteredTimetable = remember(state.timetable, selectedDay, selectedClass, selectedTeacher) {
        state.timetable.filter {
            it.dayOfWeek == selectedDay &&
                (selectedClass == "All" || it.className == selectedClass) &&
                (selectedTeacher == "All" || it.teacherName == selectedTeacher)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("timetable_calendar_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Timetable & Calendar",
                subtitle = "Weekly class & teacher lecture schedules, holidays & exam calendar",
                actionLabel = if (mainTab == 0) "Add Lecture" else "Add Event",
                onAction = { if (mainTab == 0) showAddLecture = true else showAddEvent = true }
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mainTab == 0, onClick = { mainTab = 0 }, label = { Text("Weekly Timetable") })
                FilterChip(selected = mainTab == 1, onClick = { mainTab = 1 }, label = { Text("Academic Calendar (${state.calendarEvents.size})") })
            }
        }

        if (mainTab == 0) {
            item {
                SaasCard(contentPadding = PaddingValues(12.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TimetableEntryRecord.DAYS) { day ->
                            FilterChip(selected = selectedDay == day, onClick = { selectedDay = day }, label = { Text(day.take(3)) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DropdownField("Class Filter", selectedClass, listOf("All") + STANDARD_CLASSES, { selectedClass = it }, modifier = Modifier.weight(1f))
                        val teacherOpts = listOf("All") + state.teachers.map { it.fullName }.distinct()
                        DropdownField("Teacher Filter", selectedTeacher, teacherOpts, { selectedTeacher = it }, modifier = Modifier.weight(1f))
                    }
                }
            }

            if (filteredTimetable.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Schedule,
                        title = "No Lectures for $selectedDay",
                        description = "Add class lectures with assigned subjects, teachers, and classrooms.",
                        actionLabel = "Schedule Lecture",
                        onAction = { showAddLecture = true }
                    )
                }
            } else {
                items(filteredTimetable, key = { it.id }) { entry ->
                    val (bg, fg) = statusColorsFor(entry.status)
                    SaasCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text("${entry.startTime} – ${entry.endTime} • ${entry.subjectName}", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                Text("${entry.className} (${entry.batch}) • ${entry.teacherName.ifBlank { "Unassigned" }} • ${entry.classroom.ifBlank { "Room TBD" }}", style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                            }
                            StatusPill(entry.status, containerColor = bg, contentColor = fg)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (entry.status != "Cancelled") {
                                OutlinedButton(onClick = { viewModel.saveTimetableEntry(entry.copy(status = "Cancelled")) }, shape = RoundedCornerShape(8.dp)) {
                                    Text("Cancel Class", color = RoseText)
                                }
                            } else {
                                OutlinedButton(onClick = { viewModel.saveTimetableEntry(entry.copy(status = "Scheduled")) }, shape = RoundedCornerShape(8.dp)) {
                                    Text("Restore")
                                }
                            }
                            TextButton(onClick = { viewModel.deleteTimetableEntry(entry.id) }) { Text("Delete", color = RoseText) }
                        }
                    }
                }
            }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = calendarViewMode == 0, onClick = { calendarViewMode = 0 }, label = { Text("Calendar View") })
                    FilterChip(selected = calendarViewMode == 1, onClick = { calendarViewMode = 1 }, label = { Text("List View") })
                }
            }

            if (calendarViewMode == 0) {
                item {
                    val ym = InstituteAnalytics.currentYearMonth()
                    val eventDays = state.calendarEvents.filter { it.date.startsWith(ym) }.mapNotNull { it.date.takeLast(2).toIntOrNull() }.toSet()
                    SaasCard {
                        Text("Month Overview ($ym)", style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                        Spacer(Modifier.height(10.dp))
                        val days = (1..31).toList()
                        days.chunked(7).forEach { week ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                week.forEach { d ->
                                    val hasEvent = d in eventDays
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (hasEvent) IceBlueContainer else SurfaceMist),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = d.toString(),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (hasEvent) FontWeight.Bold else FontWeight.Normal),
                                            color = if (hasEvent) IceBluePrimary else CharcoalInk
                                        )
                                    }
                                }
                                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }

            if (state.calendarEvents.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Event,
                        title = "No Academic Calendar Events",
                        description = "Add holidays, examination dates, workshops, and schedule changes.",
                        actionLabel = "Add Calendar Event",
                        onAction = { showAddEvent = true }
                    )
                }
            } else {
                items(state.calendarEvents, key = { it.id }) { ev ->
                    SaasCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleMedium, color = CharcoalInk)
                                Text("${ev.date}${if (ev.endDate.isNotBlank() && ev.endDate != ev.date) " to ${ev.endDate}" else ""} • ${ev.className}", style = MaterialTheme.typography.bodySmall, color = IceBluePrimary)
                                if (ev.description.isNotBlank()) {
                                    Text(ev.description, style = MaterialTheme.typography.bodySmall, color = SlateSecondary)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                StatusPill(ev.eventType)
                                IconButton(onClick = { viewModel.deleteCalendarEvent(ev.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete event", tint = RoseText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddLecture) {
        AddTimetableDialog(
            state = state,
            defaultDay = selectedDay,
            onDismiss = { showAddLecture = false },
            onSave = { viewModel.saveTimetableEntry(it); showAddLecture = false }
        )
    }

    if (showAddEvent) {
        AddCalendarEventDialog(
            onDismiss = { showAddEvent = false },
            onSave = { viewModel.saveCalendarEvent(it); showAddEvent = false }
        )
    }
}

@Composable
private fun StudyMaterialDialog(onDismiss: () -> Unit, onSave: (StudyMaterialRecord) -> Unit) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Notes") }
    var className by remember { mutableStateOf("Class 10th") }
    var subjectName by remember { mutableStateOf("Mathematics") }
    var description by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var fileUri by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            fileUri = uri.toString()
            fileName = uri.lastPathSegment?.substringAfterLast("/") ?: "study_note.pdf"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Upload Study Material") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormInputField("Title *", title, { title = it })
                DropdownField("Category", category, StudyMaterialRecord.CATEGORIES, { category = it })
                DropdownField("Class", className, STANDARD_CLASSES, { className = it })
                FormInputField("Subject *", subjectName, { subjectName = it })
                FormInputField("Description", description, { description = it }, singleLine = false, minLines = 2)
                OutlinedButton(onClick = { picker.launch(arrayOf("application/pdf", "image/*", "*/*")) }) {
                    Icon(Icons.Outlined.UploadFile, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (fileName.isBlank()) "Select PDF / Document" else fileName)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && subjectName.isNotBlank(),
                onClick = {
                    onSave(
                        StudyMaterialRecord(
                            title = title.trim(),
                            category = category,
                            className = className,
                            subjectName = subjectName.trim(),
                            description = description.trim(),
                            fileName = fileName,
                            fileUri = fileUri,
                            uploadDate = InstituteAnalytics.todayIso()
                        )
                    )
                }
            ) { Text("Save Material") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddBookDialog(onDismiss: () -> Unit, onSave: (LibraryBookRecord) -> Unit) {
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var isbn by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Textbook") }
    var className by remember { mutableStateOf("Class 10th") }
    var shelf by remember { mutableStateOf("") }
    var copies by remember { mutableStateOf("3") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Add Library Book") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormInputField("Book Title *", title, { title = it })
                FormInputField("Author *", author, { author = it })
                FormInputField("ISBN", isbn, { isbn = it })
                FormInputField("Category", category, { category = it })
                DropdownField("Class", className, listOf("All Classes") + STANDARD_CLASSES, { className = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Shelf / Rack", shelf, { shelf = it }, modifier = Modifier.weight(1f))
                    FormInputField("Total Copies", copies, { copies = it }, keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && author.isNotBlank(),
                onClick = {
                    val total = (copies.toLongOrNull() ?: 1L).coerceAtLeast(1L)
                    onSave(
                        LibraryBookRecord(
                            title = title.trim(),
                            author = author.trim(),
                            isbn = isbn.trim(),
                            category = category.trim(),
                            className = className,
                            shelfLocation = shelf.trim(),
                            totalCopies = total,
                            availableCopies = total
                        )
                    )
                }
            ) { Text("Add Book") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun IssueBookDialog(
    book: LibraryBookRecord,
    students: List<StudentRecord>,
    teachers: List<TeacherRecord>,
    onDismiss: () -> Unit,
    onIssue: (String, String, String, String) -> Unit
) {
    var borrowerType by remember { mutableStateOf("Student") }
    var borrowerName by remember(borrowerType) {
        mutableStateOf(if (borrowerType == "Student") students.firstOrNull()?.fullName ?: "" else teachers.firstOrNull()?.fullName ?: "")
    }
    var dueDate by remember { mutableStateOf(InstituteAnalytics.todayIso()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Issue '${book.title}'") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DropdownField("Borrower Type", borrowerType, listOf("Student", "Staff"), { borrowerType = it })
                val options = if (borrowerType == "Student") students.map { it.fullName } else teachers.map { it.fullName }
                if (options.isNotEmpty()) {
                    DropdownField("Select $borrowerType", borrowerName, options, { borrowerName = it })
                } else {
                    FormInputField("Borrower Name *", borrowerName, { borrowerName = it })
                }
                FormInputField("Return Due Date (YYYY-MM-DD)", dueDate, { dueDate = it })
            }
        },
        confirmButton = {
            Button(
                enabled = borrowerName.isNotBlank(),
                onClick = {
                    val bId = if (borrowerType == "Student") {
                        students.firstOrNull { it.fullName == borrowerName }?.id ?: ""
                    } else {
                        teachers.firstOrNull { it.fullName == borrowerName }?.id ?: ""
                    }
                    onIssue(borrowerType, bId, borrowerName.trim(), dueDate.trim())
                }
            ) { Text("Confirm Issue") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddTimetableDialog(
    state: InstituteUiState,
    defaultDay: String,
    onDismiss: () -> Unit,
    onSave: (TimetableEntryRecord) -> Unit
) {
    var day by remember { mutableStateOf(defaultDay) }
    var startTime by remember { mutableStateOf("08:00") }
    var endTime by remember { mutableStateOf("09:00") }
    var className by remember { mutableStateOf(state.classes.firstOrNull()?.name ?: "Class 10th") }
    var batch by remember { mutableStateOf("Morning") }
    var subject by remember { mutableStateOf("Mathematics") }
    var teacher by remember { mutableStateOf(state.teachers.firstOrNull()?.fullName ?: "") }
    var classroom by remember { mutableStateOf("Room 201") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Schedule Lecture") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DropdownField("Day of Week", day, TimetableEntryRecord.DAYS, { day = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Start (HH:MM)", startTime, { startTime = it }, modifier = Modifier.weight(1f))
                    FormInputField("End (HH:MM)", endTime, { endTime = it }, modifier = Modifier.weight(1f))
                }
                DropdownField("Class", className, STANDARD_CLASSES, { className = it })
                FormInputField("Batch", batch, { batch = it })
                FormInputField("Subject *", subject, { subject = it })
                if (state.teachers.isNotEmpty()) {
                    DropdownField("Teacher", teacher, state.teachers.map { it.fullName }, { teacher = it })
                } else {
                    FormInputField("Teacher", teacher, { teacher = it })
                }
                FormInputField("Classroom", classroom, { classroom = it })
            }
        },
        confirmButton = {
            Button(
                enabled = subject.isNotBlank(),
                onClick = {
                    val tid = state.teachers.firstOrNull { it.fullName == teacher }?.id ?: ""
                    onSave(
                        TimetableEntryRecord(
                            dayOfWeek = day,
                            startTime = startTime.trim(),
                            endTime = endTime.trim(),
                            className = className,
                            batch = batch.trim(),
                            subjectName = subject.trim(),
                            teacherId = tid,
                            teacherName = teacher.trim(),
                            classroom = classroom.trim(),
                            status = "Scheduled"
                        )
                    )
                }
            ) { Text("Save Lecture") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddCalendarEventDialog(onDismiss: () -> Unit, onSave: (CalendarEventRecord) -> Unit) {
    var title by remember { mutableStateOf("") }
    var eventType by remember { mutableStateOf("Event") }
    var date by remember { mutableStateOf(InstituteAnalytics.todayIso()) }
    var endDate by remember { mutableStateOf(InstituteAnalytics.todayIso()) }
    var className by remember { mutableStateOf("All Classes") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text("Add Academic Calendar Event") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormInputField("Event Title *", title, { title = it })
                DropdownField("Event Type", eventType, CalendarEventRecord.EVENT_TYPES, { eventType = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormInputField("Date", date, { date = it }, modifier = Modifier.weight(1f))
                    FormInputField("End Date", endDate, { endDate = it }, modifier = Modifier.weight(1f))
                }
                DropdownField("Applies To", className, listOf("All Classes") + STANDARD_CLASSES, { className = it })
                FormInputField("Description", description, { description = it }, singleLine = false, minLines = 2)
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        CalendarEventRecord(
                            title = title.trim(),
                            eventType = eventType,
                            date = date.trim(),
                            endDate = endDate.trim(),
                            className = className,
                            description = description.trim()
                        )
                    )
                }
            ) { Text("Add Event") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
