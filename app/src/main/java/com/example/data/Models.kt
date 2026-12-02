package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.cleanMap(): Map<String, Any> =
    this.filterValues { it != null } as Map<String, Any>

@Keep
@IgnoreExtraProperties
data class InstituteSettings(
    @DocumentId val id: String = "institute",
    val instituteName: String = "OK Vision Institute",
    val logoUri: String = "",
    val address: String = "Station Road, Academic Plaza, India",
    val phone: String = "",
    val email: String = "",
    val activeSession: String = "2026-27",
    val sessions: List<String> = listOf("2025-26", "2026-27", "2027-28"),
    val receiptPrefix: String = "OVI-RCP",
    val receiptFooter: String = "Thank you for choosing OK Vision Institute. Fees once paid are non-refundable.",
    val idCardSubtitle: String = "Classes 1st to 12th • Coaching Excellence",
    val attendanceThreshold: Long = 75L,
    val notifyFees: Boolean = true,
    val notifyAttendance: Boolean = true,
    val notifyExams: Boolean = true,
    val currencySymbol: String = "₹",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "instituteName" to instituteName.trim().ifBlank { "OK Vision Institute" }.take(120),
        "logoUri" to logoUri.take(500),
        "address" to address.take(300),
        "phone" to phone.take(40),
        "email" to email.take(120),
        "activeSession" to activeSession.trim().ifBlank { "2026-27" }.take(20),
        "sessions" to sessions.take(25),
        "receiptPrefix" to receiptPrefix.trim().ifBlank { "OVI-RCP" }.take(20),
        "receiptFooter" to receiptFooter.take(240),
        "idCardSubtitle" to idCardSubtitle.take(120),
        "attendanceThreshold" to attendanceThreshold.coerceIn(0L, 100L),
        "notifyFees" to notifyFees,
        "notifyAttendance" to notifyAttendance,
        "notifyExams" to notifyExams,
        "currencySymbol" to currencySymbol.ifBlank { "₹" }.take(10),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }
}

@Keep
@IgnoreExtraProperties
data class SchoolClass(
    @DocumentId val id: String = "",
    val name: String = "",
    val gradeNumber: Long = 1L,
    val sections: List<String> = listOf("A"),
    val batches: List<String> = listOf("Morning", "Evening"),
    val classroom: String = "",
    val academicSession: String = "2026-27",
    val classTeacherName: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(60),
        "gradeNumber" to gradeNumber.coerceIn(1L, 12L),
        "sections" to sections.filter { it.isNotBlank() }.take(20),
        "batches" to batches.filter { it.isNotBlank() }.take(20),
        "classroom" to classroom.trim().take(60),
        "academicSession" to academicSession.trim().ifBlank { "2026-27" }.take(20),
        "classTeacherName" to classTeacherName.trim().take(100),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }
}

@Keep
@IgnoreExtraProperties
data class SubjectRecord(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val className: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val maxMarks: Long = 100L,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(80),
        "code" to code.trim().take(30),
        "className" to className.trim().take(60),
        "teacherId" to teacherId.trim().take(128),
        "teacherName" to teacherName.trim().take(100),
        "maxMarks" to maxMarks.coerceIn(1L, 1000L),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }
}

