package com.example.services

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.core.DateUtils
import com.example.core.MoneyFormatter
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal

enum class ReportType(val title: String, val subtitle: String, val requiresLeadership: Boolean) {
    INDIVIDUAL_MEMBER_STATEMENT(
        "Individual Member Statement",
        "Personal savings, loans, and repayment balance in MWK",
        false
    ),
    GROUP_CONTRIBUTION_REPORT(
        "Group Contribution Report",
        "Contributions breakdown by category and member",
        true
    ),
    LOAN_REPORT(
        "Loan Portfolio Report",
        "Active, overdue, and repaid loans with interest totals",
        true
    ),
    REPAYMENT_REPORT(
        "Repayment Report",
        "Chronological loan repayment collections and balances",
        true
    ),
    MONTHLY_FINANCIAL_SUMMARY(
        "Monthly Financial Summary",
        "Net cashflow, savings pool, and loan book overview",
        false
    ),
    GROUP_TRANSACTION_STATEMENT(
        "Group Transaction Statement",
        "Complete audited ledger of contributions and repayments",
        true
    )
}

data class ReportRow(
    val col1: String,
    val col2: String,
    val col3: String,
    val col4: String
)

data class GeneratedReportData(
    val reportType: ReportType,
    val groupName: String,
    val groupCode: String,
    val generatedBy: String,
    val periodLabel: String,
    val summaryMetrics: List<Pair<String, String>>,
    val columns: List<String>,
    val rows: List<ReportRow>,
    val totalHighlightLabel: String,
    val totalHighlightValue: String
)

class PdfReportGenerator(private val context: Context) {

    fun generatePdf(report: GeneratedReportData): File {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName = report.reportType.name.lowercase()
        val file = File(reportsDir, "fido_${safeName}_${System.currentTimeMillis()}.pdf")

        val document = PdfDocument()
        val pageWidth = 595 // A4 width in PostScript points (72 dpi)
        val pageHeight = 842
        val margin = 36f

        val navyPaint = Paint().apply { color = Color.rgb(11, 37, 69) }
        val goldPaint = Paint().apply { color = Color.rgb(212, 175, 55) }
        val lightSurfacePaint = Paint().apply { color = Color.rgb(241, 244, 249) }
        val dividerPaint = Paint().apply {
            color = Color.rgb(214, 222, 234)
            strokeWidth = 1f
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subHeaderPaint = Paint().apply {
            color = Color.rgb(242, 201, 76)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyBoldPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(51, 65, 85)
            textSize = 9.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.5f
            isAntiAlias = true
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = document.startPage(pageInfo)
        var canvas = page.canvas

        // Header banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, navyPaint)
        canvas.drawRect(0f, 92f, pageWidth.toFloat(), 96f, goldPaint)
        canvas.drawText("FIDO SAVINGS • MALAWI", margin, 34f, subHeaderPaint)
        canvas.drawText(report.reportType.title, margin, 58f, titlePaint)
        canvas.drawText(
            "${report.groupName} (${report.groupCode}) • ${report.periodLabel}",
            margin,
            78f,
            Paint().apply {
                color = Color.rgb(226, 232, 240)
                textSize = 10f
                isAntiAlias = true
            }
        )

        var y = 120f

        // Metadata row
        canvas.drawText(
            "Generated: ${DateUtils.formatDateTime(System.currentTimeMillis())}   |   Prepared by: ${report.generatedBy}",
            margin,
            y,
            mutedPaint
        )
        y += 18f

        // Summary metrics cards
        val cardWidth = (pageWidth - margin * 2 - 12f) / 2f
        report.summaryMetrics.chunked(2).forEach { pair ->
            pair.forEachIndexed { idx, (label, value) ->
                val x = margin + idx * (cardWidth + 12f)
                canvas.drawRoundRect(x, y, x + cardWidth, y + 46f, 8f, 8f, lightSurfacePaint)
                canvas.drawText(label, x + 12f, y + 17f, mutedPaint)
                canvas.drawText(value, x + 12f, y + 35f, bodyBoldPaint)
            }
            y += 56f
        }

        y += 6f
        // Highlight bar
        canvas.drawRoundRect(margin, y, pageWidth - margin, y + 34f, 8f, 8f, navyPaint)
        canvas.drawText(
            report.totalHighlightLabel,
            margin + 14f,
            y + 21f,
            Paint().apply {
                color = Color.WHITE
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                isAntiAlias = true
            }
        )
        canvas.drawText(
            report.totalHighlightValue,
            pageWidth - margin - 160f,
            y + 21f,
            subHeaderPaint
        )
        y += 52f

        // Table Header
        val colPositions = floatArrayOf(margin, margin + 125f, margin + 275f, margin + 395f)
        canvas.drawRect(margin, y, pageWidth - margin, y + 24f, lightSurfacePaint)
        report.columns.take(4).forEachIndexed { idx, col ->
            canvas.drawText(col, colPositions[idx] + 4f, y + 16f, bodyBoldPaint)
        }
        y += 30f

        // Table Rows with automatic pagination
        if (report.rows.isEmpty()) {
            canvas.drawText("No financial records recorded for this period.", margin + 4f, y + 10f, mutedPaint)
            y += 28f
        } else {
            for (row in report.rows) {
                if (y > pageHeight - 80f) {
                    canvas.drawText(
                        "Page $pageNumber • Fido Savings Audited Statement (MWK)",
                        margin,
                        pageHeight - 24f,
                        mutedPaint
                    )
                    document.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = document.startPage(pageInfo)
                    canvas = page.canvas
                    y = 48f
                }
                canvas.drawText(row.col1.take(20), colPositions[0] + 4f, y, bodyPaint)
                canvas.drawText(row.col2.take(24), colPositions[1] + 4f, y, bodyPaint)
                canvas.drawText(row.col3.take(18), colPositions[2] + 4f, y, bodyPaint)
                canvas.drawText(row.col4.take(20), colPositions[3] + 4f, y, bodyBoldPaint)
                y += 8f
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 16f
            }
        }

        // Signature / compliance footer
        val footerY = (pageHeight - 54f).coerceAtLeast(y + 20f)
        if (footerY < pageHeight - 28f) {
            canvas.drawLine(margin, footerY, margin + 180f, footerY, dividerPaint)
            canvas.drawText("Treasurer / Chairperson Verification", margin, footerY + 12f, mutedPaint)
            canvas.drawText(
                "Page $pageNumber • Fido Savings Community Record-Keeping Platform",
                pageWidth - margin - 260f,
                footerY + 12f,
                mutedPaint
            )
        }

        document.finishPage(page)
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()
        return file
    }

    fun sharePdf(file: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Fido Savings - $title")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share $title PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openPdf(file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(viewIntent)
        }.onFailure {
            sharePdf(file, file.nameWithoutExtension)
        }
    }
}
