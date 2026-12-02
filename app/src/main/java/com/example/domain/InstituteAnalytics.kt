package com.example.domain

import com.example.data.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DashboardMetrics(
    val totalStudents: Int = 0,
    val activeStudents: Int = 0,
    val newAdmissionsThisMonth: Int = 0,
    val totalTeachers: Int = 0,
    val todayAttendancePercent: Int = 0,
    val todayPresentCount: Int = 0,
    val todayMarkedCount: Int = 0,
    val todayClassesCount: Int = 0,
    val pendingFeeAmount: Long = 0L,
    val monthlyFeeCollection: Long = 0L,
    val monthlyExpenses: Long = 0L,
    val netMonthlyIncome: Long = 0L,
    val overduePlansCount: Int = 0
)

data class ExamStudentResult(
    val markId: String,
    val studentId: String,
    val studentName: String,
    val studentCode: String,
    val className: String,
    val subjectMarks: Map<String, Long>,
    val totalObtained: Long,
    val totalMax: Long,
    val percentage: Double,
    val grade: String,
    val passed: Boolean,
    val absentFlag: Boolean,
    val rank: Int = 0
)

object InstituteAnalytics {

    private val inrFormat: NumberFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 0
    }

    fun formatInr(amount: Long, symbol: String = "₹"): String {
        val formatted = inrFormat.format(amount)
        return if (symbol == "₹") {
            formatted.replace("INR", "₹").replace("Rs.", "₹").replace(" ", "")
        } else {
            val num = NumberFormat.getNumberInstance(Locale("en", "IN")).format(amount)
            "$symbol$num"
        }
    }

    fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun currentYearMonth(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun todayDayOfWeek(): String {
        val cal = Calendar.getInstance()
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Monday"
            Calendar.TUESDAY -> "Tuesday"
            Calendar.WEDNESDAY -> "Wednesday"
            Calendar.THURSDAY -> "Thursday"
            Calendar.FRIDAY -> "Friday"
            Calendar.SATURDAY -> "Saturday"
            else -> "Sunday"
        }
    }

    fun generateNextStudentCode(existing: List<StudentRecord>, activeSession: String): String {
        val year = activeSession.take(4).ifBlank { SimpleDateFormat("yyyy", Locale.US).format(Date()) }
        val maxNum = existing.mapNotNull { rec ->
            rec.studentCode.substringAfterLast("-").toIntOrNull()
        }.maxOrNull() ?: 0
        return "OVI-$year-${(maxNum + 1).toString().padStart(4, '0')}"
    }

    fun generateNextEmployeeCode(existing: List<TeacherRecord>): String {
        val maxNum = existing.mapNotNull { rec ->
            rec.employeeCode.substringAfterLast("T").toIntOrNull()
        }.maxOrNull() ?: 0
        return "OVI-T${(maxNum + 1).toString().padStart(2, '0')}"
    }

    fun generateNextReceiptNumber(existing: List<FeePaymentRecord>, prefix: String): String {
        val cleanPrefix = prefix.ifBlank { "OVI-RCP" }
        val maxNum = existing.mapNotNull { rec ->
            rec.receiptNumber.substringAfterLast("-").toIntOrNull()
        }.maxOrNull() ?: 1000
        return "$cleanPrefix-${maxNum + 1}"
    }

    fun computeDashboardMetrics(
        students: List<StudentRecord>,
        teachers: List<TeacherRecord>,
        attendance: List<AttendanceRecord>,
        timetable: List<TimetableEntryRecord>,
        feePlans: List<StudentFeePlan>,
        feePayments: List<FeePaymentRecord>,
        expenses: List<ExpenseRecord>,
        today: String = todayIso(),
        yearMonth: String = currentYearMonth(),
        dayName: String = todayDayOfWeek()
    ): DashboardMetrics {
        val activeStudents = students.count { it.status == "Active" }
        val newAdmissions = students.count { it.admissionDate.startsWith(yearMonth) }
        val todayStudentAtt = attendance.filter { it.targetType == "Student" && it.date == today }
        val presentToday = todayStudentAtt.count { it.status == "Present" }
        val attendancePct = if (todayStudentAtt.isEmpty()) 0 else ((presentToday * 100.0) / todayStudentAtt.size).toInt()
        val todayClasses = timetable.count { it.dayOfWeek.equals(dayName, ignoreCase = true) && it.status != "Cancelled" }
        val pendingFees = feePlans.sumOf { it.pendingAmount }
        val overdueCount = feePlans.count { isOverdue(it, today) }
        val monthlyCollection = feePayments.filter { it.paymentDate.startsWith(yearMonth) }.sumOf { it.amount }
        val monthlyExpenses = expenses.filter { it.expenseDate.startsWith(yearMonth) }.sumOf { it.amount }

        return DashboardMetrics(
            totalStudents = students.size,
            activeStudents = activeStudents,
            newAdmissionsThisMonth = newAdmissions,
            totalTeachers = teachers.size,
            todayAttendancePercent = attendancePct,
            todayPresentCount = presentToday,
            todayMarkedCount = todayStudentAtt.size,
            todayClassesCount = todayClasses,
            pendingFeeAmount = pendingFees,
            monthlyFeeCollection = monthlyCollection,
            monthlyExpenses = monthlyExpenses,
            netMonthlyIncome = monthlyCollection - monthlyExpenses,
            overduePlansCount = overdueCount
        )
    }

    fun isOverdue(plan: StudentFeePlan, today: String = todayIso()): Boolean {
        return plan.pendingAmount > 0L && plan.dueDate.isNotBlank() && plan.dueDate < today
    }

    fun studentAttendancePercent(studentId: String, attendance: List<AttendanceRecord>): Int {
        val records = attendance.filter { it.targetType == "Student" && it.personId == studentId }
        if (records.isEmpty()) return 0
        val present = records.count { it.status == "Present" }
        return ((present * 100.0) / records.size).toInt()
    }

    fun calculateGrade(percent: Double, absent: Boolean): String {
        if (absent) return "AB"
        return when {
            percent >= 90.0 -> "A+"
            percent >= 80.0 -> "A"
            percent >= 70.0 -> "B+"
            percent >= 60.0 -> "B"
            percent >= 50.0 -> "C"
            percent >= 35.0 -> "D"
            else -> "F"
        }
    }

    fun computeExamResults(exam: ExamRecord, marks: List<ExamMarkRecord>): List<ExamStudentResult> {
        val examMarks = marks.filter { it.examId == exam.id }
        val subjects = exam.subjects.ifEmpty {
            examMarks.flatMap { it.subjectMarks.keys }.distinct()
        }
        val raw = examMarks.map { m ->
            val maxPer = if (m.maxMarksPerSubject > 0L) m.maxMarksPerSubject else exam.maxMarksPerSubject.coerceAtLeast(1L)
            val totalMax = (subjects.size.coerceAtLeast(1)).toLong() * maxPer
            val obtained = if (m.absentFlag) 0L else subjects.sumOf { s -> m.subjectMarks[s] ?: 0L }
            val pct = if (totalMax > 0L && !m.absentFlag) (obtained * 100.0) / totalMax else 0.0
            val passed = !m.absentFlag && pct >= exam.passPercent.toDouble()
            ExamStudentResult(
                markId = m.id,
                studentId = m.studentId,
                studentName = m.studentName,
                studentCode = m.studentCode,
                className = m.className,
                subjectMarks = m.subjectMarks,
                totalObtained = obtained,
                totalMax = totalMax,
                percentage = pct,
                grade = calculateGrade(pct, m.absentFlag),
                passed = passed,
                absentFlag = m.absentFlag
            )
        }
        val ranked = raw.sortedWith(compareBy<ExamStudentResult> { it.absentFlag }.thenByDescending { it.totalObtained })
        var currentRank = 0
        var lastScore = -1L
        return ranked.mapIndexed { idx, r ->
            if (r.absentFlag) {
                r.copy(rank = 0)
            } else {
                if (r.totalObtained != lastScore) {
                    currentRank = idx + 1
                    lastScore = r.totalObtained
                }
                r.copy(rank = currentRank)
            }
        }
    }

    fun buildWhatsAppFeeReminder(
        instituteName: String,
        plan: StudentFeePlan,
        currencySymbol: String = "₹"
    ): String {
        val pending = formatInr(plan.pendingAmount, currencySymbol)
        return buildString {
            appendLine("*$instituteName — Fee Reminder*")
            appendLine("Dear Parent/Guardian,")
            appendLine("Student: ${plan.studentName} (${plan.studentCode.ifBlank { plan.className }})")
            appendLine("Fee Plan: ${plan.planTitle} (${plan.className})")
            appendLine("Pending Amount: *$pending*")
            appendLine("Due Date: ${plan.dueDate}")
            append("Kindly clear the pending fee at your earliest convenience. Thank you.")
        }
    }

    fun buildWhatsAppAnnouncement(
        instituteName: String,
        title: String,
        category: String,
        targetClass: String,
        message: String
    ): String = buildString {
        appendLine("*$instituteName*")
        appendLine("[$category • $targetClass]")
        appendLine("*$title*")
        appendLine()
        append(message.trim())
    }

    fun nextClassName(current: String): String {
        val idx = STANDARD_CLASSES.indexOf(current)
        return if (idx in 0 until STANDARD_CLASSES.lastIndex) STANDARD_CLASSES[idx + 1] else "Graduated"
    }
}
