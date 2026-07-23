package com.truwrk.efoy.data

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    tableName = "transaction_contexts",
    indices = [Index(value = ["transactionId"])],
    foreignKeys = [
        ForeignKey(
            entity = Transaction::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TransactionContext(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val transactionId: Int,
    val assignedCategory: String? = null,
    val textNote: String? = null,
    val voiceNotePath: String? = null,
    val isAutoLabeled: Boolean = false
)
