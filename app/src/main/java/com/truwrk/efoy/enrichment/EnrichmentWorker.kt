package com.truwrk.efoy.enrichment

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.truwrk.efoy.data.AppDatabase
import com.truwrk.efoy.util.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

class EnrichmentWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val transactionId = inputData.getInt("transaction_id", -1)
        if (transactionId == -1) return@withContext Result.failure()

        val database = AppDatabase.getDatabase(applicationContext)
        val transactionDao = database.transactionDao()
        val transaction = transactionDao.getTransactionById(transactionId) ?: return@withContext Result.failure()

        val receiptUrl = transaction.receiptUrl ?: return@withContext Result.success()
        val platform = EnrichmentDetector.detectPlatform(receiptUrl) ?: return@withContext Result.success()
        val apiUrl = EnrichmentDetector.getApiUrl(receiptUrl, platform) ?: return@withContext Result.success()
        
        val isAwash = platform == "AWASH"
        val isTelebirr = platform == "TELEBIRR"

        try {
            val client = NetworkClient.client
            val requestBuilder = Request.Builder()
                .url(apiUrl)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8,application/signed-exchange;v=b3;q=0.7")
                .header("Accept-Language", "en-GB,en-US;q=0.9,en;q=0.8,am;q=0.7")
                .header("Cache-Control", "no-cache")
                .header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/150.0.0.0 Safari/537.36")

            if (isAwash) {
                requestBuilder.header("Cookie", "TS01e4acd8=01cd866c1b195e57d279accf03a0e053b048d06e8d45f8020a7ead9e346c870286b7b213084207116c7e644172a2970a555917517b; TS01121d40=01c24555c7b073cc6eaf1fc8f3801e482ca0bcf08238217b477860ab9f4263b0f3b22c1e25be886f43dad1a7ff17a865e662ed5d9aa3ebdf6150f582adbc2814a0573f7629")
            } else if (isTelebirr) {
                requestBuilder.header("Pragma", "no-cache")
                requestBuilder.header("Sec-Fetch-Dest", "document")
                requestBuilder.header("Sec-Fetch-Mode", "navigate")
                requestBuilder.header("Sec-Fetch-Site", "none")
                requestBuilder.header("Upgrade-Insecure-Requests", "1")
            } else {
                requestBuilder.header("Origin", "https://mbreciept.cbe.com.et")
                requestBuilder.header("Referer", "https://mbreciept.cbe.com.et/")
                requestBuilder.header("Accept", "application/json")
                requestBuilder.header("x-app-id", "d1292e42-7400-49de-a2d3-9731caa4c819")
                requestBuilder.header("x-app-version", "0a01980b-9859-1369-8198-59f403820000")
            }

            val request = requestBuilder.build()
            
            val response = client.newCall(request).execute()
            
            if (response.isSuccessful) {
                val enrichmentData = if (isAwash) {
                    val htmlResponse = response.body?.string()
                    if (htmlResponse != null) {
                        AwashScraper.parseHtmlReceipt(htmlResponse)
                    } else null
                } else if (isTelebirr) {
                    val htmlResponse = response.body?.string()
                    if (htmlResponse != null) {
                        TelebirrScraper.parseHtmlReceipt(htmlResponse)
                    } else null
                } else if (CbeScraper.isPdfUrl(apiUrl)) {
                    val inputStream = response.body?.byteStream()
                    if (inputStream != null) {
                        CbeScraper.parsePdfReceipt(inputStream)
                    } else {
                        null
                    }
                } else {
                    val jsonResponse = response.body?.string()
                    if (jsonResponse != null) {
                        Log.d("EnrichmentWorker", "API RESPONSE: $jsonResponse")
                        CbeScraper.parseJsonResponse(jsonResponse)
                    } else {
                        null
                    }
                }

                if (enrichmentData != null) {
                    val txNumber = enrichmentData.transactionNumber
                    val rUrl = transaction.receiptUrl
                    
                    val existingTx = when {
                        txNumber != null -> transactionDao.getTransactionByNumber(txNumber)
                        rUrl != null -> transactionDao.getTransactionByReceiptUrl(rUrl)
                        else -> null
                    }

                    if (existingTx != null && existingTx.id != transactionId) {
                        Log.d("EnrichmentWorker", "Duplicate transaction found. Deleting current entry.")
                        transactionDao.deleteTransactionById(transactionId)
                        return@withContext Result.success()
                    }

                    val updatedTransaction = transaction.copy(
                        reason = enrichmentData.reason ?: transaction.reason,
                        transactionDate = enrichmentData.transactionDate ?: transaction.transactionDate,
                        scrapedMerchantName = enrichmentData.beneficiaryName ?: transaction.scrapedMerchantName,
                        payerName = enrichmentData.payerName ?: transaction.payerName,
                        receiverName = enrichmentData.receiverName ?: transaction.receiverName,
                        transactionNumber = enrichmentData.transactionNumber ?: transaction.transactionNumber,
                        transactionType = enrichmentData.transactionType ?: transaction.transactionType,
                        sourceAccount = enrichmentData.sourceAccount ?: transaction.sourceAccount,
                        destinationAccount = enrichmentData.destinationAccount ?: transaction.destinationAccount,
                        enrichmentJson = enrichmentData.rawJson
                    )
                    
                    transactionDao.updateTransaction(updatedTransaction)
                    Log.d("EnrichmentWorker", "Enriched transaction $transactionId: reason=${enrichmentData.reason}")
                    
                    // Re-link to account with enriched data
                    com.truwrk.efoy.data.AccountManager(applicationContext).matchAndLinkTransaction(
                        transactionId = transactionId,
                        ownerName = enrichmentData.customerName
                    )

                    // Trigger notification for context capture
                    com.truwrk.efoy.notification.NotificationHelper.showContextNotification(applicationContext, updatedTransaction)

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
