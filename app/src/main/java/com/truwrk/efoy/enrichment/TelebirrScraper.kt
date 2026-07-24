package com.truwrk.efoy.enrichment

import android.util.Log
import com.truwrk.efoy.util.DateTimeUtils
import org.jsoup.Jsoup

object TelebirrScraper {
    private const val TAG = "TelebirrScraper"

    fun parseHtmlReceipt(html: String): EnrichmentData {
        return try {
            val doc = Jsoup.parse(html)
            
            // Extract using table rows as the structure is mostly key-value pairs in tables
            val rows = doc.select("tr")
            val dataMap = mutableMapOf<String, String>()
            
            for (row in rows) {
                val cells = row.select("td")
                if (cells.size >= 2) {
                    val key = cells[0].text().trim()
                    val value = cells[1].text().trim()
                    if (key.isNotEmpty() && value.isNotEmpty()) {
                        dataMap[key] = value
                    }
                }
            }

            // Specific extraction for the Invoice details table which has headers
            val invoiceTable = doc.select("table").filter { 
                it.text().contains("Invoice details", ignoreCase = true) 
            }.firstOrNull()
            
            var invoiceNo: String? = null
            var paymentDate: String? = null
            
            if (invoiceTable != null) {
                val tableRows = invoiceTable.select("tr")
                // Row 0 is header "Invoice details"
                // Row 1 is headers "Invoice No.", "Payment date", "Settled Amount"
                // Row 2 is the actual data
                if (tableRows.size >= 3) {
                    val dataRow = tableRows[2].select("td")
                    if (dataRow.size >= 2) {
                        invoiceNo = dataRow[0].text().trim()
                        paymentDate = dataRow[1].text().trim()
                    }
                }
            }

            val payerName = dataMap.entries.find { it.key.contains("Payer Name", ignoreCase = true) }?.value
            val sourceAccount = dataMap.entries.find { it.key.contains("Payer telebirr no", ignoreCase = true) }?.value
            val receiverName = dataMap.entries.find { it.key.contains("Credited Party name", ignoreCase = true) }?.value
            val destinationAccount = dataMap.entries.find { it.key.contains("Credited party account no", ignoreCase = true) }?.value
            val transactionType = dataMap.entries.find { it.key.contains("Payment Mode", ignoreCase = true) }?.value
            val reason = dataMap.entries.find { it.key.contains("Payment Reason", ignoreCase = true) }?.value
            val channel = dataMap.entries.find { it.key.contains("Payment channel", ignoreCase = true) }?.value

            EnrichmentData(
                reason = if (channel != null) "$reason ($channel)" else reason,
                transactionDate = DateTimeUtils.parseToTimestamp(paymentDate),
                beneficiaryName = receiverName,
                payerName = payerName,
                receiverName = receiverName,
                transactionNumber = invoiceNo,
                transactionType = transactionType,
                sourceAccount = sourceAccount,
                destinationAccount = destinationAccount,
                rawJson = html
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing Telebirr HTML receipt", e)
            EnrichmentData(rawJson = html)
        }
    }

    fun isTelebirrUrl(url: String): Boolean {
        return url.contains("transactioninfo.ethiotelecom.et")
    }
}