@Keep
@IgnoreExtraProperties
data class StudentRecord(
    @DocumentId val id: String = "",
    val studentCode: String = "",
    val fullName: String = "",
    val dob: String = "",
    val gender: String = "Male",
    val phone: String = "",
    val email: String = "",
    val photoUri: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val guardianPhone: String = "",
    val address: String = "",
    val emergencyContact: String = "",
    val className: String = "Class 10th",
    val section: String = "A",
    val batch: String = "Morning",
    val admissionDate: String = "",
    val academicSession: String = "2026-27",
    val subjects: List<String> = emptyList(),
    val assignedTeacher: String = "",
    val status: String = "Active",
    val admissionHistory: List<String> = emptyList(),
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "studentCode" to studentCode.trim().take(40),
        "fullName" to fullName.trim().take(120),
        "dob" to dob.trim().take(30),
        "gender" to gender.trim().take(20),
        "phone" to phone.trim().take(30),
        "email" to email.trim().take(120),
        "photoUri" to photoUri.trim().take(500),
        "fatherName" to fatherName.trim().take(120),
        "motherName" to motherName.trim().take(120),
        "guardianPhone" to guardianPhone.trim().take(30),
        "address" to address.trim().take(300),
        "emergencyContact" to emergencyContact.trim().take(60),
        "className" to className.trim().take(60),
        "section" to section.trim().take(30),
        "batch" to batch.trim().take(60),
        "admissionDate" to admissionDate.trim().take(30),
        "academicSession" to academicSession.trim().ifBlank { "2026-27" }.take(20),
        "subjects" to subjects.filter { it.isNotBlank() }.take(25),
        "assignedTeacher" to assignedTeacher.trim().take(100),
        "status" to status.takeIf { it in STUDENT_STATUSES }.orEmpty().ifBlank { "Active" },
        "admissionHistory" to admissionHistory.filter { it.isNotBlank() }.take(40),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }

    companion object {
        val STUDENT_STATUSES = listOf("Active", "Inactive", "Completed", "Transferred")
    }
}

@Keep
@IgnoreExtraProperties
data class TeacherRecord(
    @DocumentId val id: String = "",
    val employeeCode: String = "",
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val photoUri: String = "",
    val qualification: String = "",
    val specialization: String = "",
    val assignedSubjects: List<String> = emptyList(),
    val assignedClasses: List<String> = emptyList(),
    val joiningDate: String = "",
    val monthlySalary: Long = 0L,
    val status: String = "Active",
    val performanceNotes: String = "",
    val roleName: String = "Faculty",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "employeeCode" to employeeCode.trim().take(40),
        "fullName" to fullName.trim().take(120),
        "phone" to phone.trim().take(30),
        "email" to email.trim().take(120),
        "photoUri" to photoUri.trim().take(500),
        "qualification" to qualification.trim().take(120),
        "specialization" to specialization.trim().take(120),
        "assignedSubjects" to assignedSubjects.filter { it.isNotBlank() }.take(30),
        "assignedClasses" to assignedClasses.filter { it.isNotBlank() }.take(30),
        "joiningDate" to joiningDate.trim().take(30),
        "monthlySalary" to monthlySalary.coerceIn(0L, 10_000_000L),
        "status" to status.takeIf { it in TEACHER_STATUSES }.orEmpty().ifBlank { "Active" },
        "performanceNotes" to performanceNotes.trim().take(500),
        "roleName" to roleName.trim().take(60),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }

    companion object {
        val TEACHER_STATUSES = listOf("Active", "On Leave", "Inactive")
    }
}

@Keep
@IgnoreExtraProperties
data class StaffLeaveRecord(
    @DocumentId val id: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val fromDate: String = "",
    val toDate: String = "",
    val reason: String = "",
    val status: String = "Pending",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "teacherId" to teacherId.trim().take(128),
        "teacherName" to teacherName.trim().take(120),
        "fromDate" to fromDate.trim().take(30),
        "toDate" to toDate.trim().take(30),
        "reason" to reason.trim().take(300),
        "status" to status.takeIf { it in listOf("Pending", "Approved", "Rejected") }.orEmpty().ifBlank { "Pending" },
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }
}

