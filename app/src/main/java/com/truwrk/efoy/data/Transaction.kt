package com.truwrk.efoy.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val sender: String,
    val amount: Double,
    val currency: String,
    val timestamp: Long,
    val rawMessage: String
)
