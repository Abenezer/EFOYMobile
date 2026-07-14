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
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            for (sms in messages) {
                val messageBody = sms.messageBody
                val sender = sms.displayOriginatingAddress ?: "Unknown"

                if (SmsParser.isBankSms(messageBody)) {
                    val amount = SmsParser.extractAmount(messageBody)
                    if (amount != null) {
                        saveTransaction(context, sender, amount, messageBody)
                    }
                }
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
                Log.d("SmsReceiver", "Saved transaction: $amount ETB from $sender")
            } catch (e: Exception) {
                Log.e("SmsReceiver", "Error saving transaction", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
