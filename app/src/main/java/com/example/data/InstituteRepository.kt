package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class InstituteRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : InstituteDataStore {
    // Convenience constructor resolving the provisioned named database ID (NEVER (default))
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Admin must be signed in with Google before accessing Firestore.")

    private fun userCol(uid: String, name: String) =
        db.collection("users").document(uid).collection(name)

    private inline fun <reified T> observeCollection(
        userId: String,
        collectionName: String
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "users/$uid/$collectionName"
        emitAll(
            userCol(uid, collectionName)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeSettings(userId: String): Flow<InstituteSettings> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "users/$uid/settings/institute"
        emitAll(
            userCol(uid, "settings").document("institute")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(InstituteSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: InstituteSettings()
                    } else {
                        InstituteSettings()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeClasses(userId: String): Flow<List<SchoolClass>> = observeCollection(userId, "classes")
    override fun observeSubjects(userId: String): Flow<List<SubjectRecord>> = observeCollection(userId, "subjects")
    override fun observeStudents(userId: String): Flow<List<StudentRecord>> = observeCollection(userId, "students")
    override fun observeTeachers(userId: String): Flow<List<TeacherRecord>> = observeCollection(userId, "teachers")
    override fun observeStaffLeaves(userId: String): Flow<List<StaffLeaveRecord>> = observeCollection(userId, "staffLeaves")
    override fun observeStaffRoles(userId: String): Flow<List<StaffRoleRecord>> = observeCollection(userId, "staffRoles")
    override fun observeAttendance(userId: String): Flow<List<AttendanceRecord>> = observeCollection(userId, "attendance")
    override fun observeFeeStructures(userId: String): Flow<List<FeeStructureRecord>> = observeCollection(userId, "feeStructures")
    override fun observeFeePlans(userId: String): Flow<List<StudentFeePlan>> = observeCollection(userId, "feePlans")
    override fun observeFeePayments(userId: String): Flow<List<FeePaymentRecord>> = observeCollection(userId, "feePayments")
    override fun observeExams(userId: String): Flow<List<ExamRecord>> = observeCollection(userId, "exams")
    override fun observeExamMarks(userId: String): Flow<List<ExamMarkRecord>> = observeCollection(userId, "examMarks")
    override fun observeHomework(userId: String): Flow<List<HomeworkRecord>> = observeCollection(userId, "homework")
    override fun observeStudyMaterials(userId: String): Flow<List<StudyMaterialRecord>> = observeCollection(userId, "studyMaterials")
    override fun observeLibraryBooks(userId: String): Flow<List<LibraryBookRecord>> = observeCollection(userId, "libraryBooks")
    override fun observeLibraryIssues(userId: String): Flow<List<LibraryIssueRecord>> = observeCollection(userId, "libraryIssues")
    override fun observeTimetable(userId: String): Flow<List<TimetableEntryRecord>> = observeCollection(userId, "timetable")
    override fun observeCalendarEvents(userId: String): Flow<List<CalendarEventRecord>> = observeCollection(userId, "calendarEvents")
    override fun observeAnnouncements(userId: String): Flow<List<AnnouncementRecord>> = observeCollection(userId, "announcements")
    override fun observeExpenses(userId: String): Flow<List<ExpenseRecord>> = observeCollection(userId, "expenses")
    override fun observeInventory(userId: String): Flow<List<InventoryItemRecord>> = observeCollection(userId, "inventory")

    // ---- Generic Safe CRUD Helpers ----

    override suspend fun createDoc(collectionName: String, payload: Map<String, Any>, customId: String?): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$collectionName"
        return try {
            val uid = requireUserId()
            val ref = if (customId.isNullOrBlank()) {
                userCol(uid, collectionName).document()
            } else {
                userCol(uid, collectionName).document(customId)
            }
            docPath = ref.path
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateDoc(collectionName: String, docId: String, payload: Map<String, Any>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$collectionName/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val ref = userCol(uid, collectionName).document(docId)
            docPath = ref.path
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteDoc(collectionName: String, docId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$collectionName/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val ref = userCol(uid, collectionName).document(docId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveSettings(settings: InstituteSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/institute"
        return try {
            val uid = requireUserId()
            val ref = userCol(uid, "settings").document("institute")
            docPath = ref.path
            val exists = ref.get().await().exists()
            if (exists) {
                ref.update(settings.toUpdateMap()).await()
            } else {
                ref.set(settings.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // Atomic fee payment recording + plan balance increment (manual payments only)
    override suspend fun recordFeePayment(
        payment: FeePaymentRecord,
        plan: StudentFeePlan
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/feePayments"
        return try {
            val uid = requireUserId()
            require(payment.amount > 0L) { "Payment amount must be greater than zero." }
            val payRef = userCol(uid, "feePayments").document()
            val planRef = userCol(uid, "feePlans").document(plan.id)
            path = payRef.path
            val batch = db.batch()
            batch.set(payRef, payment.toCreateMap())
            batch.update(
                planRef,
                mapOf(
                    "paidAmount" to (plan.paidAmount + payment.amount).coerceAtMost(10_000_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(payRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // Issue library book + decrement availableCopies atomically
    override suspend fun issueLibraryBook(book: LibraryBookRecord, issue: LibraryIssueRecord): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/libraryIssues"
        return try {
            val uid = requireUserId()
            require(book.availableCopies > 0L) { "No copies available to issue." }
            val issueRef = userCol(uid, "libraryIssues").document()
            val bookRef = userCol(uid, "libraryBooks").document(book.id)
            path = issueRef.path
            val batch = db.batch()
            batch.set(issueRef, issue.toCreateMap())
            batch.update(
                bookRef,
                mapOf(
                    "availableCopies" to (book.availableCopies - 1L).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // Return library book + increment availableCopies atomically
    override suspend fun returnLibraryBook(issue: LibraryIssueRecord, book: LibraryBookRecord?, returnDate: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/libraryIssues/${issue.id}"
        return try {
            val uid = requireUserId()
            val issueRef = userCol(uid, "libraryIssues").document(issue.id)
            path = issueRef.path
            val batch = db.batch()
            batch.update(
                issueRef,
                mapOf(
                    "status" to "Returned",
                    "returnDate" to returnDate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (book != null) {
                val bookRef = userCol(uid, "libraryBooks").document(book.id)
                batch.update(
                    bookRef,
                    mapOf(
                        "availableCopies" to (book.availableCopies + 1L).coerceAtMost(book.totalCopies),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // Batch-save daily attendance with edit history audit trail
    override suspend fun saveAttendanceBatch(records: List<Pair<String?, AttendanceRecord>>): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attendance"
        return try {
            val uid = requireUserId()
            records.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (existingId, rec) ->
                    if (existingId.isNullOrBlank()) {
                        val ref = userCol(uid, "attendance").document()
                        batch.set(ref, rec.toCreateMap())
                    } else {
                        val ref = userCol(uid, "attendance").document(existingId)
                        batch.update(ref, rec.toUpdateMap())
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // Batch promote active students from one class to the next class/session
    override suspend fun promoteStudents(
        students: List<StudentRecord>,
        nextClass: String,
        nextSession: String,
        today: String
    ): Result<Int> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/students"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            students.forEach { st ->
                val ref = userCol(uid, "students").document(st.id)
                val newStatus = if (nextClass == "Graduated") "Completed" else "Active"
                val newClass = if (nextClass == "Graduated") st.className else nextClass
                val history = (st.admissionHistory + "$today: Promoted from ${st.className} to $nextClass ($nextSession)").takeLast(40)
                batch.update(
                    ref,
                    mapOf(
                        "className" to newClass,
                        "academicSession" to nextSession,
                        "status" to newStatus,
                        "admissionHistory" to history,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(students.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Clearly Labeled Demo Dataset Seeder & Complete Cleaner ----

    override suspend fun loadDemoData(today: String, activeSession: String): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/demoSeed"
        return try {
            val uid = requireUserId()
            val ym = today.take(7)
            val batch = db.batch()

            // Classes
            val classes = listOf(
                SchoolClass(name = "Class 8th", gradeNumber = 8, sections = listOf("A"), batches = listOf("Morning", "Evening"), classroom = "Room 104", academicSession = activeSession, classTeacherName = "Ananya Verma", demoData = true),
                SchoolClass(name = "Class 10th", gradeNumber = 10, sections = listOf("A", "B"), batches = listOf("Morning", "Evening"), classroom = "Room 201", academicSession = activeSession, classTeacherName = "Dr. Rajesh Kulkarni", demoData = true),
                SchoolClass(name = "Class 12th", gradeNumber = 12, sections = listOf("Science", "Commerce"), batches = listOf("Morning", "Afternoon"), classroom = "Hall 301", academicSession = activeSession, classTeacherName = "Vikram Deshmukh", demoData = true)
            )
            classes.forEachIndexed { i, c -> batch.set(userCol(uid, "classes").document("demo_cls_$i"), c.toCreateMap()) }

            // Teachers
            val teachers = listOf(
                TeacherRecord(employeeCode = "OVI-T01", fullName = "Dr. Rajesh Kulkarni", phone = "9820112233", email = "rajesh@okvision.edu", qualification = "Ph.D. Physics", specialization = "Board & JEE Physics", assignedSubjects = listOf("Physics", "Science"), assignedClasses = listOf("Class 10th", "Class 12th"), joiningDate = "2024-04-01", monthlySalary = 42000, status = "Active", performanceNotes = "Consistently high Class 12th board scores.", roleName = "Senior Faculty", demoData = true),
                TeacherRecord(employeeCode = "OVI-T02", fullName = "Ananya Verma", phone = "9820445566", email = "ananya@okvision.edu", qualification = "M.Sc. Mathematics", specialization = "Algebra & Calculus", assignedSubjects = listOf("Mathematics"), assignedClasses = listOf("Class 8th", "Class 10th", "Class 12th"), joiningDate = "2025-04-10", monthlySalary = 36000, status = "Active", performanceNotes = "Leads weekly math Olympiad drills.", roleName = "Faculty", demoData = true),
                TeacherRecord(employeeCode = "OVI-T03", fullName = "Vikram Deshmukh", phone = "9820778899", email = "vikram@okvision.edu", qualification = "M.Sc. Chemistry", specialization = "Organic & Physical Chemistry", assignedSubjects = listOf("Chemistry", "Science"), assignedClasses = listOf("Class 10th", "Class 12th"), joiningDate = "2025-06-01", monthlySalary = 34000, status = "Active", performanceNotes = "Strong lab concept demos.", roleName = "Faculty", demoData = true)
            )
            teachers.forEachIndexed { i, t -> batch.set(userCol(uid, "teachers").document("demo_tch_$i"), t.toCreateMap()) }

            // Subjects
            val subjects = listOf(
                SubjectRecord(name = "Mathematics", code = "MTH-10", className = "Class 10th", teacherId = "demo_tch_1", teacherName = "Ananya Verma", maxMarks = 100, demoData = true),
                SubjectRecord(name = "Science", code = "SCI-10", className = "Class 10th", teacherId = "demo_tch_0", teacherName = "Dr. Rajesh Kulkarni", maxMarks = 100, demoData = true),
                SubjectRecord(name = "Physics", code = "PHY-12", className = "Class 12th", teacherId = "demo_tch_0", teacherName = "Dr. Rajesh Kulkarni", maxMarks = 100, demoData = true),
                SubjectRecord(name = "Chemistry", code = "CHM-12", className = "Class 12th", teacherId = "demo_tch_2", teacherName = "Vikram Deshmukh", maxMarks = 100, demoData = true),
                SubjectRecord(name = "Mathematics", code = "MTH-08", className = "Class 8th", teacherId = "demo_tch_1", teacherName = "Ananya Verma", maxMarks = 100, demoData = true)
            )
            subjects.forEachIndexed { i, s -> batch.set(userCol(uid, "subjects").document("demo_sub_$i"), s.toCreateMap()) }

            // Staff Roles
            val roles = listOf(
                StaffRoleRecord(roleName = "Institute Admin", description = "Full control over academics, fees, accounting, and settings.", permissions = listOf("students.all", "fees.all", "attendance.all", "exams.all", "expenses.all", "settings.all"), demoData = true),
                StaffRoleRecord(roleName = "Senior Faculty", description = "Attendance, homework, study materials, and exam marks.", permissions = listOf("attendance.write", "homework.write", "materials.write", "exams.write"), demoData = true),
                StaffRoleRecord(roleName = "Front Desk Coordinator", description = "Admissions, student directory, and fee receipt collection.", permissions = listOf("students.write", "admissions.write", "fees.collect"), demoData = true)
            )
            roles.forEachIndexed { i, r -> batch.set(userCol(uid, "staffRoles").document("demo_role_$i"), r.toCreateMap()) }

            // Students
            val students = listOf(
                StudentRecord(studentCode = "OVI-2026-0001", fullName = "Aarav Sharma", dob = "2011-03-18", gender = "Male", phone = "9810011223", email = "aarav@example.com", fatherName = "Suresh Sharma", motherName = "Kavita Sharma", guardianPhone = "9810011223", address = "14 Civil Lines, Sector 4", emergencyContact = "9810011224", className = "Class 10th", section = "A", batch = "Morning", admissionDate = "$ym-01", academicSession = activeSession, subjects = listOf("Mathematics", "Science"), assignedTeacher = "Dr. Rajesh Kulkarni", status = "Active", admissionHistory = listOf("$ym-01: Admitted to Class 10th (Morning)"), demoData = true),
                StudentRecord(studentCode = "OVI-2026-0002", fullName = "Diya Patel", dob = "2011-08-24", gender = "Female", phone = "9810033445", email = "diya@example.com", fatherName = "Manoj Patel", motherName = "Meera Patel", guardianPhone = "9810033445", address = "22 Green Park Avenue", emergencyContact = "9810033446", className = "Class 10th", section = "A", batch = "Morning", admissionDate = "2026-04-06", academicSession = activeSession, subjects = listOf("Mathematics", "Science"), assignedTeacher = "Ananya Verma", status = "Active", admissionHistory = listOf("2026-04-06: Admitted to Class 10th (Morning)"), demoData = true),
                StudentRecord(studentCode = "OVI-2026-0003", fullName = "Kabir Joshi", dob = "2009-01-12", gender = "Male", phone = "9810055667", fatherName = "Nitin Joshi", motherName = "Pooja Joshi", guardianPhone = "9810055667", address = "7B Shastri Nagar", emergencyContact = "9810055668", className = "Class 12th", section = "Science", batch = "Morning", admissionDate = "2026-04-03", academicSession = activeSession, subjects = listOf("Physics", "Chemistry", "Mathematics"), assignedTeacher = "Dr. Rajesh Kulkarni", status = "Active", admissionHistory = listOf("2026-04-03: Promoted to Class 12th Science"), demoData = true),
                StudentRecord(studentCode = "OVI-2026-0004", fullName = "Sneha Nair", dob = "2009-11-05", gender = "Female", phone = "9810077889", fatherName = "Ramesh Nair", motherName = "Lakshmi Nair", guardianPhone = "9810077889", address = "45 Lakeview Residency", emergencyContact = "9810077890", className = "Class 12th", section = "Science", batch = "Afternoon", admissionDate = "$ym-01", academicSession = activeSession, subjects = listOf("Physics", "Chemistry"), assignedTeacher = "Vikram Deshmukh", status = "Active", admissionHistory = listOf("$ym-01: Admitted to Class 12th Science"), demoData = true),
                StudentRecord(studentCode = "OVI-2026-0005", fullName = "Vihaan Gupta", dob = "2013-06-30", gender = "Male", phone = "9810099001", fatherName = "Deepak Gupta", motherName = "Ritu Gupta", guardianPhone = "9810099001", address = "9 Model Town", emergencyContact = "9810099002", className = "Class 8th", section = "A", batch = "Evening", admissionDate = "2026-04-12", academicSession = activeSession, subjects = listOf("Mathematics"), assignedTeacher = "Ananya Verma", status = "Active", admissionHistory = listOf("2026-04-12: Admitted to Class 8th (Evening)"), demoData = true)
            )
            students.forEachIndexed { i, st -> batch.set(userCol(uid, "students").document("demo_stu_$i"), st.toCreateMap()) }

            // Today's Attendance
            val att = listOf(
                AttendanceRecord(targetType = "Student", date = today, className = "Class 10th", batch = "Morning", personId = "demo_stu_0", personName = "Aarav Sharma", status = "Present", demoData = true),
                AttendanceRecord(targetType = "Student", date = today, className = "Class 10th", batch = "Morning", personId = "demo_stu_1", personName = "Diya Patel", status = "Present", demoData = true),
                AttendanceRecord(targetType = "Student", date = today, className = "Class 12th", batch = "Morning", personId = "demo_stu_2", personName = "Kabir Joshi", status = "Present", demoData = true),
                AttendanceRecord(targetType = "Student", date = today, className = "Class 12th", batch = "Afternoon", personId = "demo_stu_3", personName = "Sneha Nair", status = "Leave", remarks = "Medical appointment", demoData = true),
                AttendanceRecord(targetType = "Student", date = today, className = "Class 8th", batch = "Evening", personId = "demo_stu_4", personName = "Vihaan Gupta", status = "Absent", demoData = true),
                AttendanceRecord(targetType = "Staff", date = today, className = "Staff", batch = "All", personId = "demo_tch_0", personName = "Dr. Rajesh Kulkarni", status = "Present", demoData = true),
                AttendanceRecord(targetType = "Staff", date = today, className = "Staff", batch = "All", personId = "demo_tch_1", personName = "Ananya Verma", status = "Present", demoData = true)
            )
            att.forEachIndexed { i, a -> batch.set(userCol(uid, "attendance").document("demo_att_$i"), a.toCreateMap()) }

            // Fee Structures
            val feeStructs = listOf(
                FeeStructureRecord(className = "Class 8th", academicSession = activeSession, frequency = "Monthly", tuitionFee = 1800, admissionFee = 1000, examFee = 200, demoData = true),
                FeeStructureRecord(className = "Class 10th", academicSession = activeSession, frequency = "Monthly", tuitionFee = 2800, admissionFee = 1500, examFee = 300, demoData = true),
                FeeStructureRecord(className = "Class 12th", academicSession = activeSession, frequency = "Quarterly", tuitionFee = 10500, admissionFee = 2000, examFee = 500, demoData = true)
            )
            feeStructs.forEachIndexed { i, fs -> batch.set(userCol(uid, "feeStructures").document("demo_fs_$i"), fs.toCreateMap()) }

            // Student Fee Plans & Payments
            val plans = listOf(
                StudentFeePlan(studentId = "demo_stu_0", studentName = "Aarav Sharma", studentCode = "OVI-2026-0001", className = "Class 10th", academicSession = activeSession, planTitle = "Monthly Tuition & Admission", frequency = "Monthly", baseAmount = 2800, admissionFee = 1500, extraCharges = 300, discountAmount = 300, concessionReason = "Early Bird Discount", totalPayable = 4300, paidAmount = 4300, dueDate = "$ym-10", demoData = true),
                StudentFeePlan(studentId = "demo_stu_1", studentName = "Diya Patel", studentCode = "OVI-2026-0002", className = "Class 10th", academicSession = activeSession, planTitle = "Monthly Tuition Fee", frequency = "Monthly", baseAmount = 2800, admissionFee = 0, extraCharges = 0, discountAmount = 0, totalPayable = 2800, paidAmount = 1500, dueDate = "2026-11-15", demoData = true),
                StudentFeePlan(studentId = "demo_stu_2", studentName = "Kabir Joshi", studentCode = "OVI-2026-0003", className = "Class 12th", academicSession = activeSession, planTitle = "Term 3 Science Batch Fee", frequency = "Quarterly", baseAmount = 10500, admissionFee = 0, extraCharges = 500, discountAmount = 1000, concessionReason = "Merit Scholarship", totalPayable = 10000, paidAmount = 10000, dueDate = "$ym-05", demoData = true),
                StudentFeePlan(studentId = "demo_stu_3", studentName = "Sneha Nair", studentCode = "OVI-2026-0004", className = "Class 12th", academicSession = activeSession, planTitle = "Term 3 Science Batch Fee", frequency = "Quarterly", baseAmount = 10500, admissionFee = 2000, extraCharges = 0, discountAmount = 0, totalPayable = 12500, paidAmount = 5000, dueDate = "2026-11-20", demoData = true)
            )
            plans.forEachIndexed { i, fp -> batch.set(userCol(uid, "feePlans").document("demo_fp_$i"), fp.toCreateMap()) }

            val payments = listOf(
                FeePaymentRecord(receiptNumber = "OVI-RCP-1001", feePlanId = "demo_fp_0", studentId = "demo_stu_0", studentName = "Aarav Sharma", studentCode = "OVI-2026-0001", className = "Class 10th", amount = 4300, paymentDate = today, paymentMethod = "UPI", referenceNo = "UPI84920144", remarks = "Full admission + tuition", demoData = true),
                FeePaymentRecord(receiptNumber = "OVI-RCP-1002", feePlanId = "demo_fp_2", studentId = "demo_stu_2", studentName = "Kabir Joshi", studentCode = "OVI-2026-0003", className = "Class 12th", amount = 10000, paymentDate = today, paymentMethod = "Bank Transfer", referenceNo = "NEFT2209811", remarks = "Term 3 cleared", demoData = true),
                FeePaymentRecord(receiptNumber = "OVI-RCP-1003", feePlanId = "demo_fp_3", studentId = "demo_stu_3", studentName = "Sneha Nair", studentCode = "OVI-2026-0004", className = "Class 12th", amount = 5000, paymentDate = today, paymentMethod = "Cash", remarks = "First installment", demoData = true)
            )
            payments.forEachIndexed { i, pay -> batch.set(userCol(uid, "feePayments").document("demo_pay_$i"), pay.toCreateMap()) }

            // Exams & Marks
            val exam = ExamRecord(title = "Pre-Board Assessment 1", examType = "Monthly Test", className = "Class 10th", academicSession = activeSession, startDate = "$ym-15", endDate = "$ym-18", subjects = listOf("Mathematics", "Science"), maxMarksPerSubject = 100, passPercent = 35, demoData = true)
            batch.set(userCol(uid, "exams").document("demo_ex_0"), exam.toCreateMap())
            val mark0 = ExamMarkRecord(examId = "demo_ex_0", examTitle = "Pre-Board Assessment 1", studentId = "demo_stu_0", studentName = "Aarav Sharma", studentCode = "OVI-2026-0001", className = "Class 10th", subjectMarks = mapOf("Mathematics" to 92L, "Science" to 88L), maxMarksPerSubject = 100, absentFlag = false, demoData = true)
            val mark1 = ExamMarkRecord(examId = "demo_ex_0", examTitle = "Pre-Board Assessment 1", studentId = "demo_stu_1", studentName = "Diya Patel", studentCode = "OVI-2026-0002", className = "Class 10th", subjectMarks = mapOf("Mathematics" to 85L, "Science" to 91L), maxMarksPerSubject = 100, absentFlag = false, demoData = true)
            batch.set(userCol(uid, "examMarks").document("demo_mk_0"), mark0.toCreateMap())
            batch.set(userCol(uid, "examMarks").document("demo_mk_1"), mark1.toCreateMap())

            // Homework, Study Material, Library, Timetable, Calendar, Announcements, Expenses, Inventory
            batch.set(
                userCol(uid, "homework").document("demo_hw_0"),
                HomeworkRecord(title = "Quadratic Equations Exercise 4.2", className = "Class 10th", subjectName = "Mathematics", teacherName = "Ananya Verma", assignedDate = today, dueDate = "$ym-10", instructions = "Solve questions 1 to 12 in coaching register.", completedStudentIds = listOf("demo_stu_0"), status = "Open", demoData = true).toCreateMap()
            )
            batch.set(
                userCol(uid, "studyMaterials").document("demo_mat_0"),
                StudyMaterialRecord(title = "Electromagnetism Quick Formula Sheet", category = "Notes", className = "Class 12th", subjectName = "Physics", description = "Complete derivations and board numericals.", fileName = "physics_em_notes.pdf", uploadedBy = "Dr. Rajesh Kulkarni", uploadDate = today, demoData = true).toCreateMap()
            )
            batch.set(
                userCol(uid, "libraryBooks").document("demo_bk_0"),
                LibraryBookRecord(title = "Concepts of Physics Vol. 1", author = "H.C. Verma", isbn = "978-8177091878", category = "Physics", className = "Class 12th", shelfLocation = "Rack A-2", totalCopies = 6, availableCopies = 5, demoData = true).toCreateMap()
            )
            batch.set(
                userCol(uid, "libraryIssues").document("demo_iss_0"),
                LibraryIssueRecord(bookId = "demo_bk_0", bookTitle = "Concepts of Physics Vol. 1", borrowerType = "Student", borrowerId = "demo_stu_2", borrowerName = "Kabir Joshi", issueDate = today, dueDate = "$ym-20", status = "Issued", demoData = true).toCreateMap()
            )
            val todayName = com.example.domain.InstituteAnalytics.todayDayOfWeek()
            batch.set(
                userCol(uid, "timetable").document("demo_tt_0"),
                TimetableEntryRecord(dayOfWeek = todayName, startTime = "08:00", endTime = "09:15", className = "Class 10th", batch = "Morning", subjectName = "Mathematics", teacherId = "demo_tch_1", teacherName = "Ananya Verma", classroom = "Room 201", status = "Scheduled", demoData = true).toCreateMap()
            )
            batch.set(
                userCol(uid, "timetable").document("demo_tt_1"),
                TimetableEntryRecord(dayOfWeek = todayName, startTime = "09:30", endTime = "10:45", className = "Class 12th", batch = "Morning", subjectName = "Physics", teacherId = "demo_tch_0", teacherName = "Dr. Rajesh Kulkarni", classroom = "Hall 301", status = "Scheduled", demoData = true).toCreateMap()
            )
            batch.set(
                userCol(uid, "calendarEvents").document("demo_ev_0"),
                CalendarEventRecord(title = "Pre-Board Revision Workshop", eventType = "Academic Date", date = "$ym-12", className = "Class 10th", description = "Full syllabus doubt-clearing session.", demoData = true).toCreateMap()
            )
            batch.set(
                userCol(uid, "announcements").document("demo_ann_0"),
                AnnouncementRecord(title = "Parent-Teacher Review Meeting", category = "General", targetClass = "All Classes", message = "PTM for reviewing Pre-Board progress will be held this Saturday from 10:00 AM to 1:00 PM at OK Vision Institute.", publishedDate = today, whatsappReadyText = "*OK Vision Institute*\n[General • All Classes]\n*Parent-Teacher Review Meeting*\n\nPTM for reviewing Pre-Board progress will be held this Saturday from 10:00 AM to 1:00 PM.", demoData = true).toCreateMap()
            )
            batch.set(
                userCol(uid, "expenses").document("demo_exp_0"),
                ExpenseRecord(title = "Institute Premises Rent", category = "Rent", amount = 18000, expenseDate = today, paymentMethod = "Bank Transfer", paidTo = "Academic Plaza Estates", referenceNo = "IMPS77812", demoData = true).toCreateMap()
            )
            batch.set(
                userCol(uid, "expenses").document("demo_exp_1"),
                ExpenseRecord(title = "Electricity & Backup Bill", category = "Electricity", amount = 3400, expenseDate = today, paymentMethod = "UPI", paidTo = "State Power Utility", demoData = true).toCreateMap()
            )
            batch.set(
                userCol(uid, "inventory").document("demo_inv_0"),
                InventoryItemRecord(name = "Classroom Student Desks (Dual)", category = "Desks & Chairs", quantity = 35, unitCost = 2400, purchaseDate = "2025-03-15", vendor = "Bharat Furniture Works", condition = "Good", location = "Rooms 104 & 201", maintenanceHistory = listOf("2026-04-01: Annual polish & screw tightening"), demoData = true).toCreateMap()
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun clearDemoData(): Result<Int> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/clearDemo"
        return try {
            val uid = requireUserId()
            var removed = 0
            val collections = listOf(
                "classes", "subjects", "students", "teachers", "staffLeaves", "staffRoles",
                "attendance", "feeStructures", "feePlans", "feePayments", "exams", "examMarks",
                "homework", "studyMaterials", "libraryBooks", "libraryIssues", "timetable",
                "calendarEvents", "announcements", "expenses", "inventory"
            )
            val refsToDelete = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            for (col in collections) {
                val snap = userCol(uid, col).whereEqualTo("demoData", true).get().await()
                snap.documents.forEach { refsToDelete.add(it.reference) }
            }
            refsToDelete.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
                removed += chunk.size
            }
            Result.success(removed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun exportFullBackupJson(): Result<String> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/backup"
        return try {
            val uid = requireUserId()
            val root = JSONObject()
            root.put("institute", "OK Vision Institute")
            root.put("exportedAt", com.example.domain.InstituteAnalytics.todayIso())
            val collections = listOf(
                "settings", "classes", "subjects", "students", "teachers", "staffLeaves",
                "staffRoles", "attendance", "feeStructures", "feePlans", "feePayments",
                "exams", "examMarks", "homework", "studyMaterials", "libraryBooks",
                "libraryIssues", "timetable", "calendarEvents", "announcements",
                "expenses", "inventory"
            )
            for (col in collections) {
                val arr = JSONArray()
                val docs = userCol(uid, col).get().await().documents
                docs.forEach { d ->
                    val obj = JSONObject()
                    obj.put("_docId", d.id)
                    d.data?.forEach { (k, v) ->
                        if (k != "createdAt" && k != "updatedAt") {
                            obj.put(k, JSONObject.wrap(v))
                        }
                    }
                    arr.put(obj)
                }
                root.put(col, arr)
            }
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override suspend fun restoreBackupJson(jsonText: String): Result<Int> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/restore"
        return try {
            val uid = requireUserId()
            val root = JSONObject(jsonText)
            var count = 0
            val collections = listOf(
                "settings", "classes", "subjects", "students", "teachers", "staffLeaves",
                "staffRoles", "attendance", "feeStructures", "feePlans", "feePayments",
                "exams", "examMarks", "homework", "studyMaterials", "libraryBooks",
                "libraryIssues", "timetable", "calendarEvents", "announcements",
                "expenses", "inventory"
            )
            for (col in collections) {
                val arr = root.optJSONArray(col) ?: continue
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val docId = obj.optString("_docId").ifBlank { null }
                    val map = mutableMapOf<String, Any>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        if (k == "_docId" || k == "createdAt" || k == "updatedAt") continue
                        val raw = obj.opt(k)
                        if (raw != null && raw != JSONObject.NULL) {
                            map[k] = jsonToKotlin(raw)
                        }
                    }
                    map["createdAt"] = FieldValue.serverTimestamp()
                    map["updatedAt"] = FieldValue.serverTimestamp()
                    val ref = if (docId != null && docId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                        userCol(uid, col).document(docId)
                    } else {
                        userCol(uid, col).document()
                    }
                    ref.set(map).await()
                    count++
                }
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun jsonToKotlin(value: Any): Any = when (value) {
        is JSONArray -> (0 until value.length()).mapNotNull { idx ->
            val item = value.opt(idx)
            if (item == null || item == JSONObject.NULL) null else jsonToKotlin(item)
        }
        is JSONObject -> buildMap<String, Any> {
            val it = value.keys()
            while (it.hasNext()) {
                val k = it.next()
                val v = value.opt(k)
                if (v != null && v != JSONObject.NULL) put(k, jsonToKotlin(v))
            }
        }
        is Int -> value.toLong()
        else -> value
    }
}
