package com.example.domain

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.MonthlyWageReport
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    fun exportReportCsv(
        context: Context,
        report: MonthlyWageReport,
        businessName: String?,
        currencySymbol: String
    ): Result<Uri> = runCatching {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "WageLedger_${report.monthKey}.csv")
        val sb = StringBuilder()
        if (!businessName.isNullOrBlank()) {
            sb.appendLine("\"${escapeCsv(businessName)} - Monthly Wage Report (${DateUtils.formatDisplayMonth(report.monthKey)})\"")
        } else {
            sb.appendLine("\"WageLedger - Monthly Wage Report (${DateUtils.formatDisplayMonth(report.monthKey)})\"")
        }
        sb.appendLine("Currency,${escapeCsv(currencySymbol)}")
        sb.appendLine("Worker,Role,Full Days,Half Days,Absent Days,Day Units,OT Hours,Base Pay,OT Pay,Gross Earned,Wage Paid,Advance Paid,Bonus Paid,Total Paid,Monthly Net Due,Cumulative Balance")

        report.workerSummaries.forEach { row ->
            sb.appendLine(
                listOf(
                    escapeCsv(row.workerName),
                    escapeCsv(row.workerRole),
                    row.fullDays.toString(),
                    row.halfDays.toString(),
                    row.absentDays.toString(),
                    DateUtils.formatDays(row.totalDayUnits),
                    row.overtimeHours.toString(),
                    row.baseEarned.toString(),
                    row.overtimeEarned.toString(),
                    row.grossEarned.toString(),
                    row.wagePaid.toString(),
                    row.advancePaid.toString(),
                    row.bonusPaid.toString(),
                    row.totalPaid.toString(),
                    row.monthlyBalance.toString(),
                    row.cumulativeBalance.toString()
                ).joinToString(",")
            )
        }

        sb.appendLine(
            listOf(
                "TOTAL",
                "${report.workerSummaries.size} workers",
                report.totalFullDays.toString(),
                report.totalHalfDays.toString(),
                "",
                DateUtils.formatDays(report.totalDayUnits),
                report.totalOvertimeHours.toString(),
                report.totalBaseEarned.toString(),
                report.totalOvertimeEarned.toString(),
                report.totalGrossEarned.toString(),
                "",
                "",
                "",
                report.totalPaid.toString(),
                report.totalMonthlyBalance.toString(),
                ""
            ).joinToString(",")
        )

        file.writeText(sb.toString(), Charsets.UTF_8)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun exportReportPdf(
        context: Context,
        report: MonthlyWageReport,
        businessName: String?,
        currencySymbol: String
    ): Result<Uri> = runCatching {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "WageLedger_${report.monthKey}.pdf")

        // Use ASCII-safe fallback if font doesn't render symbol cleanly, or draw currency string directly
        val safeCurrency = if (currencySymbol == "₹") "Rs." else currencySymbol

        val pdf = PdfDocument()
        val pageWidth = 595 // A4 points
        val pageHeight = 842
        val margin = 32f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#13293D")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A626E")
            textSize = 10.5f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#13293D")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1D21")
            textSize = 9.5f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1D21")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#ECE8DF")
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#D6D0C4")
            strokeWidth = 1f
        }
        val accentPaint = Paint().apply {
            color = Color.parseColor("#D96B27")
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 44f

        // Header Banner
        canvas.drawRect(margin, y - 24f, pageWidth - margin, y - 20f, accentPaint)
        val headerTitle = if (!businessName.isNullOrBlank()) {
            "$businessName — Monthly Wage Report"
        } else {
            "WageLedger — Monthly Wage Report"
        }
        canvas.drawText(headerTitle, margin, y, titlePaint)
        y += 16f
        canvas.drawText(
            "Period: ${DateUtils.formatDisplayMonth(report.monthKey)}   |   Generated: ${DateUtils.formatDisplayDate(DateUtils.todayDateKey())}",
            margin,
            y,
            subtitlePaint
        )
        y += 18f

        // Summary Bar
        canvas.drawRect(margin, y, pageWidth - margin, y + 44f, headerBgPaint)
        val colW = (pageWidth - 2 * margin) / 4f
        val summaryLabels = listOf("Gross Earned", "Total Paid", "Net Balance Due", "Days / OT Hours")
        val summaryValues = listOf(
            DateUtils.formatCurrency(report.totalGrossEarned, safeCurrency),
            DateUtils.formatCurrency(report.totalPaid, safeCurrency),
            DateUtils.formatCurrency(report.totalMonthlyBalance, safeCurrency),
            "${DateUtils.formatDays(report.totalDayUnits)}d / ${DateUtils.formatHours(report.totalOvertimeHours)}"
        )
        for (i in 0..3) {
            val cx = margin + 8f + i * colW
            canvas.drawText(summaryLabels[i], cx, y + 16f, subtitlePaint)
            canvas.drawText(summaryValues[i], cx, y + 32f, sectionPaint)
        }
        y += 64f

        fun drawTableHeader() {
            canvas.drawRect(margin, y - 12f, pageWidth - margin, y + 8f, headerBgPaint)
            canvas.drawText("Worker", margin + 4f, y, sectionPaint)
            canvas.drawText("Days", margin + 150f, y, sectionPaint)
            canvas.drawText("OT", margin + 195f, y, sectionPaint)
            canvas.drawText("Base", margin + 240f, y, sectionPaint)
            canvas.drawText("OT Pay", margin + 305f, y, sectionPaint)
            canvas.drawText("Gross", margin + 365f, y, sectionPaint)
            canvas.drawText("Paid", margin + 425f, y, sectionPaint)
            canvas.drawText("Balance", margin + 480f, y, sectionPaint)
            y += 16f
        }

        drawTableHeader()

        report.workerSummaries.forEach { row ->
            if (y > pageHeight - 60f) {
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 44f
                drawTableHeader()
            }
            val displayName = if (row.workerName.length > 20) row.workerName.take(19) + "…" else row.workerName
            canvas.drawText(displayName, margin + 4f, y, boldBodyPaint)
            canvas.drawText(DateUtils.formatDays(row.totalDayUnits), margin + 150f, y, bodyPaint)
            canvas.drawText(DateUtils.formatHours(row.overtimeHours), margin + 195f, y, bodyPaint)
            canvas.drawText(DateUtils.formatCurrency(row.baseEarned, safeCurrency), margin + 240f, y, bodyPaint)
            canvas.drawText(DateUtils.formatCurrency(row.overtimeEarned, safeCurrency), margin + 305f, y, bodyPaint)
            canvas.drawText(DateUtils.formatCurrency(row.grossEarned, safeCurrency), margin + 365f, y, bodyPaint)
            canvas.drawText(DateUtils.formatCurrency(row.totalPaid, safeCurrency), margin + 425f, y, bodyPaint)
            canvas.drawText(DateUtils.formatCurrency(row.monthlyBalance, safeCurrency), margin + 480f, y, boldBodyPaint)
            y += 12f
            canvas.drawText(row.workerRole, margin + 4f, y, subtitlePaint)
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 14f
        }

        if (y > pageHeight - 50f) {
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = 44f
        }

        canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 14f, headerBgPaint)
        canvas.drawText("TOTAL (${report.workerSummaries.size})", margin + 4f, y + 5f, sectionPaint)
        canvas.drawText(DateUtils.formatDays(report.totalDayUnits), margin + 150f, y + 5f, sectionPaint)
        canvas.drawText(DateUtils.formatHours(report.totalOvertimeHours), margin + 195f, y + 5f, sectionPaint)
        canvas.drawText(DateUtils.formatCurrency(report.totalBaseEarned, safeCurrency), margin + 240f, y + 5f, sectionPaint)
        canvas.drawText(DateUtils.formatCurrency(report.totalOvertimeEarned, safeCurrency), margin + 305f, y + 5f, sectionPaint)
        canvas.drawText(DateUtils.formatCurrency(report.totalGrossEarned, safeCurrency), margin + 365f, y + 5f, sectionPaint)
        canvas.drawText(DateUtils.formatCurrency(report.totalPaid, safeCurrency), margin + 425f, y + 5f, sectionPaint)
        canvas.drawText(DateUtils.formatCurrency(report.totalMonthlyBalance, safeCurrency), margin + 480f, y + 5f, sectionPaint)

        pdf.finishPage(page)
        FileOutputStream(file).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()

        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun shareFileUri(context: Context, uri: Uri, mimeType: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
