package com.truwrk.efoy.enrichment

import android.util.Log
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.serialization.json.*
import com.truwrk.efoy.util.DateTimeUtils
import java.io.InputStream
import kotlinx.serialization.json.*

object CbeScraper {
    private const val TAG = "CbeScraper"
    private val jsonParser = Json { ignoreUnknownKeys = true }

    fun parseJsonResponse(jsonString: String): EnrichmentData {
        return try {
            val json = if (jsonString.trimStart().startsWith("<")) {
                // Not a JSON response, maybe XML
                Log.w(TAG, "Received non-JSON response: ${jsonString.take(100)}...")
                return EnrichmentData(rawJson = jsonString)
            } else {
                jsonParser.parseToJsonElement(jsonString).jsonObject
            }
            
            val paymentDetails = json["paymentDetails"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }?.joinToString(" ")
            val reason = if (!paymentDetails.isNullOrBlank()) paymentDetails else json["debitTheirRef"]?.jsonPrimitive?.contentOrNull
            
            val receiverName = json["creditAccountHolder"]?.jsonPrimitive?.contentOrNull
            val payerName = json["debitAccountHolder"]?.jsonPrimitive?.contentOrNull
            val destinationAccount = json["creditAccountNo"]?.jsonPrimitive?.contentOrNull
            val sourceAccount = json["debitAccountNo"]?.jsonPrimitive?.contentOrNull
            val transactionNumber = json["id"]?.jsonPrimitive?.contentOrNull
            
            val rawDate = json["dateTimes"]?.jsonArray?.getOrNull(0)?.jsonPrimitive?.contentOrNull
            val transactionDate = DateTimeUtils.parseToTimestamp(rawDate)

            EnrichmentData(
                reason = reason,
                transactionDate = transactionDate,
                beneficiaryName = receiverName,
                payerName = payerName,
                receiverName = receiverName,
                transactionNumber = transactionNumber,
                transactionType = json["transactionType"]?.jsonPrimitive?.contentOrNull,
                sourceAccount = sourceAccount,
                destinationAccount = destinationAccount,
                rawJson = jsonString
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing CBE JSON response", e)
            EnrichmentData(rawJson = jsonString)
        }
    }

    fun getApiUrlFromReceiptUrl(receiptUrl: String): String? {
        if (receiptUrl.contains("apps.cbe.com.et:100/BranchReceipt/")) {
            return receiptUrl // It's a direct PDF link
        }
        val id = receiptUrl.substringAfterLast("/")
        if (id.startsWith("v2-")) {
            return "https://mb.cbe.com.et/api/v1/transactions/public/transaction-detail/$id"
        }
        return null
    }

    fun isPdfUrl(url: String): Boolean {
        return url.contains("BranchReceipt")
    }

    fun parsePdfReceipt(inputStream: InputStream): EnrichmentData {
        return try {
            val document = PDDocument.load(inputStream)
            val stripper = PDFTextStripper()
            val text = stripper.getText(document)
            document.close()

            Log.d(TAG, "Extracted PDF Text: $text")

            val payerName = extractField(text, "Payer")
            val receiverName = extractField(text, "Receiver")
            val rawDate = extractField(text, "Payment Date & Time")
            val transactionDate = DateTimeUtils.parseToTimestamp(rawDate)
            val transactionNumber = extractField(text, "Reference No. (VAT Invoice No)")
            
            // Special handling for reason as it might be multi-line
            val reason = extractReason(text)
            
            // Extract accounts - looking for "Account" after Payer and Receiver
            val accounts = extractAccounts(text)

            EnrichmentData(
                reason = reason,
                transactionDate = transactionDate,
                beneficiaryName = receiverName,
                payerName = payerName,
                receiverName = receiverName,
                transactionNumber = transactionNumber,
                sourceAccount = accounts.first,
                destinationAccount = accounts.second,
                rawJson = text
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing CBE PDF receipt", e)
            EnrichmentData(rawJson = "Error parsing PDF: ${e.message}")
        }
    }

    private fun extractField(text: String, fieldName: String): String? {
        val lines = text.lines()
        for (i in lines.indices) {
            val line = lines[i].trim()
            if (line.startsWith(fieldName, ignoreCase = true)) {
                val value = line.substring(fieldName.length).trim().removePrefix(":").trim()
                if (value.isNotEmpty()) {
                    return value
                }
                // If value is not on the same line, check next line
                if (i + 1 < lines.size) {
                    return lines[i + 1].trim()
                }
            }
        }
        return null
    }

    private fun extractReason(text: String): String? {
        val fieldName = "Reason / Type of service"
        val lines = text.lines()
        for (i in lines.indices) {
            val line = lines[i].trim()
            if (line.startsWith(fieldName, ignoreCase = true)) {
                var reason = line.substring(fieldName.length).trim().removePrefix(":").trim()
                // Check if the next line is "Transferred Amount" to see if we should continue
                if (i + 1 < lines.size && !lines[i + 1].contains("Transferred Amount", ignoreCase = true)) {
                    reason += " " + lines[i + 1].trim()
                }
                return reason.trim()
            }
        }
        return null
    }

    private fun extractAccounts(text: String): Pair<String?, String?> {
        val lines = text.lines()
        var sourceAccount: String? = null
        var destinationAccount: String? = null
        
        for (i in lines.indices) {
            val line = lines[i].trim()
            if (line.startsWith("Payer", ignoreCase = true)) {
                if (i + 1 < lines.size && lines[i + 1].contains("Account", ignoreCase = true)) {
                    sourceAccount = lines[i + 1].substringAfter("Account").trim()
                }
            }
            if (line.startsWith("Receiver", ignoreCase = true)) {
                if (i + 1 < lines.size && lines[i + 1].contains("Account", ignoreCase = true)) {
                    destinationAccount = lines[i + 1].substringAfter("Account").trim()
                }
            }
        }
        return Pair(sourceAccount, destinationAccount)
    }
}
