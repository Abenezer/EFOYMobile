package com.truwrk.efoy.enrichment

import android.util.Log
import kotlinx.serialization.json.*
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class CbeEnrichmentData(
    val reason: String? = null,
    val paymentDate: String? = null,
    val beneficiaryName: String? = null,
    val rawJson: String? = null
)

object CbeScraper {
    private const val TAG = "CbeScraper"
    private val jsonParser = Json { ignoreUnknownKeys = true }

    fun parseJsonResponse(jsonString: String): CbeEnrichmentData {
        return try {
            val json = jsonParser.parseToJsonElement(jsonString).jsonObject
            
            val reason = json["debitTheirRef"]?.jsonPrimitive?.contentOrNull 
                ?: json["paymentDetails"]?.jsonArray?.getOrNull(0)?.jsonPrimitive?.contentOrNull
            
            val beneficiaryName = json["creditAccountHolder"]?.jsonPrimitive?.contentOrNull
            
            val rawDate = json["dateTimes"]?.jsonArray?.getOrNull(0)?.jsonPrimitive?.contentOrNull
            val formattedDate = rawDate?.let { formatDate(it) }

            CbeEnrichmentData(
                reason = reason,
                paymentDate = formattedDate ?: rawDate,
                beneficiaryName = beneficiaryName,
                rawJson = jsonString
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing CBE JSON response", e)
            CbeEnrichmentData(rawJson = jsonString)
        }
    }

    private fun formatDate(dateStr: String): String? {
        return try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            inputFormat.timeZone = TimeZone.getTimeZone("UTC")
            val date = inputFormat.parse(dateStr)
            
            val outputFormat = SimpleDateFormat("MMM dd, yyyy, h:mm a", Locale.getDefault())
            date?.let { outputFormat.format(it) }
        } catch (e: Exception) {
            null
        }
    }

    fun getApiUrlFromReceiptUrl(receiptUrl: String): String? {
        val id = receiptUrl.substringAfterLast("/")
        if (id.startsWith("v2-")) {
            return "https://mb.cbe.com.et/api/v1/transactions/public/transaction-detail/$id"
        }
        return null
    }
}
