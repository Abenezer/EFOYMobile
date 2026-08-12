package com.truwrk.efoy.notification

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.truwrk.efoy.data.AccountManager
import com.truwrk.efoy.data.AppDatabase
import com.truwrk.efoy.data.TransactionContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TransactionActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val transactionId = intent.getIntExtra(NotificationHelper.EXTRA_TRANSACTION_ID, -1)
        if (transactionId == -1) return

        val action = intent.action
        val database = AppDatabase.getDatabase(context)
        val scope = CoroutineScope(Dispatchers.IO)

        when (action) {
            NotificationHelper.ACTION_ADD_NOTE -> {
                val remoteInput = RemoteInput.getResultsFromIntent(intent)
                val input = remoteInput?.getCharSequence(NotificationHelper.KEY_TEXT_REPLY)?.toString()
                
                if (input != null) {
                    scope.launch {
                        val transactionDao = database.transactionDao()
                        val transaction = transactionDao.getTransactionById(transactionId)
                        
                        if (transaction != null) {
                            val categories = if (transaction.direction == "OUT")
                                NotificationHelper.OUT_CATEGORIES else NotificationHelper.IN_CATEGORIES

                            // Check if input is one of the emojis (reverse lookup)
                            val fullCategory = categories.find {
                                NotificationHelper.CATEGORY_EMOJI[it] == input
                            }

                            if (fullCategory != null) {
                                saveContext(database, transactionId, fullCategory, null, context)
                            } else {
                                // It's a text note
                                saveContext(database, transactionId, null, input, context)
                            }
                        }

                        dismissNotification(context, transactionId)
                    }
                }
            }
        }
    }

    private suspend fun saveContext(database: AppDatabase, transactionId: Int, category: String?, note: String?, context: Context) {
        val transactionDao = database.transactionDao()
        val existingContext = transactionDao.getContextForTransaction(transactionId)
        val transaction = transactionDao.getTransactionById(transactionId)

        val newContext = existingContext?.copy(
            assignedCategory = category ?: existingContext.assignedCategory,
            textNote = note ?: existingContext.textNote
        ) ?: TransactionContext(
            transactionId = transactionId,
            assignedCategory = category,
            textNote = note
        )
        transactionDao.insertTransactionContext(newContext)

        // Sync internal transfer state based on category
        if (category == "Transfer") {
            AccountManager(context, database).linkInternalTransfer(transactionId)
        } else if (category != null && transaction?.movementType == "InternalTransfer") {
            AccountManager(context, database).unlinkInternalTransfer(transactionId)
        }
    }

    private fun dismissNotification(context: Context, transactionId: Int) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(transactionId)
    }
}
