package com.example.domain

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.*
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object DocumentExportEngine {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun sharePlainText(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share via"))
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    fun generateFeeReceiptPdf(
        context: Context,
        settings: InstituteSettings,
        payment: FeePaymentRecord,
        plan: StudentFeePlan?
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        drawHeaderBanner(canvas, settings.instituteName, settings.address, "OFFICIAL FEE RECEIPT")

        val labelPaint = paint(11f, Color.parseColor("#475569"), false)
        val valuePaint = paint(12f, Color.parseColor("#0F172A"), true)
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        var y = 135f
        canvas.drawRoundRect(RectF(40f, y, 555f, y + 115f), 8f, 8f, borderPaint)
        drawKeyVal(canvas, 56f, y + 26f, "Receipt No:", payment.receiptNumber, labelPaint, valuePaint)
        drawKeyVal(canvas, 330f, y + 26f, "Date:", payment.paymentDate, labelPaint, valuePaint)
        drawKeyVal(canvas, 56f, y + 54f, "Student Name:", payment.studentName, labelPaint, valuePaint)
        drawKeyVal(canvas, 330f, y + 54f, "Student ID:", payment.studentCode.ifBlank { "-" }, labelPaint, valuePaint)
        drawKeyVal(canvas, 56f, y + 82f, "Class:", payment.className, labelPaint, valuePaint)
        drawKeyVal(canvas, 330f, y + 82f, "Method:", payment.paymentMethod, labelPaint, valuePaint)

        y += 145f
        val sym = settings.currencySymbol
        val fillBg = Paint().apply { color = Color.parseColor("#E0F2FE") }
        canvas.drawRoundRect(RectF(40f, y, 555f, y + 48f), 8f, 8f, fillBg)
        canvas.drawText("Amount Received", 56f, y + 30f, paint(13f, Color.parseColor("#0C4A6E"), true))
        canvas.drawText(
            InstituteAnalytics.formatInr(payment.amount, sym),
            410f,
            y + 30f,
            paint(16f, Color.parseColor("#0284C7"), true)
        )

        y += 74f
        if (plan != null) {
            drawKeyVal(canvas, 56f, y, "Fee Plan:", plan.planTitle, labelPaint, valuePaint)
            y += 24f
            drawKeyVal(canvas, 56f, y, "Total Payable:", InstituteAnalytics.formatInr(plan.totalPayable, sym), labelPaint, valuePaint)
            drawKeyVal(canvas, 330f, y, "Remaining Balance:", InstituteAnalytics.formatInr(plan.pendingAmount, sym), labelPaint, valuePaint)
            y += 24f
        }
        if (payment.referenceNo.isNotBlank()) {
            drawKeyVal(canvas, 56f, y, "Reference / UTR:", payment.referenceNo, labelPaint, valuePaint)
            y += 24f
        }
        if (payment.remarks.isNotBlank()) {
            drawKeyVal(canvas, 56f, y, "Remarks:", payment.remarks, labelPaint, valuePaint)
            y += 24f
        }

        y += 40f
        canvas.drawText("Collected By: ${payment.collectedBy.ifBlank { "Institute Admin" }}", 56f, y, labelPaint)
        canvas.drawText("Authorized Signature", 420f, y + 32f, labelPaint)
        canvas.drawLine(395f, y + 14f, 545f, y + 14f, borderPaint)

        canvas.drawText(settings.receiptFooter.take(90), 40f, 790f, paint(9.5f, Color.parseColor("#64748B"), false))
        doc.finishPage(page)

        val file = File(exportsDir(context), "Receipt_${payment.receiptNumber.replace("/", "_")}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateStudentIdCardPdf(
        context: Context,
        settings: InstituteSettings,
        student: StudentRecord
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(420, 265, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val bg = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, 420f, 265f, bg)

        val header = Paint().apply { color = Color.parseColor("#0C4A6E") }
        canvas.drawRect(0f, 0f, 420f, 64f, header)
        canvas.drawText(settings.instituteName, 20f, 28f, paint(15f, Color.WHITE, true))
        canvas.drawText(settings.idCardSubtitle, 20f, 48f, paint(9.5f, Color.parseColor("#BAE6FD"), false))

        val accentBar = Paint().apply { color = Color.parseColor("#38BDF8") }
        canvas.drawRect(0f, 64f, 420f, 69f, accentBar)

        val avatarBox = Paint().apply { color = Color.parseColor("#E0F2FE") }
        canvas.drawRoundRect(RectF(20f, 88f, 108f, 184f), 10f, 10f, avatarBox)
        val initials = student.fullName.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("")
        canvas.drawText(initials.ifBlank { "ST" }, 46f, 146f, paint(24f, Color.parseColor("#0284C7"), true))

        val lbl = paint(9.5f, Color.parseColor("#475569"), false)
        val vl = paint(11f, Color.parseColor("#0F172A"), true)

        canvas.drawText(student.fullName, 126f, 104f, paint(14f, Color.parseColor("#0F172A"), true))
        canvas.drawText("STUDENT IDENTITY CARD • ${student.academicSession}", 126f, 120f, paint(8.5f, Color.parseColor("#0284C7"), true))

        drawKeyVal(canvas, 126f, 142f, "ID:", student.studentCode, lbl, vl)
        drawKeyVal(canvas, 126f, 160f, "Class:", "${student.className} (${student.section} • ${student.batch})", lbl, vl)
        drawKeyVal(canvas, 126f, 178f, "Guardian:", student.fatherName.ifBlank { student.motherName.ifBlank { "-" } }, lbl, vl)
        drawKeyVal(canvas, 126f, 196f, "Emergency:", student.emergencyContact.ifBlank { student.guardianPhone.ifBlank { student.phone } }, lbl, vl)

        val footer = Paint().apply { color = Color.parseColor("#F1F5F9") }
        canvas.drawRect(0f, 224f, 420f, 265f, footer)
        canvas.drawText(settings.address.take(65), 20f, 248f, paint(8.5f, Color.parseColor("#475569"), false))

        doc.finishPage(page)
        val file = File(exportsDir(context), "IDCard_${student.studentCode.replace("/", "_")}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateStudentProfilePdf(
        context: Context,
        settings: InstituteSettings,
        student: StudentRecord,
        attendancePercent: Int,
        pendingFee: Long
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        drawHeaderBanner(canvas, settings.instituteName, settings.address, "STUDENT PROFILE DOSSIER")

        val lbl = paint(11f, Color.parseColor("#475569"), false)
        val vl = paint(12f, Color.parseColor("#0F172A"), true)

        var y = 140f
        val rows = listOf(
            "Student ID" to student.studentCode,
            "Full Name" to student.fullName,
            "Class / Section / Batch" to "${student.className} • Sec ${student.section} • ${student.batch}",
            "Academic Session" to student.academicSession,
            "Admission Date & Status" to "${student.admissionDate} (${student.status})",
            "Date of Birth & Gender" to "${student.dob.ifBlank { "-" }} • ${student.gender}",
            "Contact Phone & Email" to "${student.phone.ifBlank { "-" }} • ${student.email.ifBlank { "-" }}",
            "Father's Name" to student.fatherName.ifBlank { "-" },
            "Mother's Name" to student.motherName.ifBlank { "-" },
            "Guardian Phone" to student.guardianPhone.ifBlank { "-" },
            "Emergency Contact" to student.emergencyContact.ifBlank { "-" },
            "Address" to student.address.ifBlank { "-" },
            "Assigned Teacher" to student.assignedTeacher.ifBlank { "-" },
            "Enrolled Subjects" to student.subjects.joinToString(", ").ifBlank { "-" },
            "Attendance Rate" to "$attendancePercent%",
            "Pending Fee Balance" to InstituteAnalytics.formatInr(pendingFee, settings.currencySymbol)
        )

        rows.forEach { (k, v) ->
            canvas.drawText(k, 44f, y, lbl)
            canvas.drawText(v.take(58), 210f, y, vl)
            y += 28f
        }

        if (student.admissionHistory.isNotEmpty()) {
            y += 14f
            canvas.drawText("Admission & Promotion History", 44f, y, paint(13f, Color.parseColor("#0284C7"), true))
            y += 22f
            student.admissionHistory.take(8).forEach { entry ->
                canvas.drawText("• ${entry.take(75)}", 52f, y, lbl)
                y += 20f
            }
        }

        doc.finishPage(page)
        val file = File(exportsDir(context), "Profile_${student.studentCode.replace("/", "_")}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateReportCardPdf(
        context: Context,
        settings: InstituteSettings,
        exam: ExamRecord,
        result: ExamStudentResult
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        drawHeaderBanner(canvas, settings.instituteName, settings.address, "EXAMINATION REPORT CARD")

        val lbl = paint(11f, Color.parseColor("#475569"), false)
        val vl = paint(12f, Color.parseColor("#0F172A"), true)

        var y = 138f
        drawKeyVal(canvas, 44f, y, "Exam:", "${exam.title} (${exam.examType})", lbl, vl)
        drawKeyVal(canvas, 370f, y, "Session:", exam.academicSession, lbl, vl)
        y += 26f
        drawKeyVal(canvas, 44f, y, "Student:", "${result.studentName} (${result.studentCode})", lbl, vl)
        drawKeyVal(canvas, 370f, y, "Class:", result.className, lbl, vl)
        y += 34f

        val headerBg = Paint().apply { color = Color.parseColor("#E0F2FE") }
        canvas.drawRect(44f, y, 551f, y + 30f, headerBg)
        canvas.drawText("Subject", 56f, y + 20f, vl)
        canvas.drawText("Max Marks", 280f, y + 20f, vl)
        canvas.drawText("Obtained", 390f, y + 20f, vl)
        canvas.drawText("Status", 480f, y + 20f, vl)
        y += 48f

        val subjects = exam.subjects.ifEmpty { result.subjectMarks.keys.toList() }
        subjects.forEach { subj ->
            val maxM = exam.maxMarksPerSubject.coerceAtLeast(1L)
            val obt = result.subjectMarks[subj] ?: 0L
            val subjPass = !result.absentFlag && (obt * 100.0 / maxM) >= exam.passPercent
            canvas.drawText(subj, 56f, y, vl)
            canvas.drawText(maxM.toString(), 295f, y, lbl)
            canvas.drawText(if (result.absentFlag) "AB" else obt.toString(), 405f, y, vl)
            canvas.drawText(
                if (result.absentFlag) "Absent" else if (subjPass) "Pass" else "Fail",
                480f,
                y,
                paint(11f, if (subjPass) Color.parseColor("#047857") else Color.parseColor("#BE123C"), true)
            )
            y += 28f
        }

        y += 18f
        val summaryBg = Paint().apply { color = Color.parseColor("#F1F5F9") }
        canvas.drawRoundRect(RectF(44f, y, 551f, y + 72f), 8f, 8f, summaryBg)
        val pctStr = String.format(java.util.Locale.US, "%.1f%%", result.percentage)
        drawKeyVal(canvas, 60f, y + 28f, "Total Marks:", "${result.totalObtained} / ${result.totalMax}", lbl, vl)
        drawKeyVal(canvas, 310f, y + 28f, "Percentage:", pctStr, lbl, vl)
        drawKeyVal(canvas, 60f, y + 54f, "Grade / Rank:", "${result.grade}  •  Rank ${if (result.rank > 0) "#${result.rank}" else "-"}", lbl, vl)
        drawKeyVal(canvas, 310f, y + 54f, "Final Result:", if (result.absentFlag) "ABSENT" else if (result.passed) "PASSED" else "NEEDS IMPROVEMENT", lbl, vl)

        doc.finishPage(page)
        val file = File(exportsDir(context), "ReportCard_${result.studentCode}_${exam.title.replace(" ", "_")}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateTabularReportPdf(
        context: Context,
        settings: InstituteSettings,
        reportTitle: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        drawHeaderBanner(canvas, settings.instituteName, settings.address, reportTitle.uppercase())

        val lbl = paint(10f, Color.parseColor("#475569"), false)
        val vl = paint(10.5f, Color.parseColor("#0F172A"), true)

        var y = 135f
        val colCount = headers.size.coerceAtLeast(1)
        val colWidth = 510f / colCount

        val hdrBg = Paint().apply { color = Color.parseColor("#E0F2FE") }
        canvas.drawRect(40f, y, 555f, y + 28f, hdrBg)
        headers.forEachIndexed { idx, h ->
            canvas.drawText(h.take(18), 46f + idx * colWidth, y + 19f, vl)
        }
        y += 44f

        rows.take(26).forEach { row ->
            row.forEachIndexed { idx, cell ->
                canvas.drawText(cell.take(20), 46f + idx * colWidth, y, lbl)
            }
            y += 22f
        }
        if (rows.size > 26) {
            canvas.drawText("... and ${rows.size - 26} more rows (export CSV for complete dataset)", 46f, y + 12f, lbl)
        }

        doc.finishPage(page)
        val safeName = reportTitle.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(exportsDir(context), "${safeName}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun writeCsvFile(context: Context, fileName: String, headers: List<String>, rows: List<List<String>>): File {
        val file = File(exportsDir(context), fileName)
        file.bufferedWriter().use { writer ->
            writer.appendLine(headers.joinToString(",") { escapeCsv(it) })
            rows.forEach { row ->
                writer.appendLine(row.joinToString(",") { escapeCsv(it) })
            }
        }
        return file
    }

    fun parseStudentsCsv(csvText: String, activeSession: String): List<StudentRecord> {
        val lines = csvText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.size <= 1) return emptyList()
        val today = InstituteAnalytics.todayIso()
        return lines.drop(1).mapIndexedNotNull { idx, line ->
            val cols = line.split(",").map { it.trim().removeSurrounding("\"") }
            val name = cols.getOrNull(0).orEmpty()
            if (name.isBlank()) return@mapIndexedNotNull null
            val className = cols.getOrNull(1).orEmpty().ifBlank { "Class 10th" }
            val batch = cols.getOrNull(2).orEmpty().ifBlank { "Morning" }
            val phone = cols.getOrNull(3).orEmpty()
            val fatherName = cols.getOrNull(4).orEmpty()
            val guardianPhone = cols.getOrNull(5).orEmpty().ifBlank { phone }
            val status = cols.getOrNull(6).orEmpty().takeIf { it in StudentRecord.STUDENT_STATUSES } ?: "Active"
            StudentRecord(
                studentCode = "OVI-IMP-${System.currentTimeMillis() % 10000}-${idx + 1}",
                fullName = name,
                className = className,
                section = "A",
                batch = batch,
                phone = phone,
                fatherName = fatherName,
                guardianPhone = guardianPhone,
                admissionDate = today,
                academicSession = activeSession,
                status = status,
                admissionHistory = listOf("$today: Imported via CSV into $className")
            )
        }
    }

    private fun escapeCsv(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return if (escaped.contains(",") || escaped.contains("\n") || escaped.contains("\"")) "\"$escaped\"" else escaped
    }

    private fun drawHeaderBanner(canvas: Canvas, title: String, subtitle: String, badge: String) {
        val bg = Paint().apply { color = Color.parseColor("#0C4A6E") }
        canvas.drawRect(0f, 0f, 595f, 102f, bg)
        val bar = Paint().apply { color = Color.parseColor("#38BDF8") }
        canvas.drawRect(0f, 102f, 595f, 108f, bar)

        canvas.drawText(title, 40f, 44f, paint(20f, Color.WHITE, true))
        canvas.drawText(subtitle.take(75), 40f, 68f, paint(10.5f, Color.parseColor("#BAE6FD"), false))
        canvas.drawText(badge, 40f, 90f, paint(10.5f, Color.parseColor("#38BDF8"), true))
    }

    private fun drawKeyVal(
        canvas: Canvas,
        x: Float,
        y: Float,
        key: String,
        value: String,
        keyPaint: Paint,
        valPaint: Paint
    ) {
        canvas.drawText(key, x, y, keyPaint)
        canvas.drawText(value.take(36), x + 98f, y, valPaint)
    }

    private fun paint(size: Float, colorInt: Int, bold: Boolean): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        color = colorInt
        typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
    }
}