@Keep
@IgnoreExtraProperties
data class StaffRoleRecord(
    @DocumentId val id: String = "",
    val roleName: String = "",
    val description: String = "",
    val permissions: List<String> = emptyList(),
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "roleName" to roleName.trim().take(80),
        "description" to description.trim().take(300),
        "permissions" to permissions.filter { it.isNotBlank() }.take(30),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val targetType: String = "Student",
    val date: String = "",
    val className: String = "",
    val batch: String = "",
    val personId: String = "",
    val personName: String = "",
    val status: String = "Present",
    val remarks: String = "",
    val editHistory: List<String> = emptyList(),
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "targetType" to targetType.takeIf { it in listOf("Student", "Staff") }.orEmpty().ifBlank { "Student" },
        "date" to date.trim().take(20),
        "className" to className.trim().take(60),
        "batch" to batch.trim().take(60),
        "personId" to personId.trim().take(128),
        "personName" to personName.trim().take(120),
        "status" to status.takeIf { it in ATTENDANCE_STATUSES }.orEmpty().ifBlank { "Present" },
        "remarks" to remarks.trim().take(240),
        "editHistory" to editHistory.filter { it.isNotBlank() }.take(30),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "className" to className.trim().take(60),
        "batch" to batch.trim().take(60),
        "personName" to personName.trim().take(120),
        "status" to status.takeIf { it in ATTENDANCE_STATUSES }.orEmpty().ifBlank { "Present" },
        "remarks" to remarks.trim().take(240),
        "editHistory" to editHistory.filter { it.isNotBlank() }.take(30),
        "demoData" to demoData,
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    companion object {
        val ATTENDANCE_STATUSES = listOf("Present", "Absent", "Leave")
    }
}

@Keep
@IgnoreExtraProperties
data class FeeStructureRecord(
    @DocumentId val id: String = "",
    val className: String = "",
    val academicSession: String = "2026-27",
    val frequency: String = "Monthly",
    val tuitionFee: Long = 0L,
    val admissionFee: Long = 0L,
    val examFee: Long = 0L,
    val otherFee: Long = 0L,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalAmount: Long get() = tuitionFee + admissionFee + examFee + otherFee

    fun toCreateMap(): Map<String, Any> = mapOf(
        "className" to className.trim().take(60),
        "academicSession" to academicSession.trim().ifBlank { "2026-27" }.take(20),
        "frequency" to frequency.takeIf { it in FEE_FREQUENCIES }.orEmpty().ifBlank { "Monthly" },
        "tuitionFee" to tuitionFee.coerceIn(0L, 10_000_000L),
        "admissionFee" to admissionFee.coerceIn(0L, 10_000_000L),
        "examFee" to examFee.coerceIn(0L, 10_000_000L),
        "otherFee" to otherFee.coerceIn(0L, 10_000_000L),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }

    companion object {
        val FEE_FREQUENCIES = listOf("Monthly", "Quarterly", "Half-Yearly", "Annual")
    }
}

@Keep
@IgnoreExtraProperties
data class StudentFeePlan(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentCode: String = "",
    val className: String = "",
    val academicSession: String = "2026-27",
    val planTitle: String = "",
    val frequency: String = "Monthly",
    val baseAmount: Long = 0L,
    val admissionFee: Long = 0L,
    val extraCharges: Long = 0L,
    val discountAmount: Long = 0L,
    val concessionReason: String = "",
    val totalPayable: Long = 0L,
    val paidAmount: Long = 0L,
    val dueDate: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val pendingAmount: Long get() = (totalPayable - paidAmount).coerceAtLeast(0L)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "studentId" to studentId.trim().take(128),
        "studentName" to studentName.trim().take(120),
        "studentCode" to studentCode.trim().take(40),
        "className" to className.trim().take(60),
        "academicSession" to academicSession.trim().ifBlank { "2026-27" }.take(20),
        "planTitle" to planTitle.trim().take(120),
        "frequency" to frequency.takeIf { it in FeeStructureRecord.FEE_FREQUENCIES }.orEmpty().ifBlank { "Monthly" },
        "baseAmount" to baseAmount.coerceIn(0L, 10_000_000L),
        "admissionFee" to admissionFee.coerceIn(0L, 10_000_000L),
        "extraCharges" to extraCharges.coerceIn(0L, 10_000_000L),
        "discountAmount" to discountAmount.coerceIn(0L, 10_000_000L),
        "concessionReason" to concessionReason.trim().take(200),
        "totalPayable" to totalPayable.coerceIn(0L, 10_000_000L),
        "paidAmount" to paidAmount.coerceIn(0L, 10_000_000L),
        "dueDate" to dueDate.trim().take(30),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" && it != "studentId" }
}

