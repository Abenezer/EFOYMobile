package com.truwrk.efoy.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.truwrk.efoy.data.TransactionWithContext
import com.truwrk.efoy.util.DateTimeUtils
import com.truwrk.efoy.util.StringUtils.formatAmount
import java.io.File
import java.io.FileOutputStream

object PdfExporter {
    fun generatePdf(
        context: Context,
        transactions: List<TransactionWithContext>,
        expandedStates: Map<String, Boolean>
    ): File? {
        val pdfDocument = PdfDocument()
        val paint = Paint()
        
        val titlePaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 18f
            color = Color.BLACK
        }
        val headerPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 9f
            color = Color.WHITE
        }
        val bodyPaint = Paint().apply {
            textSize = 8f
            color = Color.BLACK
        }
        val boldPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 8f
            color = Color.BLACK
        }
        val subtotalPaint = Paint().apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 8f
            color = Color.BLACK
        }

        val pageWidth = 595 // A4
        val pageHeight = 842
        var pageNumber = 1
        
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas

        var y = 50f
        canvas.drawText("Transaction Report", 40f, y, titlePaint)
        y += 40f

        val colWeights = listOf(0.18f, 0.15f, 0.25f, 0.12f, 0.15f, 0.15f)
        val colTitles = listOf("Tag / Category", "Date", "Description", "Platform", "Debit", "Credit")

        fun drawHeader(canvas: Canvas, yPos: Float) {
            val rectPaint = Paint().apply { color = 0xFF0145F2.toInt() }
            canvas.drawRect(35f, yPos - 12f, pageWidth - 35f, yPos + 6f, rectPaint)
            
            var x = 40f
            colTitles.forEachIndexed { index, title ->
                canvas.drawText(title, x, yPos, headerPaint)
                x += (pageWidth - 80f) * colWeights[index]
            }
        }

        drawHeader(canvas, y)
        y += 20f

        val grouped = transactions.groupBy { tx ->
            tx.tags.firstOrNull()?.name ?: tx.context?.assignedCategory ?: "Uncategorized"
        }

        grouped.forEach { (group, txs) ->
            if (y > pageHeight - 100) {
                pdfDocument.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas
                y = 50f
                drawHeader(canvas, y)
                y += 20f
            }

            canvas.drawText(group, 40f, y, boldPaint)
            y += 15f

            val isExpanded = expandedStates[group] ?: false
            if (isExpanded) {
                txs.forEach { tx ->
                    if (y > pageHeight - 60) {
                        pdfDocument.finishPage(page)
                        pageNumber++
                        pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                        page = pdfDocument.startPage(pageInfo)
                        canvas = page.canvas
                        y = 50f
                        drawHeader(canvas, y)
                        y += 20f
                    }

                    val date = tx.transaction.transactionDate?.let { DateTimeUtils.formatToShort(it) } ?: DateTimeUtils.formatToShort(tx.transaction.timestamp)
                    val desc = tx.context?.textNote ?: tx.transaction.reason ?: tx.transaction.scrapedMerchantName ?: ""
                    val debit = if (tx.transaction.direction == "IN") formatAmount(tx.transaction.amount) else "-"
                    val credit = if (tx.transaction.direction == "OUT") formatAmount(tx.transaction.amount) else "-"

                    var x = 40f
                    x += (pageWidth - 80f) * colWeights[0] // Skip tag col
                    canvas.drawText(date, x, y, bodyPaint)
                    x += (pageWidth - 80f) * colWeights[1]
                    val truncatedDesc = if (desc.length > 35) desc.take(32) + "..." else desc
                    canvas.drawText(truncatedDesc, x, y, bodyPaint)
                    x += (pageWidth - 80f) * colWeights[2]
                    canvas.drawText(tx.transaction.platform, x, y, bodyPaint)
                    x += (pageWidth - 80f) * colWeights[3]
                    canvas.drawText(debit, x, y, bodyPaint)
                    x += (pageWidth - 80f) * colWeights[4]
                    canvas.drawText(credit, x, y, bodyPaint)
                    
                    y += 12f
                }
            }

            // Subtotal
            val subDebit = txs.filter { it.transaction.direction == "IN" }.sumOf { it.transaction.amount }
            val subCredit = txs.filter { it.transaction.direction == "OUT" }.sumOf { it.transaction.amount }
            
            val bgPaint = Paint().apply { color = 0x1A0145F2.toInt() }
            canvas.drawRect(35f, y - 10f, pageWidth - 35f, y + 4f, bgPaint)
            
            canvas.drawText("Subtotal ($group)", 40f, y, subtotalPaint)
            var xSub = 40f + (pageWidth - 80f) * (colWeights[0] + colWeights[1] + colWeights[2] + colWeights[3])
            canvas.drawText(if (subDebit > 0) formatAmount(subDebit) else "-", xSub, y, subtotalPaint)
            xSub += (pageWidth - 80f) * colWeights[4]
            canvas.drawText(if (subCredit > 0) formatAmount(subCredit) else "-", xSub, y, subtotalPaint)
            
            y += 22f
        }

        // Grand Total
        if (y > pageHeight - 80) {
            pdfDocument.finishPage(page)
            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            page = pdfDocument.startPage(pageInfo)
            canvas = page.canvas
            y = 50f
        }

        val totalDebit = transactions.filter { it.transaction.direction == "IN" }.sumOf { it.transaction.amount }
        val totalCredit = transactions.filter { it.transaction.direction == "OUT" }.sumOf { it.transaction.amount }
        
        val totalBgPaint = Paint().apply { color = 0x800145F2.toInt() }
        canvas.drawRect(35f, y - 12f, pageWidth - 35f, y + 8f, totalBgPaint)
        
        canvas.drawText("TOTAL", 40f, y, boldPaint)
        var xTotal = 40f + (pageWidth - 80f) * (colWeights[0] + colWeights[1] + colWeights[2] + colWeights[3])
        canvas.drawText(formatAmount(totalDebit), xTotal, y, boldPaint)
        xTotal += (pageWidth - 80f) * colWeights[4]
        canvas.drawText(formatAmount(totalCredit), xTotal, y, boldPaint)
        
        y += 25f
        canvas.drawText("NET BALANCE", 40f, y, boldPaint)
        val net = totalDebit - totalCredit
        canvas.drawText(formatAmount(net), 40f + (pageWidth - 80f) * (colWeights[0] + colWeights[1] + colWeights[2] + colWeights[3] + colWeights[4]), y, boldPaint)

        pdfDocument.finishPage(page)

        val file = File(context.cacheDir, "Efoy_Report_${System.currentTimeMillis()}.pdf")
        return try {
            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            outputStream.close()
            pdfDocument.close()
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
