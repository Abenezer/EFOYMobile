package com.truwrk.efoy.sms

import android.content.Context
import android.provider.Telephony
import android.util.Log
import com.truwrk.efoy.data.AppDatabase
import com.truwrk.efoy.data.Transaction
import com.truwrk.efoy.data.AccountManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SmsRepository(private val context: Context) {
    private val database = AppDatabase.getDatabase(context)
    private val accountManager = AccountManager(context)

    suspend fun syncRecentSms(limit: Int = 20): List<Long> {
        return fetchAndSaveSms(limit = limit)
    }

    suspend fun loadMoreSms(beforeTimestamp: Long, limit: Int = 20): List<Long> {
        return fetchAndSaveSms(beforeTimestamp = beforeTimestamp, limit = limit)
    }

    private suspend fun fetchAndSaveSms(beforeTimestamp: Long? = null, limit: Int): List<Long> = withContext(Dispatchers.IO) {
        val newIds = mutableListOf<Long>()
        val selection = StringBuilder()
        val selectionArgs = mutableListOf<String>()

        // Filter by senders: 127 (Telebirr), CBE, Awash
        selection.append("(${Telephony.Sms.ADDRESS} = ? OR ${Telephony.Sms.ADDRESS} LIKE ? OR ${Telephony.Sms.ADDRESS} LIKE ?)")
        selectionArgs.addAll(listOf("127", "%CBE%", "%AWASH%"))

        if (beforeTimestamp != null) {
            selection.append(" AND ${Telephony.Sms.DATE} < ?")
            selectionArgs.add(beforeTimestamp.toString())
        }

        val sortOrder = "${Telephony.Sms.DATE} DESC LIMIT $limit"

        val cursor = context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            selection.toString(),
            selectionArgs.toTypedArray(),
            sortOrder
        )

        cursor?.use {
            val addressIndex = it.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIndex = it.getColumnIndex(Telephony.Sms.BODY)
            val dateIndex = it.getColumnIndex(Telephony.Sms.DATE)

            while (it.moveToNext()) {
                val sender = it.getString(addressIndex)
                val body = it.getString(bodyIndex)
                val timestamp = it.getLong(dateIndex)

                val parsedSms = SmsParser.parse(body, sender, timestamp)
                if (parsedSms != null) {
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
                        rawMessage = body,
                        timestamp = timestamp
                    )
                    val id = database.transactionDao().insertTransaction(transaction)
                    if (id != -1L) {
                        Log.d("SmsRepository", "Historical transaction saved: ${parsedSms.transactionNumber ?: parsedSms.receiptUrl}")
                        
                        // Link to account and update balance
                        accountManager.matchAndLinkTransaction(id.toInt())
                        
                        newIds.add(id)
                    }
                }
            }
        }
        newIds
    }
}
