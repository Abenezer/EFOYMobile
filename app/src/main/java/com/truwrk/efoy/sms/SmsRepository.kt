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
    private val templateRepository = SmsTemplateRepository(context)

    suspend fun syncRecentSms(limit: Int = 20): List<Long> {
        return fetchAndSaveSms(limit = limit)
    }

    suspend fun syncSmsInRange(fromTimestamp: Long, toTimestamp: Long): List<Long> {
        // Add 24 hours to toTimestamp to include the entire end day
        return fetchAndSaveSms(afterTimestamp = fromTimestamp, beforeTimestamp = toTimestamp + 86400000)
    }

    suspend fun loadMoreSms(beforeTimestamp: Long, afterTimestamp: Long? = null, limit: Int = 20): List<Long> {
        return fetchAndSaveSms(beforeTimestamp = beforeTimestamp, afterTimestamp = afterTimestamp, limit = limit)
    }

    suspend fun loadNewerSms(afterTimestamp: Long, beforeTimestamp: Long? = null, limit: Int = 20): List<Long> {
        return fetchAndSaveSms(afterTimestamp = afterTimestamp, beforeTimestamp = beforeTimestamp, limit = limit)
    }

    private suspend fun fetchAndSaveSms(
        beforeTimestamp: Long? = null,
        afterTimestamp: Long? = null,
        limit: Int? = null
    ): List<Long> = withContext(Dispatchers.IO) {
        val newIds = mutableListOf<Long>()
        
        val config = templateRepository.getTemplates()
        val platforms = config?.platforms ?: emptyList()
        
        if (platforms.isEmpty()) {
            Log.w("SmsRepository", "No platforms configured for SMS sync")
            return@withContext emptyList()
        }

        val selection = StringBuilder()
        val selectionArgs = mutableListOf<String>()

        // Dynamically build selection based on platform names and sender regex hints
        val patterns = mutableSetOf<String>()
        platforms.forEach { platform ->
            patterns.add("%${platform.name}%")
            if (platform.senderRegex.all { it.isDigit() }) {
                patterns.add(platform.senderRegex)
            } else {
                // Extract possible keywords from regex: e.g. "(?i).*Abyssinia.*|(?i).*BOA.*" -> "Abyssinia", "BOA"
                val keywords = platform.senderRegex
                    .replace("(?i)", "")
                    .replace(".*", "")
                    .split("|")
                    .map { it.trim().removeSurrounding("(", ")") }
                    .filter { it.length > 2 }
                
                keywords.forEach { patterns.add("%$it%") }
            }
        }

        if (patterns.isNotEmpty()) {
            selection.append("(")
            patterns.forEachIndexed { index, pattern ->
                if (index > 0) selection.append(" OR ")
                if (pattern.contains("%")) {
                    selection.append("${Telephony.Sms.ADDRESS} LIKE ?")
                } else {
                    selection.append("${Telephony.Sms.ADDRESS} = ?")
                }
                selectionArgs.add(pattern)
            }
            selection.append(")")
        }

        if (beforeTimestamp != null) {
            if (selection.isNotEmpty()) selection.append(" AND ")
            selection.append("${Telephony.Sms.DATE} < ?")
            selectionArgs.add(beforeTimestamp.toString())
        }

        if (afterTimestamp != null) {
            if (selection.isNotEmpty()) selection.append(" AND ")
            selection.append("${Telephony.Sms.DATE} >= ?")
            selectionArgs.add(afterTimestamp.toString())
        }

        val sortOrder = if (limit != null) {
            "${Telephony.Sms.DATE} DESC LIMIT $limit"
        } else {
            "${Telephony.Sms.DATE} DESC"
        }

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
