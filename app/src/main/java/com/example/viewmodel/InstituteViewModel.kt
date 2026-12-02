package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.domain.DashboardMetrics
import com.example.domain.InstituteAnalytics
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class NavSection(val title: String, val group: String) {
    DASHBOARD("Dashboard", "Overview"),
    STUDENTS("Students", "People & Intake"),
    ADMISSIONS("Admissions", "People & Intake"),
    CLASSES_SUBJECTS("Classes & Subjects", "Academics"),
    TEACHERS_STAFF("Teachers & Staff", "People & Intake"),
    ATTENDANCE("Attendance", "Daily Operations"),
    FEES_PAYMENTS("Fees & Payments", "Finance"),
    EXAMS_RESULTS("Examinations & Results", "Academics"),
    HOMEWORK("Homework & Assignments", "Academics"),
    STUDY_MATERIALS("Study Materials", "Resources"),
    LIBRARY("Library", "Resources"),
    TIMETABLE_CALENDAR("Timetable & Calendar", "Daily Operations"),
    ANNOUNCEMENTS("Announcements", "Communication"),
    EXPENSES_ACCOUNTS("Expenses & Accounts", "Finance"),
    INVENTORY("Inventory", "Operations"),
    REPORTS_ANALYTICS("Reports & Analytics", "Insights"),
    SETTINGS("Settings", "Administration")
}

data class InstituteUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isMutating: Boolean = false,
    val settings: InstituteSettings = InstituteSettings(),
    val classes: List<SchoolClass> = emptyList(),
    val subjects: List<SubjectRecord> = emptyList(),
    val students: List<StudentRecord> = emptyList(),
    val teachers: List<TeacherRecord> = emptyList(),
    val staffLeaves: List<StaffLeaveRecord> = emptyList(),
    val staffRoles: List<StaffRoleRecord> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val feeStructures: List<FeeStructureRecord> = emptyList(),
    val feePlans: List<StudentFeePlan> = emptyList(),
    val feePayments: List<FeePaymentRecord> = emptyList(),
    val exams: List<ExamRecord> = emptyList(),
    val examMarks: List<ExamMarkRecord> = emptyList(),
    val homework: List<HomeworkRecord> = emptyList(),
    val studyMaterials: List<StudyMaterialRecord> = emptyList(),
    val libraryBooks: List<LibraryBookRecord> = emptyList(),
    val libraryIssues: List<LibraryIssueRecord> = emptyList(),
    val timetable: List<TimetableEntryRecord> = emptyList(),
    val calendarEvents: List<CalendarEventRecord> = emptyList(),
    val announcements: List<AnnouncementRecord> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val inventory: List<InventoryItemRecord> = emptyList(),
    val metrics: DashboardMetrics = DashboardMetrics(),
    val hasDemoData: Boolean = false
)

