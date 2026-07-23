package com.truwrk.efoy.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val platform: String, // "CBE", "TELEBIRR", "AWASH"
    val name: String,
    val accountNumber: String,
    val ownerName: String? = null,
    val balance: Double = 0.0,
    val description: String? = null,
    val lastTransactionId: Int? = null,
    val lastTransactionDate: Long? = null
)
