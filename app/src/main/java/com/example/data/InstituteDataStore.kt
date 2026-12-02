package com.example.data

import kotlinx.coroutines.flow.Flow

interface InstituteDataStore {
    fun observeSettings(userId: String): Flow<InstituteSettings>
    fun observeClasses(userId: String): Flow<List<SchoolClass>>
    fun observeSubjects(userId: String): Flow<List<SubjectRecord>>
    fun observeStudents(userId: String): Flow<List<StudentRecord>>
    fun observeTeachers(userId: String): Flow<List<TeacherRecord>>
    fun observeStaffLeaves(userId: String): Flow<List<StaffLeaveRecord>>
    fun observeStaffRoles(userId: String): Flow<List<StaffRoleRecord>>
    fun observeAttendance(userId: String): Flow<List<AttendanceRecord>>
    fun observeFeeStructures(userId: String): Flow<List<FeeStructureRecord>>
    fun observeFeePlans(userId: String): Flow<List<StudentFeePlan>>
    fun observeFeePayments(userId: String): Flow<List<FeePaymentRecord>>
    fun observeExams(userId: String): Flow<List<ExamRecord>>
    fun observeExamMarks(userId: String): Flow<List<ExamMarkRecord>>
    fun observeHomework(userId: String): Flow<List<HomeworkRecord>>
    fun observeStudyMaterials(userId: String): Flow<List<StudyMaterialRecord>>
    fun observeLibraryBooks(userId: String): Flow<List<LibraryBookRecord>>
    fun observeLibraryIssues(userId: String): Flow<List<LibraryIssueRecord>>
    fun observeTimetable(userId: String): Flow<List<TimetableEntryRecord>>
    fun observeCalendarEvents(userId: String): Flow<List<CalendarEventRecord>>
    fun observeAnnouncements(userId: String): Flow<List<AnnouncementRecord>>
    fun observeExpenses(userId: String): Flow<List<ExpenseRecord>>
    fun observeInventory(userId: String): Flow<List<InventoryItemRecord>>

    suspend fun createDoc(collectionName: String, payload: Map<String, Any>, customId: String? = null): Result<String>
    suspend fun updateDoc(collectionName: String, docId: String, payload: Map<String, Any>): Result<Unit>
    suspend fun deleteDoc(collectionName: String, docId: String): Result<Unit>
    suspend fun saveSettings(settings: InstituteSettings): Result<Unit>
    suspend fun recordFeePayment(payment: FeePaymentRecord, plan: StudentFeePlan): Result<String>
    suspend fun issueLibraryBook(book: LibraryBookRecord, issue: LibraryIssueRecord): Result<Unit>
    suspend fun returnLibraryBook(issue: LibraryIssueRecord, book: LibraryBookRecord?, returnDate: String): Result<Unit>
    suspend fun saveAttendanceBatch(records: List<Pair<String?, AttendanceRecord>>): Result<Unit>
    suspend fun promoteStudents(
        students: List<StudentRecord>,
        nextClass: String,
        nextSession: String,
        today: String
    ): Result<Int>
    suspend fun loadDemoData(today: String, activeSession: String): Result<Unit>
    suspend fun clearDemoData(): Result<Int>
    suspend fun exportFullBackupJson(): Result<String>
    suspend fun restoreBackupJson(jsonText: String): Result<Int>
}
