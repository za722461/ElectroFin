package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.local.*
import com.example.data.preferences.BusinessSettings
import com.example.util.FormatUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfAndCsvExporter {
    private const val PAGE_WIDTH = 595 // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    private fun exportDir(context: Context): File {
        return File(context.cacheDir, "exports").apply { mkdirs() }
    }

    fun generateCashReceiptPdf(
        context: Context,
        settings: BusinessSettings,
        sale: SaleEntity,
        items: List<SaleItemEntity>
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 10f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D9488")
        }

        var y = MARGIN + 10f
        // Header badge + Business Info
        c.drawRoundRect(MARGIN, y - 16f, MARGIN + 34f, y + 18f, 6f, 6f, accentPaint)
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText("EP", MARGIN + 7f, y + 6f, badgeText)
        c.drawText(settings.businessName, MARGIN + 44f, y, titlePaint)
        y += 14f
        c.drawText("${settings.businessTagline} • ${settings.businessPhone}", MARGIN + 44f, y, subPaint)
        y += 12f
        c.drawText(settings.businessAddress, MARGIN + 44f, y, subPaint)
        y += 16f
        c.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 22f

        c.drawText("CASH SALE RECEIPT", MARGIN, y, boldPaint)
        c.drawText("Invoice #: ${sale.invoiceNumber}", PAGE_WIDTH - MARGIN - 190f, y, boldPaint)
        y += 16f
        c.drawText("Customer: ${sale.customerName}", MARGIN, y, bodyPaint)
        c.drawText("Date: ${FormatUtils.formatDateTime(sale.saleDate)}", PAGE_WIDTH - MARGIN - 190f, y, bodyPaint)
        y += 15f
        c.drawText("Phone: ${sale.customerPhone.ifBlank { "N/A" }}", MARGIN, y, bodyPaint)
        c.drawText("Method: ${sale.paymentMethod.label}", PAGE_WIDTH - MARGIN - 190f, y, bodyPaint)
        y += 20f

        // Table Header
        val headerBg = Paint().apply { color = Color.parseColor("#F1F5F9") }
        c.drawRect(MARGIN, y - 13f, PAGE_WIDTH - MARGIN, y + 7f, headerBg)
        c.drawText("Item / Model / IMEI", MARGIN + 4f, y, boldPaint)
        c.drawText("Qty", 340f, y, boldPaint)
        c.drawText("Price", 395f, y, boldPaint)
        c.drawText("Total", 485f, y, boldPaint)
        y += 18f

        items.forEach { item ->
            c.drawText(item.productName.take(34), MARGIN + 4f, y, boldPaint)
            c.drawText("${item.quantity}", 344f, y, bodyPaint)
            c.drawText(FormatUtils.formatCurrency(item.unitPrice, settings.currencySymbol), 395f, y, bodyPaint)
            c.drawText(FormatUtils.formatCurrency(item.lineTotal, settings.currencySymbol), 485f, y, bodyPaint)
            y += 13f
            if (item.modelOrImei.isNotBlank()) {
                wrapPdfText("Model/Serial: ${item.modelOrImei}", 78).forEach { line ->
                    c.drawText(line, MARGIN + 8f, y, subPaint)
                    y += 12f
                }
            }
            c.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
            y += 14f
        }

        y += 8f
        fun drawSummaryRow(label: String, value: String, isBold: Boolean = false) {
            val p = if (isBold) boldPaint else bodyPaint
            c.drawText(label, 350f, y, p)
            c.drawText(value, 470f, y, p)
            y += 16f
        }
        drawSummaryRow("Subtotal:", FormatUtils.formatCurrency(sale.subtotal, settings.currencySymbol))
        drawSummaryRow("Discount:", FormatUtils.formatCurrency(sale.discountAmount, settings.currencySymbol))
        drawSummaryRow("Grand Total:", FormatUtils.formatCurrency(sale.grandTotal, settings.currencySymbol), true)
        drawSummaryRow("Paid Amount:", FormatUtils.formatCurrency(sale.paidAmount, settings.currencySymbol))
        drawSummaryRow("Remaining:", FormatUtils.formatCurrency(sale.remainingAmount, settings.currencySymbol), true)

        y += 32f
        c.drawLine(MARGIN, y, MARGIN + 160f, y, linePaint)
        c.drawLine(PAGE_WIDTH - MARGIN - 160f, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 14f
        c.drawText("Customer Signature", MARGIN + 20f, y, subPaint)
        c.drawText("Authorized Signature (${sale.cashierName})", PAGE_WIDTH - MARGIN - 165f, y, subPaint)
        y += 24f
        c.drawText("Thank you for shopping with ${settings.businessName}!", MARGIN, y, subPaint)

        doc.finishPage(page)
        val outFile = File(exportDir(context), "Receipt_${sale.invoiceNumber}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateInstallmentAgreementPdf(
        context: Context,
        settings: BusinessSettings,
        contract: InstallmentContractEntity,
        schedules: List<InstallmentScheduleEntity>
    ): File {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var c = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        var y = MARGIN + 8f
        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - MARGIN) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                c = page.canvas
                y = MARGIN + 10f
            }
        }

        c.drawText(settings.businessName, MARGIN, y, titlePaint)
        y += 14f
        c.drawText("${settings.businessAddress} | Tel: ${settings.businessPhone}", MARGIN, y, subPaint)
        y += 16f
        c.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 20f

        c.drawText("INSTALLMENT SALE & FINANCING AGREEMENT", MARGIN, y, sectionPaint)
        c.drawText("Contract #: ${contract.invoiceNumber}", PAGE_WIDTH - MARGIN - 175f, y, boldPaint)
        y += 14f
        c.drawText("Agreement Date: ${FormatUtils.formatDate(contract.agreementDate)}", MARGIN, y, bodyPaint)
        y += 18f

        // Customer & Guarantor
        c.drawText("1. BUYER & GUARANTOR PARTICULARS", MARGIN, y, sectionPaint)
        y += 14f
        c.drawText("Buyer Name: ${contract.customerName}   S/O: ${contract.customerFatherName.ifBlank { "-" }}", MARGIN, y, bodyPaint)
        y += 13f
        c.drawText("CNIC: ${contract.customerCnic.ifBlank { "-" }}   Mobile: ${contract.customerPhone}   WhatsApp: ${contract.customerWhatsapp.ifBlank { contract.customerPhone }}", MARGIN, y, bodyPaint)
        y += 13f
        c.drawText("Address: ${contract.customerAddress}, ${contract.customerCity}", MARGIN, y, bodyPaint)
        y += 15f
        val guarantorText = if (contract.guarantorName.isNotBlank() || contract.guarantorPhone.isNotBlank() || contract.guarantorCnic.isNotBlank()) {
            "Guarantor: ${contract.guarantorName.ifBlank { "-" }}   CNIC: ${contract.guarantorCnic.ifBlank { "-" }}   Phone: ${contract.guarantorPhone.ifBlank { "-" }}"
        } else {
            "Guarantor: Not Required / Optional"
        }
        c.drawText(guarantorText, MARGIN, y, bodyPaint)
        y += 13f
        if (contract.guarantorAddress.isNotBlank()) {
            c.drawText("Guarantor Address: ${contract.guarantorAddress}", MARGIN, y, bodyPaint)
            y += 13f
        }
        y += 5f

        // Product & Financial Plan
        c.drawText("2. FINANCED PRODUCT & PAYMENT PLAN", MARGIN, y, sectionPaint)
        y += 14f
        c.drawText("Product: ${contract.productBrand} ${contract.productName} (${contract.productModel})", MARGIN, y, boldPaint)
        y += 13f
        val serialLines = contract.productSerialOrImei.ifBlank { "N/A" }.split(" | ")
        serialLines.forEachIndexed { idx, part ->
            val wrapped = wrapPdfText(part, 74)
            wrapped.forEachIndexed { wIdx, wLine ->
                val prefix = if (idx == 0 && wIdx == 0) "Unit ID / Docs: " else "               "
                c.drawText("$prefix$wLine", MARGIN, y, bodyPaint)
                y += 13f
            }
        }
        y += 2f
        c.drawText("Cash Price: ${FormatUtils.formatCurrency(contract.cashSalePrice, settings.currencySymbol)}   |   Installment Price: ${FormatUtils.formatCurrency(contract.installmentSalePrice, settings.currencySymbol)}", MARGIN, y, bodyPaint)
        y += 13f
        c.drawText("Special Discount: ${FormatUtils.formatCurrency(contract.specialDiscount, settings.currencySymbol)}   |   Down Payment: ${FormatUtils.formatCurrency(contract.downPayment, settings.currencySymbol)}   |   Advance: ${FormatUtils.formatCurrency(contract.advancePayment, settings.currencySymbol)}", MARGIN, y, bodyPaint)
        y += 13f
        c.drawText("Remaining Financed Amount: ${FormatUtils.formatCurrency(contract.remainingAmount, settings.currencySymbol)}   |   ${contract.numberOfInstallments} ${contract.frequency.label} Installments @ ${FormatUtils.formatCurrency(contract.installmentAmount, settings.currencySymbol)}", MARGIN, y, boldPaint)
        y += 13f
        c.drawText("Late Payment Policy: ${FormatUtils.formatCurrency(contract.lateFeePerDay, settings.currencySymbol)} per overdue day after due date.", MARGIN, y, bodyPaint)
        y += 18f

        // Schedule Table
        c.drawText("3. PAYMENT SCHEDULE", MARGIN, y, sectionPaint)
        y += 14f
        c.drawText("#", MARGIN, y, boldPaint)
        c.drawText("Due Date", MARGIN + 40f, y, boldPaint)
        c.drawText("Installment Amount", MARGIN + 180f, y, boldPaint)
        c.drawText("Paid", MARGIN + 320f, y, boldPaint)
        c.drawText("Status", MARGIN + 430f, y, boldPaint)
        y += 6f
        c.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 13f

        schedules.forEach { s ->
            ensureSpace(16f)
            c.drawText("${s.installmentNumber}", MARGIN, y, bodyPaint)
            c.drawText(FormatUtils.formatDate(s.dueDate), MARGIN + 40f, y, bodyPaint)
            c.drawText(FormatUtils.formatCurrency(s.dueAmount, settings.currencySymbol), MARGIN + 180f, y, bodyPaint)
            c.drawText(FormatUtils.formatCurrency(s.paidAmount, settings.currencySymbol), MARGIN + 320f, y, bodyPaint)
            c.drawText(s.status.label, MARGIN + 430f, y, bodyPaint)
            y += 14f
        }

        y += 12f
        ensureSpace(130f)
        c.drawText("4. TERMS & CONDITIONS", MARGIN, y, sectionPaint)
        y += 14f
        settings.agreementTerms.lines().forEach { line ->
            val words = line.split(" ")
            var current = ""
            words.forEach { w ->
                val test = if (current.isEmpty()) w else "$current $w"
                if (bodyPaint.measureText(test) > PAGE_WIDTH - 2 * MARGIN) {
                    ensureSpace(14f)
                    c.drawText(current, MARGIN, y, subPaint)
                    y += 12f
                    current = w
                } else {
                    current = test
                }
            }
            if (current.isNotEmpty()) {
                ensureSpace(14f)
                c.drawText(current, MARGIN, y, subPaint)
                y += 12f
            }
        }

        y += 32f
        ensureSpace(50f)
        c.drawLine(MARGIN, y, MARGIN + 140f, y, linePaint)
        c.drawLine(MARGIN + 185f, y, MARGIN + 325f, y, linePaint)
        c.drawLine(MARGIN + 370f, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 13f
        c.drawText("Customer Signature", MARGIN + 15f, y, subPaint)
        c.drawText("Guarantor Signature", MARGIN + 200f, y, subPaint)
        c.drawText("Shop Owner Signature", MARGIN + 385f, y, subPaint)

        doc.finishPage(page)
        val outFile = File(exportDir(context), "Agreement_${contract.invoiceNumber}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateInstallmentPaymentReceiptPdf(
        context: Context,
        settings: BusinessSettings,
        contract: InstallmentContractEntity,
        payment: InstallmentPaymentEntity
    ): File {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, 520, 1).create())
        val c = page.canvas
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 11f
        }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        var y = 42f
        c.drawText(settings.businessName, MARGIN, y, titlePaint)
        y += 16f
        c.drawText("INSTALLMENT PAYMENT RECEIPT • ${payment.receiptNumber}", MARGIN, y, boldPaint)
        y += 14f
        c.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 22f

        val rows = listOf(
            "Date & Time:" to FormatUtils.formatDateTime(payment.paymentDate),
            "Contract / Invoice #:" to contract.invoiceNumber,
            "Customer:" to "${contract.customerName} (${contract.customerPhone})",
            "Financed Product:" to "${contract.productBrand} ${contract.productName}",
            "Installment Paid:" to FormatUtils.formatCurrency(payment.amountPaid, settings.currencySymbol),
            "Late Fee Paid:" to FormatUtils.formatCurrency(payment.lateFeePaid, settings.currencySymbol),
            "Payment Method:" to payment.paymentMethod.label,
            "Remaining Balance:" to FormatUtils.formatCurrency(
                (contract.remainingAmount - contract.totalPaidTowardInstallments).coerceAtLeast(0.0),
                settings.currencySymbol
            ),
            "Collected By:" to payment.collectedBy
        )
        rows.forEach { (k, v) ->
            c.drawText(k, MARGIN, y, boldPaint)
            c.drawText(v, MARGIN + 170f, y, bodyPaint)
            y += 20f
        }

        y += 24f
        c.drawLine(MARGIN, y, MARGIN + 180f, y, linePaint)
        y += 14f
        c.drawText("Authorized Collector Signature", MARGIN, y, bodyPaint)

        doc.finishPage(page)
        val outFile = File(exportDir(context), "InstallmentReceipt_${payment.receiptNumber}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateReportPdf(
        context: Context,
        settings: BusinessSettings,
        reportTitle: String,
        dateRangeLabel: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var c = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        var y = MARGIN + 8f
        c.drawText("${settings.businessName} — $reportTitle", MARGIN, y, titlePaint)
        y += 14f
        c.drawText("Period: $dateRangeLabel   |   Generated: ${FormatUtils.formatDateTime(System.currentTimeMillis())}", MARGIN, y, bodyPaint)
        y += 16f

        val colWidth = (PAGE_WIDTH - 2 * MARGIN) / headers.size.coerceAtLeast(1)
        headers.forEachIndexed { i, h ->
            c.drawText(h.take(18), MARGIN + i * colWidth, y, boldPaint)
        }
        y += 6f
        c.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 14f

        rows.forEach { row ->
            if (y + 18f > PAGE_HEIGHT - MARGIN) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                c = page.canvas
                y = MARGIN + 10f
            }
            row.forEachIndexed { i, cell ->
                c.drawText(cell.take(20), MARGIN + i * colWidth, y, bodyPaint)
            }
            y += 15f
        }

        doc.finishPage(page)
        val safeName = reportTitle.replace(Regex("[^A-Za-z0-9_]"), "_")
        val outFile = File(exportDir(context), "${safeName}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateCsvReport(
        context: Context,
        reportTitle: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val safeName = reportTitle.replace(Regex("[^A-Za-z0-9_]"), "_")
        val outFile = File(exportDir(context), "${safeName}_${System.currentTimeMillis()}.csv")
        outFile.bufferedWriter().use { writer ->
            fun escape(cell: String): String = "\"${cell.replace("\"", "\"\"")}\""
            writer.appendLine(headers.joinToString(",") { escape(it) })
            rows.forEach { row ->
                writer.appendLine(row.joinToString(",") { escape(it) })
            }
        }
        return outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, preferWhatsApp: Boolean = false) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Shared from ElectroPOS")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (preferWhatsApp) {
                setPackage("com.whatsapp")
            }
        }
        try {
            context.startActivity(
                if (preferWhatsApp) intent else Intent.createChooser(intent, "Share Document")
            )
        } catch (_: Exception) {
            // Fallback to generic share sheet if WhatsApp is not installed
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(fallback, "Share Document"))
        }
    }

    fun printPdf(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    private fun wrapPdfText(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val lines = mutableListOf<String>()
        var remaining = text.trim()
        while (remaining.length > maxChars) {
            val splitAt = remaining.lastIndexOf(' ', maxChars).takeIf { it > maxChars / 3 }
                ?: remaining.lastIndexOf(',', maxChars).takeIf { it > maxChars / 3 }
                ?: maxChars
            lines.add(remaining.substring(0, splitAt).trim())
            remaining = remaining.substring(splitAt).trimStart(' ', ',')
        }
        if (remaining.isNotBlank()) lines.add(remaining)
        return lines
    }
}
