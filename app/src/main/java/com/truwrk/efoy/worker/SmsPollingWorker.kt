package com.truwrk.efoy.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.truwrk.efoy.data.AppDatabase
import com.truwrk.efoy.enrichment.EnrichmentWorker
import com.truwrk.efoy.sms.SmsRepository

class SmsPollingWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        Log.d("SmsPollingWorker", "Starting periodic SMS polling...")
        
        val smsRepository = SmsRepository(applicationContext)
        val database = AppDatabase.getDatabase(applicationContext)
        
        return try {
            val newTransactionIds = smsRepository.syncRecentSms(limit = 20)
            
            if (newTransactionIds.isNotEmpty()) {
                Log.d("SmsPollingWorker", "Found ${newTransactionIds.size} new transactions during polling")
                
                for (id in newTransactionIds) {
                    val transaction = database.transactionDao().getTransactionById(id.toInt())
                    if (transaction?.receiptUrl != null) {
                        val constraints = Constraints.Builder()
                            .setRequiredNetworkType(NetworkType.CONNECTED)
                            .build()
                            
                        val enrichmentWork = OneTimeWorkRequestBuilder<EnrichmentWorker>()
                            .setConstraints(constraints)
                            .setInputData(workDataOf("transaction_id" to id.toInt()))
                            .build()
                            
                        WorkManager.getInstance(applicationContext).enqueue(enrichmentWork)
                        Log.d("SmsPollingWorker", "Enqueued enrichment for polled transaction $id")
                    }
                }
            } else {
                Log.d("SmsPollingWorker", "No new transactions found during polling")
            }
            
            Result.success()
        } catch (e: Exception) {
            Log.e("SmsPollingWorker", "Error during SMS polling", e)
            Result.retry()
        }
    }
}