@Keep
@IgnoreExtraProperties
data class FeePaymentRecord(
    @DocumentId val id: String = "",
    val receiptNumber: String = "",
    val feePlanId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentCode: String = "",
    val className: String = "",
    val amount: Long = 0L,
    val paymentDate: String = "",
    val paymentMethod: String = "UPI",
    val referenceNo: String = "",
    val remarks: String = "",
    val collectedBy: String = "Institute Admin",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "receiptNumber" to receiptNumber.trim().take(50),
        "feePlanId" to feePlanId.trim().take(128),
        "studentId" to studentId.trim().take(128),
        "studentName" to studentName.trim().take(120),
        "studentCode" to studentCode.trim().take(40),
        "className" to className.trim().take(60),
        "amount" to amount.coerceIn(1L, 10_000_000L),
        "paymentDate" to paymentDate.trim().take(30),
        "paymentMethod" to paymentMethod.takeIf { it in PAYMENT_METHODS }.orEmpty().ifBlank { "Cash" },
        "referenceNo" to referenceNo.trim().take(80),
        "remarks" to remarks.trim().take(240),
        "collectedBy" to collectedBy.trim().take(100),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    companion object {
        val PAYMENT_METHODS = listOf("Cash", "UPI", "Bank Transfer", "Other")
    }
}

@Keep
@IgnoreExtraProperties
data class ExamRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val examType: String = "Unit Test",
    val className: String = "",
    val academicSession: String = "2026-27",
    val startDate: String = "",
    val endDate: String = "",
    val subjects: List<String> = emptyList(),
    val maxMarksPerSubject: Long = 100L,
    val passPercent: Long = 35L,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().take(120),
        "examType" to examType.takeIf { it in EXAM_TYPES }.orEmpty().ifBlank { "Unit Test" },
        "className" to className.trim().take(60),
        "academicSession" to academicSession.trim().ifBlank { "2026-27" }.take(20),
        "startDate" to startDate.trim().take(30),
        "endDate" to endDate.trim().take(30),
        "subjects" to subjects.filter { it.isNotBlank() }.take(25),
        "maxMarksPerSubject" to maxMarksPerSubject.coerceIn(1L, 1000L),
        "passPercent" to passPercent.coerceIn(1L, 100L),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }

    companion object {
        val EXAM_TYPES = listOf("Unit Test", "Monthly Test", "Half-Yearly", "Annual")
    }
}

@Keep
@IgnoreExtraProperties
data class ExamMarkRecord(
    @DocumentId val id: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentCode: String = "",
    val className: String = "",
    val subjectMarks: Map<String, Long> = emptyMap(),
    val maxMarksPerSubject: Long = 100L,
    val absentFlag: Boolean = false,
    val remarks: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "examId" to examId.trim().take(128),
        "examTitle" to examTitle.trim().take(120),
        "studentId" to studentId.trim().take(128),
        "studentName" to studentName.trim().take(120),
        "studentCode" to studentCode.trim().take(40),
        "className" to className.trim().take(60),
        "subjectMarks" to subjectMarks.entries.take(25).associate { it.key to it.value.coerceIn(0L, 1000L) },
        "maxMarksPerSubject" to maxMarksPerSubject.coerceIn(1L, 1000L),
        "absentFlag" to absentFlag,
        "remarks" to remarks.trim().take(240),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" && it != "examId" && it != "studentId" }
}

@Keep
@IgnoreExtraProperties
data class HomeworkRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val className: String = "",
    val subjectName: String = "",
    val teacherName: String = "",
    val assignedDate: String = "",
    val dueDate: String = "",
    val instructions: String = "",
    val attachmentName: String = "",
    val attachmentUri: String = "",
    val completedStudentIds: List<String> = emptyList(),
    val status: String = "Open",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().take(140),
        "className" to className.trim().take(60),
        "subjectName" to subjectName.trim().take(80),
        "teacherName" to teacherName.trim().take(100),
        "assignedDate" to assignedDate.trim().take(30),
        "dueDate" to dueDate.trim().take(30),
        "instructions" to instructions.trim().take(1000),
        "attachmentName" to attachmentName.trim().take(160),
        "attachmentUri" to attachmentUri.trim().take(500),
        "completedStudentIds" to completedStudentIds.filter { it.isNotBlank() }.take(300),
        "status" to status.takeIf { it in listOf("Open", "Completed", "Closed") }.orEmpty().ifBlank { "Open" },
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }
}

