package com.truwrk.efoy.data

import androidx.room3.Embedded
import androidx.room3.Junction
import androidx.room3.Relation

data class TransactionWithContext(
    @Embedded val transaction: Transaction,
    @Relation(
        parentColumns = ["id"],
        entityColumns = ["transactionId"]
    )
    val context: TransactionContext?,
    @Relation(
        parentColumns = ["counterpartyAccountId"],
        entityColumns = ["id"]
    )
    val counterpartyAccount: Account?,
    @Relation(
        parentColumns = ["id"],
        entityColumns = ["id"],
        associateBy = Junction(
            value = TransactionTagCrossRef::class,
            parentColumns = ["transactionId"],
            entityColumns = ["tagId"]
        )
    )
    val tags: List<Tag> = emptyList()
)
