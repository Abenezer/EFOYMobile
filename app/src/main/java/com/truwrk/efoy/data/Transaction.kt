package com.truwrk.efoy.data

data class Transaction(
    val id: Int = 0,
    val sender: String,
    val amount: Double,
    val currency: String,
    val timestamp: Long,
    val rawMessage: String
)