class InstituteViewModel(
    private val repository: InstituteRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedSection = MutableStateFlow(NavSection.DASHBOARD)
    val selectedSection: StateFlow<NavSection> = _selectedSection.asStateFlow()

    private val _uiState = MutableStateFlow(InstituteUiState())
    val uiState: StateFlow<InstituteUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        startObserving()
    }

    fun selectSection(section: NavSection) {
        _selectedSection.value = section
    }

    fun emitMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun <T> observeSafe(
        flow: Flow<T>,
        label: String,
        onValue: (T) -> Unit
    ) {
        viewModelScope.launch {
            flow
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing $label", rootError)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = rootError.message ?: "Failed to sync $label"
                        )
                    }
                }
                .collect { value ->
                    onValue(value)
                }
        }
    }

    private fun updateAndRecompute(transform: (InstituteUiState) -> InstituteUiState) {
        _uiState.update { current ->
            val next = transform(current).copy(isLoading = false)
            val metrics = InstituteAnalytics.computeDashboardMetrics(
                students = next.students,
                teachers = next.teachers,
                attendance = next.attendance,
                timetable = next.timetable,
                feePlans = next.feePlans,
                feePayments = next.feePayments,
                expenses = next.expenses
            )
            val demoPresent = next.students.any { it.demoData } ||
                next.classes.any { it.demoData } ||
                next.teachers.any { it.demoData } ||
                next.expenses.any { it.demoData } ||
                next.announcements.any { it.demoData } ||
                next.inventory.any { it.demoData }
            next.copy(metrics = metrics, hasDemoData = demoPresent)
        }
    }

    private fun startObserving() {
        if (currentUserId.isBlank()) return
        observeSafe(repository.observeSettings(currentUserId), "settings") { v -> updateAndRecompute { it.copy(settings = v) } }
        observeSafe(repository.observeClasses(currentUserId), "classes") { v -> updateAndRecompute { it.copy(classes = v.sortedBy { c -> c.gradeNumber }) } }
        observeSafe(repository.observeSubjects(currentUserId), "subjects") { v -> updateAndRecompute { it.copy(subjects = v.sortedBy { s -> s.className + s.name }) } }
        observeSafe(repository.observeStudents(currentUserId), "students") { v -> updateAndRecompute { it.copy(students = v.sortedByDescending { s -> s.admissionDate }) } }
        observeSafe(repository.observeTeachers(currentUserId), "teachers") { v -> updateAndRecompute { it.copy(teachers = v.sortedBy { t -> t.fullName }) } }
        observeSafe(repository.observeStaffLeaves(currentUserId), "staffLeaves") { v -> updateAndRecompute { it.copy(staffLeaves = v.sortedByDescending { l -> l.fromDate }) } }
        observeSafe(repository.observeStaffRoles(currentUserId), "staffRoles") { v -> updateAndRecompute { it.copy(staffRoles = v.sortedBy { r -> r.roleName }) } }
        observeSafe(repository.observeAttendance(currentUserId), "attendance") { v -> updateAndRecompute { it.copy(attendance = v.sortedByDescending { a -> a.date }) } }
        observeSafe(repository.observeFeeStructures(currentUserId), "feeStructures") { v -> updateAndRecompute { it.copy(feeStructures = v.sortedBy { f -> f.className }) } }
        observeSafe(repository.observeFeePlans(currentUserId), "feePlans") { v -> updateAndRecompute { it.copy(feePlans = v.sortedBy { p -> p.dueDate }) } }
        observeSafe(repository.observeFeePayments(currentUserId), "feePayments") { v -> updateAndRecompute { it.copy(feePayments = v.sortedByDescending { p -> p.paymentDate + p.receiptNumber }) } }
        observeSafe(repository.observeExams(currentUserId), "exams") { v -> updateAndRecompute { it.copy(exams = v.sortedByDescending { e -> e.startDate }) } }
        observeSafe(repository.observeExamMarks(currentUserId), "examMarks") { v -> updateAndRecompute { it.copy(examMarks = v) } }
        observeSafe(repository.observeHomework(currentUserId), "homework") { v -> updateAndRecompute { it.copy(homework = v.sortedByDescending { h -> h.dueDate }) } }
        observeSafe(repository.observeStudyMaterials(currentUserId), "studyMaterials") { v -> updateAndRecompute { it.copy(studyMaterials = v.sortedByDescending { m -> m.uploadDate }) } }
        observeSafe(repository.observeLibraryBooks(currentUserId), "libraryBooks") { v -> updateAndRecompute { it.copy(libraryBooks = v.sortedBy { b -> b.title }) } }
        observeSafe(repository.observeLibraryIssues(currentUserId), "libraryIssues") { v -> updateAndRecompute { it.copy(libraryIssues = v.sortedByDescending { i -> i.issueDate }) } }
        observeSafe(repository.observeTimetable(currentUserId), "timetable") { v -> updateAndRecompute { it.copy(timetable = v.sortedBy { t -> TimetableEntryRecord.DAYS.indexOf(t.dayOfWeek).coerceAtLeast(0) * 10000 + t.startTime.replace(":", "").toIntOrNull().let { m -> m ?: 0 } }) } }
        observeSafe(repository.observeCalendarEvents(currentUserId), "calendarEvents") { v -> updateAndRecompute { it.copy(calendarEvents = v.sortedBy { e -> e.date }) } }
        observeSafe(repository.observeAnnouncements(currentUserId), "announcements") { v -> updateAndRecompute { it.copy(announcements = v.sortedByDescending { a -> a.publishedDate }) } }
        observeSafe(repository.observeExpenses(currentUserId), "expenses") { v -> updateAndRecompute { it.copy(expenses = v.sortedByDescending { e -> e.expenseDate }) } }
        observeSafe(repository.observeInventory(currentUserId), "inventory") { v -> updateAndRecompute { it.copy(inventory = v.sortedBy { i -> i.name }) } }
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val result = block()
            _uiState.update { it.copy(isMutating = false) }
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit(successMessage) },
                onFailure = { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Operation failed") }
            )
        }
    }

    // ---- Settings & Demo Data ----
    fun saveSettings(settings: InstituteSettings) =
        runMutation("Institute settings saved") { repository.saveSettings(settings) }

    fun loadDemoData() = runMutation("Demo dataset loaded (labeled with DEMO badge)") {
        repository.loadDemoData(InstituteAnalytics.todayIso(), _uiState.value.settings.activeSession)
    }

    fun clearDemoData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val result = repository.clearDemoData()
            _uiState.update { it.copy(isMutating = false) }
            result.fold(
                onSuccess = { n -> _snackbarEvents.tryEmit("Removed $n demo records") },
                onFailure = { e -> _snackbarEvents.tryEmit(e.localizedMessage ?: "Failed to clear demo data") }
            )
        }
    }

    suspend fun exportBackupJson(): Result<String> = repository.exportFullBackupJson()

    fun restoreBackupJson(json: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val res = repository.restoreBackupJson(json)
            _uiState.update { it.copy(isMutating = false) }
            res.fold(
                onSuccess = { n -> _snackbarEvents.tryEmit("Restored $n records from backup") },
                onFailure = { e -> _snackbarEvents.tryEmit(e.localizedMessage ?: "Restore failed") }
            )
        }
    }

    // ---- Students & Admissions ----
    fun saveStudent(student: StudentRecord, alsoCreateFeePlan: StudentFeePlan? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val isNew = student.id.isBlank()
            val code = student.studentCode.ifBlank {
                InstituteAnalytics.generateNextStudentCode(_uiState.value.students, _uiState.value.settings.activeSession)
            }
            val prepared = student.copy(
                studentCode = code,
                admissionDate = student.admissionDate.ifBlank { InstituteAnalytics.todayIso() },
                academicSession = student.academicSession.ifBlank { _uiState.value.settings.activeSession },
                admissionHistory = student.admissionHistory.ifEmpty {
                    listOf("${InstituteAnalytics.todayIso()}: Admitted to ${student.className} (${student.batch})")
                }
            )
            val res = if (isNew) {
                repository.createDoc("students", prepared.toCreateMap())
            } else {
                repository.updateDoc("students", student.id, prepared.toUpdateMap()).map { student.id }
            }
            res.fold(
                onSuccess = { createdId ->
                    if (isNew && alsoCreateFeePlan != null && alsoCreateFeePlan.totalPayable > 0L) {
                        val plan = alsoCreateFeePlan.copy(
                            studentId = createdId,
                            studentName = prepared.fullName,
                            studentCode = prepared.studentCode,
                            className = prepared.className,
                            academicSession = prepared.academicSession
                        )
                        repository.createDoc("feePlans", plan.toCreateMap())
                    }
                    _snackbarEvents.tryEmit(if (isNew) "Student ${prepared.fullName} admitted ($code)" else "Student updated")
                },
                onFailure = { e -> _snackbarEvents.tryEmit(e.localizedMessage ?: "Failed to save student") }
            )
            _uiState.update { it.copy(isMutating = false) }
        }
    }

    fun importStudentsBulk(records: List<StudentRecord>) {
        if (records.isEmpty()) {
            emitMessage("No valid student rows found in CSV")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            var ok = 0
            records.forEach { st ->
                if (repository.createDoc("students", st.toCreateMap()).isSuccess) ok++
            }
            _uiState.update { it.copy(isMutating = false) }
            _snackbarEvents.tryEmit("Imported $ok of ${records.size} students")
        }
    }

    fun deleteStudent(id: String) = runMutation("Student record removed") { repository.deleteDoc("students", id) }

    // ---- Classes & Subjects ----
    fun saveClass(cls: SchoolClass) = runMutation(if (cls.id.isBlank()) "Class added" else "Class updated") {
        if (cls.id.isBlank()) repository.createDoc("classes", cls.toCreateMap())
        else repository.updateDoc("classes", cls.id, cls.toUpdateMap())
    }

    fun deleteClass(id: String) = runMutation("Class deleted") { repository.deleteDoc("classes", id) }

    fun saveSubject(sub: SubjectRecord) = runMutation(if (sub.id.isBlank()) "Subject added" else "Subject updated") {
        if (sub.id.isBlank()) repository.createDoc("subjects", sub.toCreateMap())
        else repository.updateDoc("subjects", sub.id, sub.toUpdateMap())
    }

    fun deleteSubject(id: String) = runMutation("Subject deleted") { repository.deleteDoc("subjects", id) }

    fun promoteClass(fromClass: String, nextClass: String, nextSession: String) {
        val eligible = _uiState.value.students.filter { it.className == fromClass && it.status == "Active" }
        if (eligible.isEmpty()) {
            emitMessage("No active students in $fromClass to promote")
            return
        }
        runMutation("Promoted ${eligible.size} students to $nextClass") {
            repository.promoteStudents(eligible, nextClass, nextSession, InstituteAnalytics.todayIso())
        }
    }

    // ---- Teachers, Leaves & Roles ----
    fun saveTeacher(teacher: TeacherRecord) = runMutation(if (teacher.id.isBlank()) "Staff member added" else "Staff profile updated") {
        val prepared = teacher.copy(
            employeeCode = teacher.employeeCode.ifBlank { InstituteAnalytics.generateNextEmployeeCode(_uiState.value.teachers) },
            joiningDate = teacher.joiningDate.ifBlank { InstituteAnalytics.todayIso() }
        )
        if (teacher.id.isBlank()) repository.createDoc("teachers", prepared.toCreateMap())
        else repository.updateDoc("teachers", teacher.id, prepared.toUpdateMap())
    }

    fun deleteTeacher(id: String) = runMutation("Staff member deleted") { repository.deleteDoc("teachers", id) }

    fun saveStaffLeave(leave: StaffLeaveRecord) = runMutation("Leave record saved") {
        if (leave.id.isBlank()) repository.createDoc("staffLeaves", leave.toCreateMap())
        else repository.updateDoc("staffLeaves", leave.id, leave.toUpdateMap())
    }

    fun deleteStaffLeave(id: String) = runMutation("Leave entry deleted") { repository.deleteDoc("staffLeaves", id) }

    fun saveStaffRole(role: StaffRoleRecord) = runMutation("Staff role saved") {
        if (role.id.isBlank()) repository.createDoc("staffRoles", role.toCreateMap())
        else repository.updateDoc("staffRoles", role.id, role.toUpdateMap())
    }

    fun deleteStaffRole(id: String) = runMutation("Staff role deleted") { repository.deleteDoc("staffRoles", id) }

    // ---- Attendance ----
    fun saveAttendanceBatch(records: List<Pair<String?, AttendanceRecord>>) =
        runMutation("Attendance saved (${records.size} entries)") { repository.saveAttendanceBatch(records) }

    // ---- Fees & Payments ----
    fun saveFeeStructure(fs: FeeStructureRecord) = runMutation("Fee structure saved") {
        if (fs.id.isBlank()) repository.createDoc("feeStructures", fs.toCreateMap())
        else repository.updateDoc("feeStructures", fs.id, fs.toUpdateMap())
    }

    fun deleteFeeStructure(id: String) = runMutation("Fee structure deleted") { repository.deleteDoc("feeStructures", id) }

    fun saveFeePlan(plan: StudentFeePlan) = runMutation("Student fee plan saved") {
        if (plan.id.isBlank()) repository.createDoc("feePlans", plan.toCreateMap())
        else repository.updateDoc("feePlans", plan.id, plan.toUpdateMap())
    }

    fun deleteFeePlan(id: String) = runMutation("Fee plan deleted") { repository.deleteDoc("feePlans", id) }

    fun recordManualFeePayment(
        plan: StudentFeePlan,
        amount: Long,
        method: String,
        paymentDate: String,
        referenceNo: String,
        remarks: String,
        collectedBy: String
    ) {
        if (amount <= 0L) {
            emitMessage("Enter a valid payment amount greater than 0")
            return
        }
        val receiptNo = InstituteAnalytics.generateNextReceiptNumber(
            _uiState.value.feePayments,
            _uiState.value.settings.receiptPrefix
        )
        val payment = FeePaymentRecord(
            receiptNumber = receiptNo,
            feePlanId = plan.id,
            studentId = plan.studentId,
            studentName = plan.studentName,
            studentCode = plan.studentCode,
            className = plan.className,
            amount = amount,
            paymentDate = paymentDate.ifBlank { InstituteAnalytics.todayIso() },
            paymentMethod = method,
            referenceNo = referenceNo,
            remarks = remarks,
            collectedBy = collectedBy.ifBlank { "Institute Admin" }
        )
        runMutation("Payment recorded • Receipt $receiptNo") {
            repository.recordFeePayment(payment, plan)
        }
    }

    // ---- Exams & Results ----
    fun saveExam(exam: ExamRecord) = runMutation("Examination saved") {
        if (exam.id.isBlank()) repository.createDoc("exams", exam.toCreateMap())
        else repository.updateDoc("exams", exam.id, exam.toUpdateMap())
    }

    fun deleteExam(id: String) = runMutation("Examination deleted") { repository.deleteDoc("exams", id) }

    fun saveExamMark(mark: ExamMarkRecord) = runMutation("Marks saved for ${mark.studentName}") {
        if (mark.id.isBlank()) repository.createDoc("examMarks", mark.toCreateMap())
        else repository.updateDoc("examMarks", mark.id, mark.toUpdateMap())
    }

    // ---- Homework ----
    fun saveHomework(hw: HomeworkRecord) = runMutation("Homework saved") {
        if (hw.id.isBlank()) repository.createDoc("homework", hw.toCreateMap())
        else repository.updateDoc("homework", hw.id, hw.toUpdateMap())
    }

    fun deleteHomework(id: String) = runMutation("Homework deleted") { repository.deleteDoc("homework", id) }

    // ---- Study Materials ----
    fun saveStudyMaterial(mat: StudyMaterialRecord) = runMutation("Study material saved") {
        if (mat.id.isBlank()) repository.createDoc("studyMaterials", mat.toCreateMap())
        else repository.updateDoc("studyMaterials", mat.id, mat.toUpdateMap())
    }

    fun deleteStudyMaterial(id: String) = runMutation("Study material deleted") { repository.deleteDoc("studyMaterials", id) }

    // ---- Library ----
    fun saveLibraryBook(book: LibraryBookRecord) = runMutation("Library book saved") {
        if (book.id.isBlank()) repository.createDoc("libraryBooks", book.toCreateMap())
        else repository.updateDoc("libraryBooks", book.id, book.toUpdateMap())
    }

    fun deleteLibraryBook(id: String) = runMutation("Book deleted") { repository.deleteDoc("libraryBooks", id) }

    fun issueBook(book: LibraryBookRecord, borrowerType: String, borrowerId: String, borrowerName: String, dueDate: String) {
        val issue = LibraryIssueRecord(
            bookId = book.id,
            bookTitle = book.title,
            borrowerType = borrowerType,
            borrowerId = borrowerId,
            borrowerName = borrowerName,
            issueDate = InstituteAnalytics.todayIso(),
            dueDate = dueDate,
            status = "Issued"
        )
        runMutation("Issued '${book.title}' to $borrowerName") { repository.issueLibraryBook(book, issue) }
    }

    fun returnBook(issue: LibraryIssueRecord) {
        val book = _uiState.value.libraryBooks.firstOrNull { it.id == issue.bookId }
        runMutation("Marked '${issue.bookTitle}' as returned") {
            repository.returnLibraryBook(issue, book, InstituteAnalytics.todayIso())
        }
    }

    // ---- Timetable & Calendar ----
    fun saveTimetableEntry(entry: TimetableEntryRecord) = runMutation("Timetable entry saved") {
        if (entry.id.isBlank()) repository.createDoc("timetable", entry.toCreateMap())
        else repository.updateDoc("timetable", entry.id, entry.toUpdateMap())
    }

    fun deleteTimetableEntry(id: String) = runMutation("Timetable entry removed") { repository.deleteDoc("timetable", id) }

    fun saveCalendarEvent(ev: CalendarEventRecord) = runMutation("Calendar event saved") {
        if (ev.id.isBlank()) repository.createDoc("calendarEvents", ev.toCreateMap())
        else repository.updateDoc("calendarEvents", ev.id, ev.toUpdateMap())
    }

    fun deleteCalendarEvent(id: String) = runMutation("Calendar event deleted") { repository.deleteDoc("calendarEvents", id) }

    // ---- Announcements ----
    fun saveAnnouncement(ann: AnnouncementRecord) = runMutation("Announcement published") {
        val wa = ann.whatsappReadyText.ifBlank {
            InstituteAnalytics.buildWhatsAppAnnouncement(
                _uiState.value.settings.instituteName,
                ann.title,
                ann.category,
                ann.targetClass,
                ann.message
            )
        }
        val prepared = ann.copy(
            publishedDate = ann.publishedDate.ifBlank { InstituteAnalytics.todayIso() },
            whatsappReadyText = wa
        )
        if (ann.id.isBlank()) repository.createDoc("announcements", prepared.toCreateMap())
        else repository.updateDoc("announcements", ann.id, prepared.toUpdateMap())
    }

    fun deleteAnnouncement(id: String) = runMutation("Announcement deleted") { repository.deleteDoc("announcements", id) }

    // ---- Expenses ----
    fun saveExpense(exp: ExpenseRecord) = runMutation("Expense recorded") {
        val prepared = exp.copy(expenseDate = exp.expenseDate.ifBlank { InstituteAnalytics.todayIso() })
        if (exp.id.isBlank()) repository.createDoc("expenses", prepared.toCreateMap())
        else repository.updateDoc("expenses", exp.id, prepared.toUpdateMap())
    }

    fun deleteExpense(id: String) = runMutation("Expense deleted") { repository.deleteDoc("expenses", id) }

    // ---- Inventory ----
    fun saveInventoryItem(item: InventoryItemRecord) = runMutation("Inventory item saved") {
        if (item.id.isBlank()) repository.createDoc("inventory", item.toCreateMap())
        else repository.updateDoc("inventory", item.id, item.toUpdateMap())
    }

    fun deleteInventoryItem(id: String) = runMutation("Inventory item deleted") { repository.deleteDoc("inventory", id) }

    private companion object {
        const val TAG = "InstituteVM"
    }
}
