package com.truwrk.efoy.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.truwrk.efoy.data.DbHelper
import com.truwrk.efoy.data.Transaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        Log.d("SmsReceiver", "onReceive: Intent received with action ${intent.action}")
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            if (messages.isEmpty()) return

            val fullMessage = StringBuilder()
            for (sms in messages) {
                fullMessage.append(sms.displayMessageBody)
            }
            val messageBody = fullMessage.toString()
            val sender = messages[0].displayOriginatingAddress ?: "Unknown"

            if (SmsParser.isBankSms(messageBody)) {
                Log.d("SmsReceiver", "TRANSACTION DETECTED: Bank message received from $sender")
                val amount = SmsParser.extractAmount(messageBody)
                if (amount != null) {
                    saveTransaction(context.applicationContext, sender, amount, messageBody)
                } else {
                    Log.d("SmsReceiver", "Bank message detected but amount not found: $messageBody")
                }
            } else {
                Log.d("SmsReceiver", "Ignored non-bank message from $sender")
            }
        }
    }

    private fun saveTransaction(context: Context, sender: String, amount: Double, rawMessage: String) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                val dbHelper = DbHelper(context)
                val transaction = Transaction(
                    sender = sender,
                    amount = amount,
                    currency = "ETB",
                    timestamp = System.currentTimeMillis(),
                    rawMessage = rawMessage
                )
                dbHelper.insertTransaction(transaction)
                Log.d("SmsReceiver", "SUCCESS: Saved transaction of $amount ETB from $sender")

                // Notify UI to refresh
                val refreshIntent = Intent("com.truwrk.efoy.TRANSACTION_RECEIVED").apply {
                    setPackage(context.packageName)
                }
                context.sendBroadcast(refreshIntent)
            } catch (e: Exception) {
                Log.e("SmsReceiver", "ERROR: Failed to save transaction", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
