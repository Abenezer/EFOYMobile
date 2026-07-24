package com.truwrk.efoy.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.truwrk.efoy.data.Transaction

object NotificationHelper {
    private const val CHANNEL_ID = "transaction_context_channel"
    private const val CHANNEL_NAME = "Transaction Context"
    private const val CHANNEL_DESC = "Notifications for adding context to transactions"

    const val ACTION_ADD_NOTE = "com.truwrk.efoy.ACTION_ADD_NOTE"
    const val EXTRA_TRANSACTION_ID = "transaction_id"
    const val KEY_TEXT_REPLY = "key_text_reply"

    // Expanded categories to match UI and provide more context
    val OUT_CATEGORIES = arrayOf("Food", "Transport", "Shopping", "Medical", "Entertainment", "Transfer", "Business", "Home", "Bills", "Other")
    val IN_CATEGORIES = arrayOf("Income", "Salary", "Loan", "Transfer", "Other")

    // Emoji mapping for notification chips
    val CATEGORY_EMOJI = mapOf(
        "Food" to "🍔",
        "Transport" to "🚖",
        "Shopping" to "🛒",
        "Medical" to "🏥",
        "Entertainment" to "🎬",
        "Transfer" to "💸",
        "Business" to "💼",
        "Home" to "🏠",
        "Bills" to "🔌",
        "Income" to "💰",
        "Salary" to "💵",
        "Loan" to "🤝",
        "Other" to "📦"
    )

    fun showContextNotification(context: Context, transaction: Transaction) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC
            }
            notificationManager.createNotificationChannel(channel)
        }

        val partyName = if (transaction.direction == "OUT") {
            transaction.scrapedMerchantName ?: transaction.receiverName ?: "Unknown Merchant"
        } else {
            transaction.payerName ?: "Unknown Sender"
        }

        val displayTitle = "${transaction.amount} ${transaction.currency} ${if (transaction.direction == "OUT") "Out" else "In"}"
        val displayContent = "[${transaction.platform}] $partyName ${if (transaction.reason != null) "(${transaction.reason})" else ""}"

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info) // Replace with app icon later
            .setContentTitle(displayTitle)
            .setContentText(displayContent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        // Add Note Action (RemoteInput with choices/chips)
        // Use only emojis for chips to save space as requested
        val fullCategories = if (transaction.direction == "OUT") OUT_CATEGORIES else IN_CATEGORIES
        val emojiChoices = fullCategories.map { CATEGORY_EMOJI[it] ?: "📦" }.toTypedArray()

        val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
            .setLabel("Add a note or select emoji...")
            .setChoices(emojiChoices)
            .build()

        val noteIntent = Intent(context, TransactionActionReceiver::class.java).apply {
            action = ACTION_ADD_NOTE
            putExtra(EXTRA_TRANSACTION_ID, transaction.id)
        }
        
        val notePendingIntent = PendingIntent.getBroadcast(
            context,
            transaction.id,
            noteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        )

        val noteAction = NotificationCompat.Action.Builder(
            0,
            "📝 Add Note",
            notePendingIntent
        ).addRemoteInput(remoteInput).build()

        builder.addAction(noteAction)

        notificationManager.notify(transaction.id, builder.build())
    }
}