@Keep
@IgnoreExtraProperties
data class StudyMaterialRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "Notes",
    val className: String = "",
    val subjectName: String = "",
    val description: String = "",
    val fileName: String = "",
    val fileUri: String = "",
    val uploadedBy: String = "Institute Admin",
    val uploadDate: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().take(140),
        "category" to category.takeIf { it in CATEGORIES }.orEmpty().ifBlank { "Notes" },
        "className" to className.trim().take(60),
        "subjectName" to subjectName.trim().take(80),
        "description" to description.trim().take(600),
        "fileName" to fileName.trim().take(160),
        "fileUri" to fileUri.trim().take(500),
        "uploadedBy" to uploadedBy.trim().take(100),
        "uploadDate" to uploadDate.trim().take(30),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }

    companion object {
        val CATEGORIES = listOf("Notes", "Worksheet", "Question Paper", "Reference")
    }
}

@Keep
@IgnoreExtraProperties
data class LibraryBookRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val author: String = "",
    val isbn: String = "",
    val category: String = "Textbook",
    val className: String = "All Classes",
    val shelfLocation: String = "",
    val totalCopies: Long = 1L,
    val availableCopies: Long = 1L,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val total = totalCopies.coerceIn(0L, 10_000L)
        val avail = availableCopies.coerceIn(0L, total)
        return mapOf(
            "title" to title.trim().take(160),
            "author" to author.trim().take(120),
            "isbn" to isbn.trim().take(40),
            "category" to category.trim().take(60),
            "className" to className.trim().take(60),
            "shelfLocation" to shelfLocation.trim().take(60),
            "totalCopies" to total,
            "availableCopies" to avail,
            "demoData" to demoData,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).cleanMap()
    }

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }
}

@Keep
@IgnoreExtraProperties
data class LibraryIssueRecord(
    @DocumentId val id: String = "",
    val bookId: String = "",
    val bookTitle: String = "",
    val borrowerType: String = "Student",
    val borrowerId: String = "",
    val borrowerName: String = "",
    val issueDate: String = "",
    val dueDate: String = "",
    val returnDate: String = "",
    val status: String = "Issued",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "bookId" to bookId.trim().take(128),
        "bookTitle" to bookTitle.trim().take(160),
        "borrowerType" to borrowerType.takeIf { it in listOf("Student", "Staff") }.orEmpty().ifBlank { "Student" },
        "borrowerId" to borrowerId.trim().take(128),
        "borrowerName" to borrowerName.trim().take(120),
        "issueDate" to issueDate.trim().take(30),
        "dueDate" to dueDate.trim().take(30),
        "returnDate" to returnDate.trim().take(30),
        "status" to status.takeIf { it in listOf("Issued", "Returned") }.orEmpty().ifBlank { "Issued" },
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()
}

@Keep
@IgnoreExtraProperties
data class TimetableEntryRecord(
    @DocumentId val id: String = "",
    val dayOfWeek: String = "Monday",
    val startTime: String = "08:00",
    val endTime: String = "09:00",
    val className: String = "",
    val batch: String = "Morning",
    val subjectName: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val classroom: String = "",
    val status: String = "Scheduled",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "dayOfWeek" to dayOfWeek.takeIf { it in DAYS }.orEmpty().ifBlank { "Monday" },
        "startTime" to startTime.trim().take(20),
        "endTime" to endTime.trim().take(20),
        "className" to className.trim().take(60),
        "batch" to batch.trim().take(60),
        "subjectName" to subjectName.trim().take(80),
        "teacherId" to teacherId.trim().take(128),
        "teacherName" to teacherName.trim().take(100),
        "classroom" to classroom.trim().take(60),
        "status" to status.takeIf { it in listOf("Scheduled", "Cancelled", "Rescheduled") }.orEmpty().ifBlank { "Scheduled" },
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }

    companion object {
        val DAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    }
}

