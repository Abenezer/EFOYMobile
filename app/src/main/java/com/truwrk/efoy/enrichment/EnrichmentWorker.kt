package com.truwrk.efoy.enrichment

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.truwrk.efoy.data.AppDatabase
import okhttp3.OkHttpClient
import okhttp3.Request

class EnrichmentWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val transactionId = inputData.getInt("transaction_id", -1)
        if (transactionId == -1) return Result.failure()

        val database = AppDatabase.getDatabase(applicationContext)
        val transactionDao = database.transactionDao()
        val transaction = transactionDao.getTransactionById(transactionId) ?: return Result.failure()

        val receiptUrl = transaction.receiptUrl ?: return Result.success()
        val apiUrl = CbeScraper.getApiUrlFromReceiptUrl(receiptUrl) ?: return Result.success()

        return try {
            val client = OkHttpClient()
            val request = Request.Builder()
                .url(apiUrl)
                .header("Accept", "*/*")
                .header("Accept-Language", "en-GB,en-US;q=0.9,en;q=0.8,am;q=0.7")
                .header("Cache-Control", "no-cache")
                .header("Origin", "https://mbreciept.cbe.com.et")
                .header("Referer", "https://mbreciept.cbe.com.et/")
                .header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/150.0.0.0 Safari/537.36")
                .header("x-app-id", "d1292e42-7400-49de-a2d3-9731caa4c819")
                .header("x-app-version", "0a01980b-9859-1369-8198-59f403820000")
                .build()
            
            val response = client.newCall(request).execute()
            
            if (response.isSuccessful) {
                val jsonResponse = response.body?.string()
                if (jsonResponse != null) {
                    Log.d("EnrichmentWorker", "API RESPONSE: $jsonResponse")
                    val enrichmentData = CbeScraper.parseJsonResponse(jsonResponse)
                    
                    val updatedTransaction = transaction.copy(
                        reason = enrichmentData.reason,
                        paymentDate = enrichmentData.paymentDate,
                        scrapedMerchantName = enrichmentData.beneficiaryName ?: transaction.scrapedMerchantName,
                        enrichmentJson = enrichmentData.rawJson
                    )
                    
                    transactionDao.updateTransaction(updatedTransaction)
                    Log.d("EnrichmentWorker", "Enriched via API transaction $transactionId: reason=${enrichmentData.reason}")
                    Result.success()
                } else {
                    Result.retry()
                }
            } else {
                Log.e("EnrichmentWorker", "API Error: ${response.code} ${response.message}")
                Result.retry()
            }
        } catch (e: Exception) {
            Log.e("EnrichmentWorker", "Error enriching transaction $transactionId", e)
            Result.retry()
        }
    }
}
