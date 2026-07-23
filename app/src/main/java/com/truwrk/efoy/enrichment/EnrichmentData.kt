package com.truwrk.efoy.enrichment

data class EnrichmentData(
    val reason: String? = null,
    val transactionDate: Long? = null,
    val beneficiaryName: String? = null,
    val payerName: String? = null,
    val receiverName: String? = null,
    val customerName: String? = null,
    val transactionNumber: String? = null,
    val transactionType: String? = null,
    val sourceAccount: String? = null,
    val destinationAccount: String? = null,
    val rawJson: String? = null
)
