package com.truwrk.efoy.enrichment

import android.util.Log
import com.truwrk.efoy.util.DateTimeUtils
import org.jsoup.Jsoup

object AwashScraper {
    private const val TAG = "AwashScraper"

    fun parseHtmlReceipt(html: String): EnrichmentData {
        return try {
            val doc = Jsoup.parse(html)
            val infoTable = doc.select("table.info-table").last() ?: return EnrichmentData(rawJson = html)
            val rows = infoTable.select("tr")
            
            val dataMap = mutableMapOf<String, String>()
            for (row in rows) {
                val cells = row.select("td")
                if (cells.size >= 3) {
                    val key = cells[0].text().trim()
                    val value = cells[2].text().trim()
                    dataMap[key] = value
                }
            }

            val transactionType = dataMap["Transaction Type"] ?: ""
            val receiverName = when {
                transactionType.contains("Telebirr Transfer", ignoreCase = true) -> {
                    val name = dataMap["Customer Name"]
                    val phone = dataMap["Phone Number"]
                    if (name != null && phone != null) "$name - $phone" else name
                }
                transactionType.contains("Telebirr Agent", ignoreCase = true) -> {
                    val agent = dataMap["Agent"]
                    val code = dataMap["Agent Code"]
                    if (agent != null && code != null) "$agent - $code" else agent
                }
                else -> dataMap["Receiver Name"]
            }

            val destinationAccount = when {
                transactionType.contains("Telebirr Agent", ignoreCase = true) -> {
                    dataMap["Agent Code"]?.let { "$it/AGENT" }
                }
                else -> dataMap["Receiver Account"]
            }

            EnrichmentData(
                reason = dataMap["Reason"],
                transactionDate = DateTimeUtils.parseToTimestamp(dataMap["Transaction Time"] ?: dataMap["Transaction Date"]),
                beneficiaryName = receiverName,
                payerName = dataMap["Sender Name"],
                receiverName = receiverName,
                customerName = dataMap["Customer Name"],
                transactionNumber = dataMap["Transaction ID"],
                transactionType = dataMap["Transaction Type"],
                sourceAccount = dataMap["Source Account"] ?: dataMap["Sender Account"],
                destinationAccount = destinationAccount,
                rawJson = html
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing Awash HTML receipt", e)
            EnrichmentData(rawJson = html)
        }
    }

    fun isAwashUrl(url: String): Boolean {
        return url.contains("awashpay.awashbank.com")
    }
}
