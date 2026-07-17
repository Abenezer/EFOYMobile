package com.truwrk.efoy.data

import androidx.room3.Embedded
import androidx.room3.Relation

data class TransactionWithContext(
    @Embedded val transaction: Transaction,
    @Relation(
        parentColumns = ["id"],
        entityColumns = ["transactionId"]
    )
    val context: TransactionContext?
)
