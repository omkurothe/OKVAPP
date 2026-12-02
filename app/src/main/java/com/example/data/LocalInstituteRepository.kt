package com.example.data

import android.content.Context
import android.util.Log
import com.example.domain.InstituteAnalytics
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Durable on-device JSON repository used automatically when a standalone APK build
 * does not bundle app/google-services.json. Preserves all 17 modules, starts completely
 * empty on first launch, and uses the exact same JSON backup schema as Firestore mode.
 */
class LocalInstituteRepository(context: Context) : InstituteDataStore {

    private val storeFile = File(context.applicationContext.filesDir, STORE_FILE_NAME)
    private val mutex = Mutex()
    private val state = MutableStateFlow(loadInitialStore())

    private fun loadInitialStore(): Map<String, Map<String, JSONObject>> {
        if (!storeFile.exists()) return emptyMap()
        return try {
            val raw = storeFile.readText()
            if (raw.isBlank()) return emptyMap()
            val root = JSONObject(raw)
            val result = mutableMapOf<String, Map<String, JSONObject>>()
            for (col in ALL_COLLECTIONS) {
                val arr = root.optJSONArray(col) ?: continue
                val docs = LinkedHashMap<String, JSONObject>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("_docId").ifBlank { UUID.randomUUID().toString() }
                    docs[id] = cloneWithoutMeta(obj)
                }
                result[col] = docs
            }
            result
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to read local store; starting fresh", t)
            emptyMap()
        }
    }

    private suspend fun persistSnapshot(snapshot: Map<String, Map<String, JSONObject>>) {
        withContext(Dispatchers.IO) {
            val root = serializeSnapshot(snapshot)
            storeFile.parentFile?.mkdirs()
            val tmpFile = File(storeFile.parentFile, "$STORE_FILE_NAME.tmp")
            tmpFile.writeText(root.toString())
            if (!tmpFile.renameTo(storeFile)) {
                storeFile.writeText(root.toString())
                tmpFile.delete()
            }
        }
    }

    private fun serializeSnapshot(snapshot: Map<String, Map<String, JSONObject>>): JSONObject {
        val root = JSONObject()
        root.put("institute", "OK Vision Institute")
        root.put("exportedAt", InstituteAnalytics.todayIso())
        for (col in ALL_COLLECTIONS) {
            val arr = JSONArray()
            snapshot[col].orEmpty().forEach { (id, doc) ->
                val copy = JSONObject(doc.toString())
                copy.put("_docId", id)
                arr.put(copy)
            }
            root.put(col, arr)
        }
        return root
    }

    private suspend fun <T> mutateStore(block: (MutableMap<String, MutableMap<String, JSONObject>>) -> T): Result<T> {
        return try {
            mutex.withLock {
                val mutable = state.value.mapValues { (_, docs) ->
                    docs.mapValues { (_, obj) -> JSONObject(obj.toString()) }.toMutableMap()
                }.toMutableMap()
                val outcome = block(mutable)
                val immutable = mutable.mapValues { (_, docs) -> docs.toMap() }
                persistSnapshot(immutable)
                state.value = immutable
                Result.success(outcome)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Local store mutation failed", e)
            Result.failure(e)
        }
    }

    private fun <T> observeTyped(collectionName: String, mapper: (String, JSONObject) -> T): Flow<List<T>> =
        state.map { snap ->
            snap[collectionName].orEmpty().entries.map { (id, obj) -> mapper(id, obj) }
        }.distinctUntilChanged()

    override fun observeSettings(userId: String): Flow<InstituteSettings> =
        state.map { snap ->
            val obj = snap["settings"]?.get("institute")
            if (obj != null) obj.toInstituteSettings("institute") else InstituteSettings()
        }.distinctUntilChanged()

    override fun observeClasses(userId: String): Flow<List<SchoolClass>> =
        observeTyped("classes") { id, o -> o.toSchoolClass(id) }

    override fun observeSubjects(userId: String): Flow<List<SubjectRecord>> =
        observeTyped("subjects") { id, o -> o.toSubjectRecord(id) }

    override fun observeStudents(userId: String): Flow<List<StudentRecord>> =
        observeTyped("students") { id, o -> o.toStudentRecord(id) }

    override fun observeTeachers(userId: String): Flow<List<TeacherRecord>> =
        observeTyped("teachers") { id, o -> o.toTeacherRecord(id) }

    override fun observeStaffLeaves(userId: String): Flow<List<StaffLeaveRecord>> =
        observeTyped("staffLeaves") { id, o -> o.toStaffLeaveRecord(id) }

    override fun observeStaffRoles(userId: String): Flow<List<StaffRoleRecord>> =
        observeTyped("staffRoles") { id, o -> o.toStaffRoleRecord(id) }

    override fun observeAttendance(userId: String): Flow<List<AttendanceRecord>> =
        observeTyped("attendance") { id, o -> o.toAttendanceRecord(id) }

    override fun observeFeeStructures(userId: String): Flow<List<FeeStructureRecord>> =
        observeTyped("feeStructures") { id, o -> o.toFeeStructureRecord(id) }

    override fun observeFeePlans(userId: String): Flow<List<StudentFeePlan>> =
        observeTyped("feePlans") { id, o -> o.toStudentFeePlan(id) }

    override fun observeFeePayments(userId: String): Flow<List<FeePaymentRecord>> =
        observeTyped("feePayments") { id, o -> o.toFeePaymentRecord(id) }

    override fun observeExams(userId: String): Flow<List<ExamRecord>> =
        observeTyped("exams") { id, o -> o.toExamRecord(id) }

    override fun observeExamMarks(userId: String): Flow<List<ExamMarkRecord>> =
        observeTyped("examMarks") { id, o -> o.toExamMarkRecord(id) }

    override fun observeHomework(userId: String): Flow<List<HomeworkRecord>> =
        observeTyped("homework") { id, o -> o.toHomeworkRecord(id) }

    override fun observeStudyMaterials(userId: String): Flow<List<StudyMaterialRecord>> =
        observeTyped("studyMaterials") { id, o -> o.toStudyMaterialRecord(id) }

    override fun observeLibraryBooks(userId: String): Flow<List<LibraryBookRecord>> =
        observeTyped("libraryBooks") { id, o -> o.toLibraryBookRecord(id) }

    override fun observeLibraryIssues(userId: String): Flow<List<LibraryIssueRecord>> =
        observeTyped("libraryIssues") { id, o -> o.toLibraryIssueRecord(id) }

    override fun observeTimetable(userId: String): Flow<List<TimetableEntryRecord>> =
        observeTyped("timetable") { id, o -> o.toTimetableEntryRecord(id) }

    override fun observeCalendarEvents(userId: String): Flow<List<CalendarEventRecord>> =
        observeTyped("calendarEvents") { id, o -> o.toCalendarEventRecord(id) }

    override fun observeAnnouncements(userId: String): Flow<List<AnnouncementRecord>> =
        observeTyped("announcements") { id, o -> o.toAnnouncementRecord(id) }

    override fun observeExpenses(userId: String): Flow<List<ExpenseRecord>> =
        observeTyped("expenses") { id, o -> o.toExpenseRecord(id) }

    override fun observeInventory(userId: String): Flow<List<InventoryItemRecord>> =
        observeTyped("inventory") { id, o -> o.toInventoryItemRecord(id) }

    override suspend fun createDoc(
        collectionName: String,
        payload: Map<String, Any>,
        customId: String?
    ): Result<String> = mutateStore { store ->
        val id = customId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val col = store.getOrPut(collectionName) { LinkedHashMap() }
        col[id] = mapToJson(payload)
        id
    }

    override suspend fun updateDoc(
        collectionName: String,
        docId: String,
        payload: Map<String, Any>
    ): Result<Unit> = mutateStore { store ->
        require(docId.isNotBlank()) { "Document ID cannot be blank" }
        val col = store.getOrPut(collectionName) { LinkedHashMap() }
        val existing = col[docId] ?: JSONObject()
        mergePayloadInto(existing, payload)
        col[docId] = existing
    }

    override suspend fun deleteDoc(collectionName: String, docId: String): Result<Unit> = mutateStore { store ->
        require(docId.isNotBlank()) { "Document ID cannot be blank" }
        store[collectionName]?.remove(docId)
    }

    override suspend fun saveSettings(settings: InstituteSettings): Result<Unit> = mutateStore { store ->
        val col = store.getOrPut("settings") { LinkedHashMap() }
        val existing = col["institute"] ?: JSONObject()
        mergePayloadInto(existing, settings.toCreateMap())
        col["institute"] = existing
    }

    override suspend fun recordFeePayment(
        payment: FeePaymentRecord,
        plan: StudentFeePlan
    ): Result<String> = mutateStore { store ->
        require(payment.amount > 0L) { "Payment amount must be greater than zero." }
        val payId = UUID.randomUUID().toString()
        val paymentsCol = store.getOrPut("feePayments") { LinkedHashMap() }
        paymentsCol[payId] = mapToJson(payment.toCreateMap())

        val plansCol = store.getOrPut("feePlans") { LinkedHashMap() }
        val existingPlan = plansCol[plan.id] ?: mapToJson(plan.toCreateMap())
        val updatedPaid = (plan.paidAmount + payment.amount).coerceAtMost(10_000_000L)
        existingPlan.put("paidAmount", updatedPaid)
        plansCol[plan.id] = existingPlan
        payId
    }

    override suspend fun issueLibraryBook(
        book: LibraryBookRecord,
        issue: LibraryIssueRecord
    ): Result<Unit> = mutateStore { store ->
        require(book.availableCopies > 0L) { "No copies available to issue." }
        val issueId = UUID.randomUUID().toString()
        store.getOrPut("libraryIssues") { LinkedHashMap() }[issueId] = mapToJson(issue.toCreateMap())
        val booksCol = store.getOrPut("libraryBooks") { LinkedHashMap() }
        val existingBook = booksCol[book.id] ?: mapToJson(book.toCreateMap())
        existingBook.put("availableCopies", (book.availableCopies - 1L).coerceAtLeast(0L))
        booksCol[book.id] = existingBook
    }

    override suspend fun returnLibraryBook(
        issue: LibraryIssueRecord,
        book: LibraryBookRecord?,
        returnDate: String
    ): Result<Unit> = mutateStore { store ->
        val issuesCol = store.getOrPut("libraryIssues") { LinkedHashMap() }
        val existingIssue = issuesCol[issue.id] ?: mapToJson(issue.toCreateMap())
        existingIssue.put("status", "Returned")
        existingIssue.put("returnDate", returnDate)
        issuesCol[issue.id] = existingIssue

        if (book != null) {
            val booksCol = store.getOrPut("libraryBooks") { LinkedHashMap() }
            val existingBook = booksCol[book.id] ?: mapToJson(book.toCreateMap())
            existingBook.put("availableCopies", (book.availableCopies + 1L).coerceAtMost(book.totalCopies))
            booksCol[book.id] = existingBook
        }
    }

    override suspend fun saveAttendanceBatch(
        records: List<Pair<String?, AttendanceRecord>>
    ): Result<Unit> = mutateStore { store ->
        val col = store.getOrPut("attendance") { LinkedHashMap() }
        records.forEach { (existingId, rec) ->
            if (existingId.isNullOrBlank()) {
                col[UUID.randomUUID().toString()] = mapToJson(rec.toCreateMap())
            } else {
                val existing = col[existingId] ?: mapToJson(rec.toCreateMap())
                mergePayloadInto(existing, rec.toUpdateMap())
                col[existingId] = existing
            }
        }
    }

    override suspend fun promoteStudents(
        students: List<StudentRecord>,
        nextClass: String,
        nextSession: String,
        today: String
    ): Result<Int> = mutateStore { store ->
        val col = store.getOrPut("students") { LinkedHashMap() }
        students.forEach { st ->
            val existing = col[st.id] ?: mapToJson(st.toCreateMap())
            val newStatus = if (nextClass == "Graduated") "Completed" else "Active"
            val newClass = if (nextClass == "Graduated") st.className else nextClass
            val history = (st.admissionHistory + "$today: Promoted from ${st.className} to $nextClass ($nextSession)").takeLast(40)
            existing.put("className", newClass)
            existing.put("academicSession", nextSession)
            existing.put("status", newStatus)
            existing.put("admissionHistory", JSONArray(history))
            col[st.id] = existing
        }
        students.size
    }

    override suspend fun loadDemoData(today: String, activeSession: String): Result<Unit> = mutateStore { store ->
        val ym = today.take(7)
        fun put(colName: String, docId: String, payload: Map<String, Any>) {
            store.getOrPut(colName) { LinkedHashMap() }[docId] = mapToJson(payload)
        }

        val classes = listOf(
            SchoolClass(name = "Class 8th", gradeNumber = 8, sections = listOf("A"), batches = listOf("Morning", "Evening"), classroom = "Room 104", academicSession = activeSession, classTeacherName = "Ananya Verma", demoData = true),
            SchoolClass(name = "Class 10th", gradeNumber = 10, sections = listOf("A", "B"), batches = listOf("Morning", "Evening"), classroom = "Room 201", academicSession = activeSession, classTeacherName = "Dr. Rajesh Kulkarni", demoData = true),
            SchoolClass(name = "Class 12th", gradeNumber = 12, sections = listOf("Science", "Commerce"), batches = listOf("Morning", "Afternoon"), classroom = "Hall 301", academicSession = activeSession, classTeacherName = "Vikram Deshmukh", demoData = true)
        )
        classes.forEachIndexed { i, c -> put("classes", "demo_cls_$i", c.toCreateMap()) }

        val teachers = listOf(
            TeacherRecord(employeeCode = "OVI-T01", fullName = "Dr. Rajesh Kulkarni", phone = "9820112233", email = "rajesh@okvision.edu", qualification = "Ph.D. Physics", specialization = "Board & JEE Physics", assignedSubjects = listOf("Physics", "Science"), assignedClasses = listOf("Class 10th", "Class 12th"), joiningDate = "2024-04-01", monthlySalary = 42000, status = "Active", performanceNotes = "Consistently high Class 12th board scores.", roleName = "Senior Faculty", demoData = true),
            TeacherRecord(employeeCode = "OVI-T02", fullName = "Ananya Verma", phone = "9820445566", email = "ananya@okvision.edu", qualification = "M.Sc. Mathematics", specialization = "Algebra & Calculus", assignedSubjects = listOf("Mathematics"), assignedClasses = listOf("Class 8th", "Class 10th", "Class 12th"), joiningDate = "2025-04-10", monthlySalary = 36000, status = "Active", performanceNotes = "Leads weekly math Olympiad drills.", roleName = "Faculty", demoData = true),
            TeacherRecord(employeeCode = "OVI-T03", fullName = "Vikram Deshmukh", phone = "9820778899", email = "vikram@okvision.edu", qualification = "M.Sc. Chemistry", specialization = "Organic & Physical Chemistry", assignedSubjects = listOf("Chemistry", "Science"), assignedClasses = listOf("Class 10th", "Class 12th"), joiningDate = "2025-06-01", monthlySalary = 34000, status = "Active", performanceNotes = "Strong lab concept demos.", roleName = "Faculty", demoData = true)
        )
        teachers.forEachIndexed { i, t -> put("teachers", "demo_tch_$i", t.toCreateMap()) }

        val subjects = listOf(
            SubjectRecord(name = "Mathematics", code = "MTH-10", className = "Class 10th", teacherId = "demo_tch_1", teacherName = "Ananya Verma", maxMarks = 100, demoData = true),
            SubjectRecord(name = "Science", code = "SCI-10", className = "Class 10th", teacherId = "demo_tch_0", teacherName = "Dr. Rajesh Kulkarni", maxMarks = 100, demoData = true),
            SubjectRecord(name = "Physics", code = "PHY-12", className = "Class 12th", teacherId = "demo_tch_0", teacherName = "Dr. Rajesh Kulkarni", maxMarks = 100, demoData = true),
            SubjectRecord(name = "Chemistry", code = "CHM-12", className = "Class 12th", teacherId = "demo_tch_2", teacherName = "Vikram Deshmukh", maxMarks = 100, demoData = true),
            SubjectRecord(name = "Mathematics", code = "MTH-08", className = "Class 8th", teacherId = "demo_tch_1", teacherName = "Ananya Verma", maxMarks = 100, demoData = true)
        )
        subjects.forEachIndexed { i, s -> put("subjects", "demo_sub_$i", s.toCreateMap()) }

        val roles = listOf(
            StaffRoleRecord(roleName = "Institute Admin", description = "Full control over academics, fees, accounting, and settings.", permissions = listOf("students.all", "fees.all", "attendance.all", "exams.all", "expenses.all", "settings.all"), demoData = true),
            StaffRoleRecord(roleName = "Senior Faculty", description = "Attendance, homework, study materials, and exam marks.", permissions = listOf("attendance.write", "homework.write", "materials.write", "exams.write"), demoData = true),
            StaffRoleRecord(roleName = "Front Desk Coordinator", description = "Admissions, student directory, and fee receipt collection.", permissions = listOf("students.write", "admissions.write", "fees.collect"), demoData = true)
        )
        roles.forEachIndexed { i, r -> put("staffRoles", "demo_role_$i", r.toCreateMap()) }

        val students = listOf(
            StudentRecord(studentCode = "OVI-2026-0001", fullName = "Aarav Sharma", dob = "2011-03-18", gender = "Male", phone = "9810011223", email = "aarav@example.com", fatherName = "Suresh Sharma", motherName = "Kavita Sharma", guardianPhone = "9810011223", address = "14 Civil Lines, Sector 4", emergencyContact = "9810011224", className = "Class 10th", section = "A", batch = "Morning", admissionDate = "$ym-01", academicSession = activeSession, subjects = listOf("Mathematics", "Science"), assignedTeacher = "Dr. Rajesh Kulkarni", status = "Active", admissionHistory = listOf("$ym-01: Admitted to Class 10th (Morning)"), demoData = true),
            StudentRecord(studentCode = "OVI-2026-0002", fullName = "Diya Patel", dob = "2011-08-24", gender = "Female", phone = "9810033445", email = "diya@example.com", fatherName = "Manoj Patel", motherName = "Meera Patel", guardianPhone = "9810033445", address = "22 Green Park Avenue", emergencyContact = "9810033446", className = "Class 10th", section = "A", batch = "Morning", admissionDate = "2026-04-06", academicSession = activeSession, subjects = listOf("Mathematics", "Science"), assignedTeacher = "Ananya Verma", status = "Active", admissionHistory = listOf("2026-04-06: Admitted to Class 10th (Morning)"), demoData = true),
            StudentRecord(studentCode = "OVI-2026-0003", fullName = "Kabir Joshi", dob = "2009-01-12", gender = "Male", phone = "9810055667", fatherName = "Nitin Joshi", motherName = "Pooja Joshi", guardianPhone = "9810055667", address = "7B Shastri Nagar", emergencyContact = "9810055668", className = "Class 12th", section = "Science", batch = "Morning", admissionDate = "2026-04-03", academicSession = activeSession, subjects = listOf("Physics", "Chemistry", "Mathematics"), assignedTeacher = "Dr. Rajesh Kulkarni", status = "Active", admissionHistory = listOf("2026-04-03: Promoted to Class 12th Science"), demoData = true),
            StudentRecord(studentCode = "OVI-2026-0004", fullName = "Sneha Nair", dob = "2009-11-05", gender = "Female", phone = "9810077889", fatherName = "Ramesh Nair", motherName = "Lakshmi Nair", guardianPhone = "9810077889", address = "45 Lakeview Residency", emergencyContact = "9810077890", className = "Class 12th", section = "Science", batch = "Afternoon", admissionDate = "$ym-01", academicSession = activeSession, subjects = listOf("Physics", "Chemistry"), assignedTeacher = "Vikram Deshmukh", status = "Active", admissionHistory = listOf("$ym-01: Admitted to Class 12th Science"), demoData = true),
            StudentRecord(studentCode = "OVI-2026-0005", fullName = "Vihaan Gupta", dob = "2013-06-30", gender = "Male", phone = "9810099001", fatherName = "Deepak Gupta", motherName = "Ritu Gupta", guardianPhone = "9810099001", address = "9 Model Town", emergencyContact = "9810099002", className = "Class 8th", section = "A", batch = "Evening", admissionDate = "2026-04-12", academicSession = activeSession, subjects = listOf("Mathematics"), assignedTeacher = "Ananya Verma", status = "Active", admissionHistory = listOf("2026-04-12: Admitted to Class 8th (Evening)"), demoData = true)
        )
        students.forEachIndexed { i, st -> put("students", "demo_stu_$i", st.toCreateMap()) }

        val att = listOf(
            AttendanceRecord(targetType = "Student", date = today, className = "Class 10th", batch = "Morning", personId = "demo_stu_0", personName = "Aarav Sharma", status = "Present", demoData = true),
            AttendanceRecord(targetType = "Student", date = today, className = "Class 10th", batch = "Morning", personId = "demo_stu_1", personName = "Diya Patel", status = "Present", demoData = true),
            AttendanceRecord(targetType = "Student", date = today, className = "Class 12th", batch = "Morning", personId = "demo_stu_2", personName = "Kabir Joshi", status = "Present", demoData = true),
            AttendanceRecord(targetType = "Student", date = today, className = "Class 12th", batch = "Afternoon", personId = "demo_stu_3", personName = "Sneha Nair", status = "Leave", remarks = "Medical appointment", demoData = true),
            AttendanceRecord(targetType = "Student", date = today, className = "Class 8th", batch = "Evening", personId = "demo_stu_4", personName = "Vihaan Gupta", status = "Absent", demoData = true),
            AttendanceRecord(targetType = "Staff", date = today, className = "Staff", batch = "All", personId = "demo_tch_0", personName = "Dr. Rajesh Kulkarni", status = "Present", demoData = true),
            AttendanceRecord(targetType = "Staff", date = today, className = "Staff", batch = "All", personId = "demo_tch_1", personName = "Ananya Verma", status = "Present", demoData = true)
        )
        att.forEachIndexed { i, a -> put("attendance", "demo_att_$i", a.toCreateMap()) }

        val feeStructs = listOf(
            FeeStructureRecord(className = "Class 8th", academicSession = activeSession, frequency = "Monthly", tuitionFee = 1800, admissionFee = 1000, examFee = 200, demoData = true),
            FeeStructureRecord(className = "Class 10th", academicSession = activeSession, frequency = "Monthly", tuitionFee = 2800, admissionFee = 1500, examFee = 300, demoData = true),
            FeeStructureRecord(className = "Class 12th", academicSession = activeSession, frequency = "Quarterly", tuitionFee = 10500, admissionFee = 2000, examFee = 500, demoData = true)
        )
        feeStructs.forEachIndexed { i, fs -> put("feeStructures", "demo_fs_$i", fs.toCreateMap()) }

        val plans = listOf(
            StudentFeePlan(studentId = "demo_stu_0", studentName = "Aarav Sharma", studentCode = "OVI-2026-0001", className = "Class 10th", academicSession = activeSession, planTitle = "Monthly Tuition & Admission", frequency = "Monthly", baseAmount = 2800, admissionFee = 1500, extraCharges = 300, discountAmount = 300, concessionReason = "Early Bird Discount", totalPayable = 4300, paidAmount = 4300, dueDate = "$ym-10", demoData = true),
            StudentFeePlan(studentId = "demo_stu_1", studentName = "Diya Patel", studentCode = "OVI-2026-0002", className = "Class 10th", academicSession = activeSession, planTitle = "Monthly Tuition Fee", frequency = "Monthly", baseAmount = 2800, admissionFee = 0, extraCharges = 0, discountAmount = 0, totalPayable = 2800, paidAmount = 1500, dueDate = "2026-11-15", demoData = true),
            StudentFeePlan(studentId = "demo_stu_2", studentName = "Kabir Joshi", studentCode = "OVI-2026-0003", className = "Class 12th", academicSession = activeSession, planTitle = "Term 3 Science Batch Fee", frequency = "Quarterly", baseAmount = 10500, admissionFee = 0, extraCharges = 500, discountAmount = 1000, concessionReason = "Merit Scholarship", totalPayable = 10000, paidAmount = 10000, dueDate = "$ym-05", demoData = true),
            StudentFeePlan(studentId = "demo_stu_3", studentName = "Sneha Nair", studentCode = "OVI-2026-0004", className = "Class 12th", academicSession = activeSession, planTitle = "Term 3 Science Batch Fee", frequency = "Quarterly", baseAmount = 10500, admissionFee = 2000, extraCharges = 0, discountAmount = 0, totalPayable = 12500, paidAmount = 5000, dueDate = "2026-11-20", demoData = true)
        )
        plans.forEachIndexed { i, fp -> put("feePlans", "demo_fp_$i", fp.toCreateMap()) }

        val payments = listOf(
            FeePaymentRecord(receiptNumber = "OVI-RCP-1001", feePlanId = "demo_fp_0", studentId = "demo_stu_0", studentName = "Aarav Sharma", studentCode = "OVI-2026-0001", className = "Class 10th", amount = 4300, paymentDate = today, paymentMethod = "UPI", referenceNo = "UPI84920144", remarks = "Full admission + tuition", demoData = true),
            FeePaymentRecord(receiptNumber = "OVI-RCP-1002", feePlanId = "demo_fp_2", studentId = "demo_stu_2", studentName = "Kabir Joshi", studentCode = "OVI-2026-0003", className = "Class 12th", amount = 10000, paymentDate = today, paymentMethod = "Bank Transfer", referenceNo = "NEFT2209811", remarks = "Term 3 cleared", demoData = true),
            FeePaymentRecord(receiptNumber = "OVI-RCP-1003", feePlanId = "demo_fp_3", studentId = "demo_stu_3", studentName = "Sneha Nair", studentCode = "OVI-2026-0004", className = "Class 12th", amount = 5000, paymentDate = today, paymentMethod = "Cash", remarks = "First installment", demoData = true)
        )
        payments.forEachIndexed { i, pay -> put("feePayments", "demo_pay_$i", pay.toCreateMap()) }

        val exam = ExamRecord(title = "Pre-Board Assessment 1", examType = "Monthly Test", className = "Class 10th", academicSession = activeSession, startDate = "$ym-15", endDate = "$ym-18", subjects = listOf("Mathematics", "Science"), maxMarksPerSubject = 100, passPercent = 35, demoData = true)
        put("exams", "demo_ex_0", exam.toCreateMap())
        put("examMarks", "demo_mk_0", ExamMarkRecord(examId = "demo_ex_0", examTitle = "Pre-Board Assessment 1", studentId = "demo_stu_0", studentName = "Aarav Sharma", studentCode = "OVI-2026-0001", className = "Class 10th", subjectMarks = mapOf("Mathematics" to 92L, "Science" to 88L), maxMarksPerSubject = 100, absentFlag = false, demoData = true).toCreateMap())
        put("examMarks", "demo_mk_1", ExamMarkRecord(examId = "demo_ex_0", examTitle = "Pre-Board Assessment 1", studentId = "demo_stu_1", studentName = "Diya Patel", studentCode = "OVI-2026-0002", className = "Class 10th", subjectMarks = mapOf("Mathematics" to 85L, "Science" to 91L), maxMarksPerSubject = 100, absentFlag = false, demoData = true).toCreateMap())

        put("homework", "demo_hw_0", HomeworkRecord(title = "Quadratic Equations Exercise 4.2", className = "Class 10th", subjectName = "Mathematics", teacherName = "Ananya Verma", assignedDate = today, dueDate = "$ym-10", instructions = "Solve questions 1 to 12 in coaching register.", completedStudentIds = listOf("demo_stu_0"), status = "Open", demoData = true).toCreateMap())
        put("studyMaterials", "demo_mat_0", StudyMaterialRecord(title = "Electromagnetism Quick Formula Sheet", category = "Notes", className = "Class 12th", subjectName = "Physics", description = "Complete derivations and board numericals.", fileName = "physics_em_notes.pdf", uploadedBy = "Dr. Rajesh Kulkarni", uploadDate = today, demoData = true).toCreateMap())
        put("libraryBooks", "demo_bk_0", LibraryBookRecord(title = "Concepts of Physics Vol. 1", author = "H.C. Verma", isbn = "978-8177091878", category = "Physics", className = "Class 12th", shelfLocation = "Rack A-2", totalCopies = 6, availableCopies = 5, demoData = true).toCreateMap())
        put("libraryIssues", "demo_iss_0", LibraryIssueRecord(bookId = "demo_bk_0", bookTitle = "Concepts of Physics Vol. 1", borrowerType = "Student", borrowerId = "demo_stu_2", borrowerName = "Kabir Joshi", issueDate = today, dueDate = "$ym-20", status = "Issued", demoData = true).toCreateMap())
        val todayName = InstituteAnalytics.todayDayOfWeek()
        put("timetable", "demo_tt_0", TimetableEntryRecord(dayOfWeek = todayName, startTime = "08:00", endTime = "09:15", className = "Class 10th", batch = "Morning", subjectName = "Mathematics", teacherId = "demo_tch_1", teacherName = "Ananya Verma", classroom = "Room 201", status = "Scheduled", demoData = true).toCreateMap())
        put("timetable", "demo_tt_1", TimetableEntryRecord(dayOfWeek = todayName, startTime = "09:30", endTime = "10:45", className = "Class 12th", batch = "Morning", subjectName = "Physics", teacherId = "demo_tch_0", teacherName = "Dr. Rajesh Kulkarni", classroom = "Hall 301", status = "Scheduled", demoData = true).toCreateMap())
        put("calendarEvents", "demo_ev_0", CalendarEventRecord(title = "Pre-Board Revision Workshop", eventType = "Academic Date", date = "$ym-12", className = "Class 10th", description = "Full syllabus doubt-clearing session.", demoData = true).toCreateMap())
        put("announcements", "demo_ann_0", AnnouncementRecord(title = "Parent-Teacher Review Meeting", category = "General", targetClass = "All Classes", message = "PTM for reviewing Pre-Board progress will be held this Saturday from 10:00 AM to 1:00 PM at OK Vision Institute.", publishedDate = today, whatsappReadyText = "*OK Vision Institute*\n[General • All Classes]\n*Parent-Teacher Review Meeting*\n\nPTM for reviewing Pre-Board progress will be held this Saturday from 10:00 AM to 1:00 PM.", demoData = true).toCreateMap())
        put("expenses", "demo_exp_0", ExpenseRecord(title = "Institute Premises Rent", category = "Rent", amount = 18000, expenseDate = today, paymentMethod = "Bank Transfer", paidTo = "Academic Plaza Estates", referenceNo = "IMPS77812", demoData = true).toCreateMap())
        put("expenses", "demo_exp_1", ExpenseRecord(title = "Electricity & Backup Bill", category = "Electricity", amount = 3400, expenseDate = today, paymentMethod = "UPI", paidTo = "State Power Utility", demoData = true).toCreateMap())
        put("inventory", "demo_inv_0", InventoryItemRecord(name = "Classroom Student Desks (Dual)", category = "Desks & Chairs", quantity = 35, unitCost = 2400, purchaseDate = "2025-03-15", vendor = "Bharat Furniture Works", condition = "Good", location = "Rooms 104 & 201", maintenanceHistory = listOf("2026-04-01: Annual polish & screw tightening"), demoData = true).toCreateMap())
    }

    override suspend fun clearDemoData(): Result<Int> = mutateStore { store ->
        var removed = 0
        for (col in DATA_COLLECTIONS) {
            val map = store[col] ?: continue
            val demoIds = map.entries.filter { it.value.optBoolean("demoData", false) }.map { it.key }
            demoIds.forEach {
                map.remove(it)
                removed++
            }
        }
        removed
    }

    override suspend fun exportFullBackupJson(): Result<String> = try {
        val json = serializeSnapshot(state.value).toString(2)
        Result.success(json)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun restoreBackupJson(jsonText: String): Result<Int> = mutateStore { store ->
        val root = JSONObject(jsonText)
        var count = 0
        for (col in ALL_COLLECTIONS) {
            val arr = root.optJSONArray(col) ?: continue
            val colMap = store.getOrPut(col) { LinkedHashMap() }
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val rawId = obj.optString("_docId")
                val docId = if (rawId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) rawId else UUID.randomUUID().toString()
                colMap[docId] = cloneWithoutMeta(obj)
                count++
            }
        }
        count
    }

    // ---- Serialization Helpers ----

    private fun mapToJson(payload: Map<String, Any>): JSONObject {
        val obj = JSONObject()
        mergePayloadInto(obj, payload)
        return obj
    }

    private fun mergePayloadInto(target: JSONObject, payload: Map<String, Any>) {
        payload.forEach { (k, v) ->
            if (k == "createdAt" || k == "updatedAt" || v is FieldValue) return@forEach
            target.put(k, kotlinToJson(v))
        }
    }

    private fun kotlinToJson(value: Any?): Any? = when (value) {
        null -> JSONObject.NULL
        is FieldValue -> null
        is List<*> -> JSONArray().apply { value.forEach { put(kotlinToJson(it)) } }
        is Map<*, *> -> JSONObject().apply {
            value.forEach { (k, v) ->
                if (k != null && v !is FieldValue) put(k.toString(), kotlinToJson(v))
            }
        }
        else -> value
    }

    private fun cloneWithoutMeta(source: JSONObject): JSONObject {
        val copy = JSONObject()
        val keys = source.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k == "_docId" || k == "createdAt" || k == "updatedAt") continue
            copy.put(k, source.opt(k))
        }
        return copy
    }

    private fun JSONObject.str(key: String, default: String = ""): String {
        val raw = opt(key)
        return if (raw == null || raw == JSONObject.NULL) default else raw.toString()
    }

    private fun JSONObject.lng(key: String, default: Long = 0L): Long {
        val raw = opt(key)
        return when (raw) {
            is Number -> raw.toLong()
            is String -> raw.toLongOrNull() ?: default
            else -> default
        }
    }

    private fun JSONObject.bool(key: String, default: Boolean = false): Boolean =
        optBoolean(key, default)

    private fun JSONObject.strList(key: String, default: List<String> = emptyList()): List<String> {
        val arr = optJSONArray(key) ?: return default
        return (0 until arr.length()).mapNotNull { i ->
            val v = arr.opt(i)
            if (v == null || v == JSONObject.NULL) null else v.toString()
        }
    }

    private fun JSONObject.longMap(key: String): Map<String, Long> {
        val obj = optJSONObject(key) ?: return emptyMap()
        return buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                put(k, obj.lng(k, 0L))
            }
        }
    }

    // ---- Model Mappers ----

    private fun JSONObject.toInstituteSettings(id: String) = InstituteSettings(
        id = id,
        instituteName = str("instituteName", "OK Vision Institute"),
        logoUri = str("logoUri"),
        address = str("address", "Station Road, Academic Plaza, India"),
        phone = str("phone"),
        email = str("email"),
        activeSession = str("activeSession", "2026-27"),
        sessions = strList("sessions", listOf("2025-26", "2026-27", "2027-28")),
        receiptPrefix = str("receiptPrefix", "OVI-RCP"),
        receiptFooter = str("receiptFooter", "Thank you for choosing OK Vision Institute. Fees once paid are non-refundable."),
        idCardSubtitle = str("idCardSubtitle", "Classes 1st to 12th • Coaching Excellence"),
        attendanceThreshold = lng("attendanceThreshold", 75L),
        notifyFees = bool("notifyFees", true),
        notifyAttendance = bool("notifyAttendance", true),
        notifyExams = bool("notifyExams", true),
        currencySymbol = str("currencySymbol", "₹"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toSchoolClass(id: String) = SchoolClass(
        id = id,
        name = str("name"),
        gradeNumber = lng("gradeNumber", 1L),
        sections = strList("sections", listOf("A")),
        batches = strList("batches", listOf("Morning", "Evening")),
        classroom = str("classroom"),
        academicSession = str("academicSession", "2026-27"),
        classTeacherName = str("classTeacherName"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toSubjectRecord(id: String) = SubjectRecord(
        id = id,
        name = str("name"),
        code = str("code"),
        className = str("className"),
        teacherId = str("teacherId"),
        teacherName = str("teacherName"),
        maxMarks = lng("maxMarks", 100L),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toStudentRecord(id: String) = StudentRecord(
        id = id,
        studentCode = str("studentCode"),
        fullName = str("fullName"),
        dob = str("dob"),
        gender = str("gender", "Male"),
        phone = str("phone"),
        email = str("email"),
        photoUri = str("photoUri"),
        fatherName = str("fatherName"),
        motherName = str("motherName"),
        guardianPhone = str("guardianPhone"),
        address = str("address"),
        emergencyContact = str("emergencyContact"),
        className = str("className", "Class 10th"),
        section = str("section", "A"),
        batch = str("batch", "Morning"),
        admissionDate = str("admissionDate"),
        academicSession = str("academicSession", "2026-27"),
        subjects = strList("subjects"),
        assignedTeacher = str("assignedTeacher"),
        status = str("status", "Active"),
        admissionHistory = strList("admissionHistory"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toTeacherRecord(id: String) = TeacherRecord(
        id = id,
        employeeCode = str("employeeCode"),
        fullName = str("fullName"),
        phone = str("phone"),
        email = str("email"),
        photoUri = str("photoUri"),
        qualification = str("qualification"),
        specialization = str("specialization"),
        assignedSubjects = strList("assignedSubjects"),
        assignedClasses = strList("assignedClasses"),
        joiningDate = str("joiningDate"),
        monthlySalary = lng("monthlySalary", 0L),
        status = str("status", "Active"),
        performanceNotes = str("performanceNotes"),
        roleName = str("roleName", "Faculty"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toStaffLeaveRecord(id: String) = StaffLeaveRecord(
        id = id,
        teacherId = str("teacherId"),
        teacherName = str("teacherName"),
        fromDate = str("fromDate"),
        toDate = str("toDate"),
        reason = str("reason"),
        status = str("status", "Pending"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toStaffRoleRecord(id: String) = StaffRoleRecord(
        id = id,
        roleName = str("roleName"),
        description = str("description"),
        permissions = strList("permissions"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toAttendanceRecord(id: String) = AttendanceRecord(
        id = id,
        targetType = str("targetType", "Student"),
        date = str("date"),
        className = str("className"),
        batch = str("batch"),
        personId = str("personId"),
        personName = str("personName"),
        status = str("status", "Present"),
        remarks = str("remarks"),
        editHistory = strList("editHistory"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toFeeStructureRecord(id: String) = FeeStructureRecord(
        id = id,
        className = str("className"),
        academicSession = str("academicSession", "2026-27"),
        frequency = str("frequency", "Monthly"),
        tuitionFee = lng("tuitionFee", 0L),
        admissionFee = lng("admissionFee", 0L),
        examFee = lng("examFee", 0L),
        otherFee = lng("otherFee", 0L),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toStudentFeePlan(id: String) = StudentFeePlan(
        id = id,
        studentId = str("studentId"),
        studentName = str("studentName"),
        studentCode = str("studentCode"),
        className = str("className"),
        academicSession = str("academicSession", "2026-27"),
        planTitle = str("planTitle"),
        frequency = str("frequency", "Monthly"),
        baseAmount = lng("baseAmount", 0L),
        admissionFee = lng("admissionFee", 0L),
        extraCharges = lng("extraCharges", 0L),
        discountAmount = lng("discountAmount", 0L),
        concessionReason = str("concessionReason"),
        totalPayable = lng("totalPayable", 0L),
        paidAmount = lng("paidAmount", 0L),
        dueDate = str("dueDate"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toFeePaymentRecord(id: String) = FeePaymentRecord(
        id = id,
        receiptNumber = str("receiptNumber"),
        feePlanId = str("feePlanId"),
        studentId = str("studentId"),
        studentName = str("studentName"),
        studentCode = str("studentCode"),
        className = str("className"),
        amount = lng("amount", 0L),
        paymentDate = str("paymentDate"),
        paymentMethod = str("paymentMethod", "UPI"),
        referenceNo = str("referenceNo"),
        remarks = str("remarks"),
        collectedBy = str("collectedBy", "Institute Admin"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toExamRecord(id: String) = ExamRecord(
        id = id,
        title = str("title"),
        examType = str("examType", "Unit Test"),
        className = str("className"),
        academicSession = str("academicSession", "2026-27"),
        startDate = str("startDate"),
        endDate = str("endDate"),
        subjects = strList("subjects"),
        maxMarksPerSubject = lng("maxMarksPerSubject", 100L),
        passPercent = lng("passPercent", 35L),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toExamMarkRecord(id: String) = ExamMarkRecord(
        id = id,
        examId = str("examId"),
        examTitle = str("examTitle"),
        studentId = str("studentId"),
        studentName = str("studentName"),
        studentCode = str("studentCode"),
        className = str("className"),
        subjectMarks = longMap("subjectMarks"),
        maxMarksPerSubject = lng("maxMarksPerSubject", 100L),
        absentFlag = bool("absentFlag", false),
        remarks = str("remarks"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toHomeworkRecord(id: String) = HomeworkRecord(
        id = id,
        title = str("title"),
        className = str("className"),
        subjectName = str("subjectName"),
        teacherName = str("teacherName"),
        assignedDate = str("assignedDate"),
        dueDate = str("dueDate"),
        instructions = str("instructions"),
        attachmentName = str("attachmentName"),
        attachmentUri = str("attachmentUri"),
        completedStudentIds = strList("completedStudentIds"),
        status = str("status", "Open"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toStudyMaterialRecord(id: String) = StudyMaterialRecord(
        id = id,
        title = str("title"),
        category = str("category", "Notes"),
        className = str("className"),
        subjectName = str("subjectName"),
        description = str("description"),
        fileName = str("fileName"),
        fileUri = str("fileUri"),
        uploadedBy = str("uploadedBy", "Institute Admin"),
        uploadDate = str("uploadDate"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toLibraryBookRecord(id: String) = LibraryBookRecord(
        id = id,
        title = str("title"),
        author = str("author"),
        isbn = str("isbn"),
        category = str("category", "Textbook"),
        className = str("className", "All Classes"),
        shelfLocation = str("shelfLocation"),
        totalCopies = lng("totalCopies", 1L),
        availableCopies = lng("availableCopies", 1L),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toLibraryIssueRecord(id: String) = LibraryIssueRecord(
        id = id,
        bookId = str("bookId"),
        bookTitle = str("bookTitle"),
        borrowerType = str("borrowerType", "Student"),
        borrowerId = str("borrowerId"),
        borrowerName = str("borrowerName"),
        issueDate = str("issueDate"),
        dueDate = str("dueDate"),
        returnDate = str("returnDate"),
        status = str("status", "Issued"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toTimetableEntryRecord(id: String) = TimetableEntryRecord(
        id = id,
        dayOfWeek = str("dayOfWeek", "Monday"),
        startTime = str("startTime", "08:00"),
        endTime = str("endTime", "09:00"),
        className = str("className"),
        batch = str("batch", "Morning"),
        subjectName = str("subjectName"),
        teacherId = str("teacherId"),
        teacherName = str("teacherName"),
        classroom = str("classroom"),
        status = str("status", "Scheduled"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toCalendarEventRecord(id: String) = CalendarEventRecord(
        id = id,
        title = str("title"),
        eventType = str("eventType", "Event"),
        date = str("date"),
        endDate = str("endDate"),
        className = str("className", "All Classes"),
        description = str("description"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toAnnouncementRecord(id: String) = AnnouncementRecord(
        id = id,
        title = str("title"),
        category = str("category", "General"),
        targetClass = str("targetClass", "All Classes"),
        message = str("message"),
        publishedDate = str("publishedDate"),
        whatsappReadyText = str("whatsappReadyText"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toExpenseRecord(id: String) = ExpenseRecord(
        id = id,
        title = str("title"),
        category = str("category", "Other"),
        amount = lng("amount", 0L),
        expenseDate = str("expenseDate"),
        paymentMethod = str("paymentMethod", "UPI"),
        paidTo = str("paidTo"),
        referenceNo = str("referenceNo"),
        notes = str("notes"),
        demoData = bool("demoData", false)
    )

    private fun JSONObject.toInventoryItemRecord(id: String) = InventoryItemRecord(
        id = id,
        name = str("name"),
        category = str("category", "Furniture"),
        quantity = lng("quantity", 1L),
        unitCost = lng("unitCost", 0L),
        purchaseDate = str("purchaseDate"),
        vendor = str("vendor"),
        condition = str("condition", "Good"),
        location = str("location"),
        maintenanceHistory = strList("maintenanceHistory"),
        demoData = bool("demoData", false)
    )

    companion object {
        private const val TAG = "LocalInstituteRepo"
        private const val STORE_FILE_NAME = "ok_vision_local_store.json"

        private val DATA_COLLECTIONS = listOf(
            "classes", "subjects", "students", "teachers", "staffLeaves", "staffRoles",
            "attendance", "feeStructures", "feePlans", "feePayments", "exams", "examMarks",
            "homework", "studyMaterials", "libraryBooks", "libraryIssues", "timetable",
            "calendarEvents", "announcements", "expenses", "inventory"
        )

        private val ALL_COLLECTIONS = listOf("settings") + DATA_COLLECTIONS
    }
}
