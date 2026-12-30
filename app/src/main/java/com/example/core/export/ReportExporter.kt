package com.example.core.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.core.currency.CurrencyEngine
import com.example.core.database.CategoryEntity
import com.example.core.database.DebtEntity
import com.example.core.database.PersonEntity
import com.example.core.database.TransactionEntity
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    /**
     * Generates a clean Arabic RTL PDF report using StaticLayout + TextDirectionHeuristics.RTL
     * so Arabic ligatures render connected and properly aligned.
     */
    fun exportPdfReport(
        context: Context,
        title: String,
        summaryLines: List<String>,
        transactions: List<TransactionEntity>,
        categoriesMap: Map<Long, CategoryEntity>,
        debts: List<DebtEntity>,
        personsMap: Map<Long, PersonEntity>
    ): File {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val doc = PdfDocument()
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B6E5B")
            textSize = 18f
            isFakeBoldText = true
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            isFakeBoldText = true
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 11f
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        fun newPageIfNeeded(neededHeight: Float) {
            if (y + neededHeight > pageHeight - margin) {
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = margin
            }
        }

        fun drawRtlText(text: String, paint: TextPaint, extraSpace: Float = 8f) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setIncludePad(false)
                .build()
            newPageIfNeeded(layout.height + extraSpace)
            canvas.save()
            canvas.translate(margin, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + extraSpace
        }

        drawRtlText("المحاسب الذكي — Smart Daftar", headerPaint, 6f)
        drawRtlText(title, sectionPaint, 4f)
        drawRtlText("تاريخ التقرير: ${CurrencyEngine.formatDateTimeArabic(System.currentTimeMillis())}", bodyPaint, 12f)

        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 12f

        drawRtlText("الملخص المالي:", sectionPaint, 6f)
        summaryLines.forEach { line -> drawRtlText("• $line", bodyPaint, 5f) }
        y += 10f

        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 12f

        drawRtlText("سجل المعاملات (${transactions.size}):", sectionPaint, 8f)
        if (transactions.isEmpty()) {
            drawRtlText("لا توجد معاملات في هذه الفترة.", bodyPaint, 8f)
        } else {
            transactions.forEach { tx ->
                val typeLabel = if (tx.type == "INCOME") "إيراد" else "مصروف"
                val catName = categoriesMap[tx.categoryId]?.nameAr ?: "غير مصنف"
                val dateStr = CurrencyEngine.formatDateArabic(tx.timestamp)
                val line = "$dateStr | $typeLabel | ${CurrencyEngine.formatAmount(tx.amount, tx.currencyCode)} | $catName — ${tx.description}"
                drawRtlText(line, bodyPaint, 6f)
            }
        }

        y += 10f
        newPageIfNeeded(40f)
        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 12f

        drawRtlText("ملخص الديون (${debts.size}):", sectionPaint, 8f)
        if (debts.isEmpty()) {
            drawRtlText("لا توجد ديون مسجلة.", bodyPaint, 8f)
        } else {
            debts.forEach { d ->
                val personName = personsMap[d.personId]?.name ?: "شخص"
                val dirLabel = if (d.direction == "LENT") "مستحق لي" else "مستحق عليّ"
                val statusLabel = when (d.status) {
                    "SETTLED" -> "مسدد"
                    "PARTIAL" -> "جزئي"
                    else -> "مفتوح"
                }
                val line = "$personName | $dirLabel ($statusLabel) | المتبقي: ${CurrencyEngine.formatAmount(d.remainingAmount, d.currencyCode)} من أصل ${CurrencyEngine.formatAmount(d.principalAmount, d.currencyCode)}"
                drawRtlText(line, bodyPaint, 6f)
            }
        }

        doc.finishPage(page)

        val file = File(exportsDir(context), "SmartDaftar_Report_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /**
     * Generates a UTF-8 with BOM Excel-compatible CSV file containing Transactions and Debts.
     * Opens directly in Microsoft Excel and Google Sheets with flawless Arabic rendering.
     */
    fun exportExcelCsv(
        context: Context,
        transactions: List<TransactionEntity>,
        categoriesMap: Map<Long, CategoryEntity>,
        debts: List<DebtEntity>,
        personsMap: Map<Long, PersonEntity>
    ): File {
        val file = File(exportsDir(context), "SmartDaftar_Excel_${System.currentTimeMillis()}.csv")
        FileOutputStream(file).use { fos ->
            // UTF-8 BOM for proper Arabic display in Microsoft Excel
            fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            val sb = StringBuilder()
            sb.appendLine("القسم,النوع,المبلغ,العملة,سعر الصرف للعملة الأساسية,التصنيف أو الشخص,الوصف أو الحالة,التاريخ,ملاحظات")

            transactions.forEach { tx ->
                val typeAr = if (tx.type == "INCOME") "إيراد" else "مصروف"
                val catName = categoriesMap[tx.categoryId]?.nameAr ?: ""
                val dateStr = CurrencyEngine.formatDateTimeArabic(tx.timestamp)
                sb.appendLine(
                    listOf(
                        "معاملة",
                        typeAr,
                        tx.amount.toPlainString(),
                        tx.currencyCode,
                        tx.exchangeRateSnapshot.toPlainString(),
                        catName,
                        tx.description,
                        dateStr,
                        tx.notes.orEmpty()
                    ).joinToString(",") { csvEscape(it) }
                )
            }

            debts.forEach { d ->
                val dirAr = if (d.direction == "LENT") "دين مستحق لي" else "دين مستحق عليّ"
                val statusAr = when (d.status) {
                    "SETTLED" -> "مسدد بالكامل"
                    "PARTIAL" -> "سداد جزئي (المتبقي: ${d.remainingAmount.toPlainString()})"
                    else -> "مفتوح (المتبقي: ${d.remainingAmount.toPlainString()})"
                }
                val person = personsMap[d.personId]?.name ?: ""
                val dateStr = CurrencyEngine.formatDateArabic(d.date)
                sb.appendLine(
                    listOf(
                        "دين",
                        dirAr,
                        d.principalAmount.toPlainString(),
                        d.currencyCode,
                        d.exchangeRateSnapshot.toPlainString(),
                        person,
                        statusAr,
                        dateStr,
                        d.notes.orEmpty()
                    ).joinToString(",") { csvEscape(it) }
                )
            }

            fos.write(sb.toString().toByteArray(Charsets.UTF_8))
        }
        return file
    }

    private fun csvEscape(value: String): String {
        val cleaned = value.replace("\"", "\"\"").replace("\n", " ").replace("\r", " ")
        return "\"$cleaned\""
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
