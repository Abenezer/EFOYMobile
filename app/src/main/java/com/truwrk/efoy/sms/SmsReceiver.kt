package com.truwrk.efoy.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.truwrk.efoy.data.AppDatabase
import com.truwrk.efoy.data.Transaction
import com.truwrk.efoy.enrichment.EnrichmentWorker
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            if (messages.isEmpty()) return

            val fullMessage = StringBuilder()
            for (sms in messages) {
                fullMessage.append(sms.displayMessageBody)
            }
            val messageBody = fullMessage.toString()
            val sender = messages[0].displayOriginatingAddress ?: "Unknown"

            Log.d("SmsReceiver", "Received SMS from $sender: $messageBody")

            val timestamp = messages[0].timestampMillis
            val parsedSms = SmsParser.parse(messageBody, sender, timestamp)
            if (parsedSms != null) {
                Log.d("SmsReceiver", "TRANSACTION DETECTED: $parsedSms")
                saveTransaction(context.applicationContext, parsedSms, messageBody, timestamp)
            } else {
                Log.d("SmsReceiver", "Ignored non-transactional message or unknown sender: $sender")
            }
        }
    }

    private fun saveTransaction(context: Context, parsedSms: ParsedSms, rawMessage: String, timestamp: Long) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                val database = AppDatabase.getDatabase(context)
                val transaction = Transaction(
                    amount = parsedSms.amount,
                    serviceFee = parsedSms.serviceFee,
                    currency = "ETB",
                    direction = parsedSms.direction,
                    platform = parsedSms.platform,
                    transactionNumber = parsedSms.transactionNumber,
                    balanceAfter = parsedSms.balanceAfter,
                    sourceAccount = parsedSms.sourceAccount,
                    destinationAccount = parsedSms.destinationAccount,
                    receiptUrl = parsedSms.receiptUrl,
                    payerName = parsedSms.payerName,
                    receiverName = parsedSms.receiverName,
                    reason = parsedSms.reason,
                    transactionDate = parsedSms.transactionDate ?: timestamp,
                    transactionType = parsedSms.transactionType,
                    rawMessage = rawMessage,
                    timestamp = timestamp
                )
                val transactionId = database.transactionDao().insertTransaction(transaction)
                
                if (transactionId == -1L) {
                    Log.d("SmsReceiver", "Duplicate transaction ignored: ${parsedSms.transactionNumber ?: parsedSms.receiptUrl}")
                    return@launch
                }

                Log.d("SmsReceiver", "SUCCESS: Saved transaction ${parsedSms.transactionNumber}")

                // Link to account
                com.truwrk.efoy.data.AccountManager(context).matchAndLinkTransaction(transactionId.toInt())

                // Trigger Enrichment Stage if URL is present
                if (transaction.receiptUrl != null) {
                    val constraints = Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                        
                    val enrichmentWork = OneTimeWorkRequestBuilder<EnrichmentWorker>()
                        .setConstraints(constraints)
                        .setInputData(workDataOf("transaction_id" to transactionId.toInt()))
                        .build()
                    WorkManager.getInstance(context).enqueue(enrichmentWork)
                    Log.d("SmsReceiver", "Enqueued enrichment for transaction $transactionId")
                }
            } catch (e: Exception) {
                Log.e("SmsReceiver", "ERROR: Failed to save transaction", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
