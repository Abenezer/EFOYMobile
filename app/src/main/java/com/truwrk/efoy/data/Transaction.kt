package com.truwrk.efoy.data

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["transactionNumber"], unique = true),
        Index(value = ["receiptUrl"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["transactionDate"]),
        Index(value = ["accountId"])
    ]
)
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val accountId: Int? = null,
    val amount: Double,
    val serviceFee: Double = 0.0,
    val currency: String = "ETB",
    val direction: String, // "IN" or "OUT"
    val platform: String, // "CBE" or "TELEBIRR"
    val transactionNumber: String? = null,
    val balanceAfter: Double? = null,
    val sourceAccount: String? = null,
    val destinationAccount: String? = null,
    val receiptUrl: String? = null,
    val rawMessage: String,
    val timestamp: Long,
    val scrapedMerchantName: String? = null,
    val payerName: String? = null,
    val receiverName: String? = null,
    val reason: String? = null,
    val transactionDate: Long? = null,
    val transactionType: String? = null,
    val enrichmentJson: String? = null,
    val metaDataJson: String? = null,
    val counterpartyAccountId: Int? = null,
    val movementType: String? = null
)