@Keep
@IgnoreExtraProperties
data class CalendarEventRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val eventType: String = "Event",
    val date: String = "",
    val endDate: String = "",
    val className: String = "All Classes",
    val description: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().take(140),
        "eventType" to eventType.takeIf { it in EVENT_TYPES }.orEmpty().ifBlank { "Event" },
        "date" to date.trim().take(30),
        "endDate" to endDate.trim().take(30),
        "className" to className.trim().take(60),
        "description" to description.trim().take(600),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }

    companion object {
        val EVENT_TYPES = listOf("Exam", "Holiday", "Event", "Schedule Change", "Academic Date")
    }
}

@Keep
@IgnoreExtraProperties
data class AnnouncementRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "General",
    val targetClass: String = "All Classes",
    val message: String = "",
    val publishedDate: String = "",
    val whatsappReadyText: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().take(140),
        "category" to category.takeIf { it in CATEGORIES }.orEmpty().ifBlank { "General" },
        "targetClass" to targetClass.trim().take(60),
        "message" to message.trim().take(1500),
        "publishedDate" to publishedDate.trim().take(30),
        "whatsappReadyText" to whatsappReadyText.trim().take(1800),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }

    companion object {
        val CATEGORIES = listOf("General", "Class Notice", "Examination", "Holiday", "Fee Reminder")
    }
}

@Keep
@IgnoreExtraProperties
data class ExpenseRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "Other",
    val amount: Long = 0L,
    val expenseDate: String = "",
    val paymentMethod: String = "UPI",
    val paidTo: String = "",
    val referenceNo: String = "",
    val notes: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().take(140),
        "category" to category.takeIf { it in CATEGORIES }.orEmpty().ifBlank { "Other" },
        "amount" to amount.coerceIn(1L, 100_000_000L),
        "expenseDate" to expenseDate.trim().take(30),
        "paymentMethod" to paymentMethod.takeIf { it in FeePaymentRecord.PAYMENT_METHODS }.orEmpty().ifBlank { "Cash" },
        "paidTo" to paidTo.trim().take(120),
        "referenceNo" to referenceNo.trim().take(80),
        "notes" to notes.trim().take(400),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }

    companion object {
        val CATEGORIES = listOf("Salary", "Electricity", "Rent", "Maintenance", "Stationery", "Other")
    }
}

@Keep
@IgnoreExtraProperties
data class InventoryItemRecord(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "Furniture",
    val quantity: Long = 1L,
    val unitCost: Long = 0L,
    val purchaseDate: String = "",
    val vendor: String = "",
    val condition: String = "Good",
    val location: String = "",
    val maintenanceHistory: List<String> = emptyList(),
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(140),
        "category" to category.takeIf { it in CATEGORIES }.orEmpty().ifBlank { "Furniture" },
        "quantity" to quantity.coerceIn(0L, 100_000L),
        "unitCost" to unitCost.coerceIn(0L, 10_000_000L),
        "purchaseDate" to purchaseDate.trim().take(30),
        "vendor" to vendor.trim().take(120),
        "condition" to condition.takeIf { it in CONDITIONS }.orEmpty().ifBlank { "Good" },
        "location" to location.trim().take(80),
        "maintenanceHistory" to maintenanceHistory.filter { it.isNotBlank() }.take(50),
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).cleanMap()

    fun toUpdateMap(): Map<String, Any> = toCreateMap().filterKeys { it != "createdAt" }

    companion object {
        val CATEGORIES = listOf(
            "Furniture",
            "Desks & Chairs",
            "Computers & Electronics",
            "Stationery",
            "Books",
            "Classroom Resources"
        )
        val CONDITIONS = listOf("Good", "Needs Repair", "Damaged", "Retired")
    }
}

val STANDARD_CLASSES: List<String> = listOf(
    "Class 1st", "Class 2nd", "Class 3rd", "Class 4th",
    "Class 5th", "Class 6th", "Class 7th", "Class 8th",
    "Class 9th", "Class 10th", "Class 11th", "Class 12th"
)
