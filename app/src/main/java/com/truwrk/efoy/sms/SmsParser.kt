package com.truwrk.efoy.sms

import android.util.Log

data class ParsedSms(
    val platform: String,
    val amount: Double,
    val serviceFee: Double,
    val direction: String,
    val transactionNumber: String?,
    val balanceAfter: Double?,
    val sourceAccount: String?,
    val destinationAccount: String?,
    val receiptUrl: String?,
    val paymentDate: String? = null,
    val reason: String? = null
)

object SmsParser {
    private const val TAG = "SmsParser"

    // Generic Patterns
    private val urlRegex = Regex("https?://\\S+")

    // CBE Specific Patterns
    private val cbeTransferredRegex = Regex("transferred ETB\\s*([\\d,]+\\.?\\d*) from account (.*?) to account (.*?)(?=\\.)", RegexOption.IGNORE_CASE)
    private val cbeReceivedRegex = Regex("received ETB\\s*([\\d,]+\\.?\\d*) from account (.*?) to your account (.*?)(?=\\.)", RegexOption.IGNORE_CASE)
    private val cbeDebitRegex = Regex("debit transaction of ETB\\s*([\\d,]+\\.?\\d*)\\.?\\s+has occurred on your account (.*?)(?=\\.)", RegexOption.IGNORE_CASE)
    private val cbeCreditedRegex = Regex("Account (.*?) has been credited with ETB\\s*([\\d,]+\\.?\\d*)", RegexOption.IGNORE_CASE)
    
    private val cbeServiceChargeRegex = Regex("Service charge of ETB\\s*([\\d,]+\\.?\\d*)", RegexOption.IGNORE_CASE)
    private val cbeVatRegex = Regex("VAT\\(15%\\) of ETB\\s*([\\d,]+\\.?\\d*)", RegexOption.IGNORE_CASE)
    private val cbeDisasterRecoveryRegex = Regex("Disaster Recovery\\(5%\\) of\\s*([\\d,]+\\.?\\d*)", RegexOption.IGNORE_CASE)
    private val cbeBalanceRegex = Regex("balance is ETB\\s*([\\d,]+\\.?\\d*)", RegexOption.IGNORE_CASE)

    // Telebirr Specific Patterns
    private val teleTransferredRegex = Regex("transferred ETB\\s*([\\d,]+\\.?\\d*) to (.*?) on", RegexOption.IGNORE_CASE)
    private val teleReceivedRegex = Regex("received\\s+ETB\\s+([\\d,]+\\.?\\d*) by transaction number (\\w+) on .* from (.*?) to your telebirr Account (.*?)(?=\\.)", RegexOption.IGNORE_CASE)
    private val telePaidRegex = Regex("paid ETB\\s*([\\d,]+\\.?\\d*) for goods purchased from (.*?) on", RegexOption.IGNORE_CASE)
    
    private val teleTransactionNumberRegex = Regex("transaction number is\\s*(\\w+)", RegexOption.IGNORE_CASE)
    private val teleServiceFeeRegex = Regex("service fee is\\s*ETB\\s*([\\d,]+\\.?\\d*)", RegexOption.IGNORE_CASE)
    private val teleVatRegex = Regex("VAT on the service fee is ETB\\s*([\\d,]+\\.?\\d*)", RegexOption.IGNORE_CASE)
    private val teleBalanceRegex = Regex("balance is ETB\\s*([\\d,]+\\.?\\d*)", RegexOption.IGNORE_CASE)

    fun parse(message: String, sender: String): ParsedSms? {
        return try {
            if (sender.contains("CBE", ignoreCase = true)) {
                parseCbe(message)
            } else if (sender == "127") {
                parseTelebirr(message)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing SMS: $message", e)
            null
        }
    }

    private fun parseCbe(message: String): ParsedSms? {
        val amount: Double
        val direction: String
        var source: String? = null
        var destination: String? = null

        val transferredMatch = cbeTransferredRegex.find(message)
        val receivedMatch = cbeReceivedRegex.find(message)
        val debitMatch = cbeDebitRegex.find(message)
        val creditedMatch = cbeCreditedRegex.find(message)

        if (transferredMatch != null) {
            amount = cleanAmount(transferredMatch.groupValues[1])
            direction = "OUT"
            source = transferredMatch.groupValues[2]
            destination = transferredMatch.groupValues[3]
        } else if (debitMatch != null) {
            amount = cleanAmount(debitMatch.groupValues[1])
            direction = "OUT"
            source = debitMatch.groupValues[2]
        } else if (receivedMatch != null) {
            amount = cleanAmount(receivedMatch.groupValues[1])
            direction = "IN"
            source = receivedMatch.groupValues[2]
            destination = receivedMatch.groupValues[3]
        } else if (creditedMatch != null) {
            amount = cleanAmount(creditedMatch.groupValues[2])
            direction = "IN"
            destination = creditedMatch.groupValues[1]
        } else {
            return null
        }

        val serviceCharge = cbeServiceChargeRegex.find(message)?.groupValues?.get(1)?.let { cleanAmount(it) } ?: 0.0
        val vat = cbeVatRegex.find(message)?.groupValues?.get(1)?.let { cleanAmount(it) } ?: 0.0
        val dr = cbeDisasterRecoveryRegex.find(message)?.groupValues?.get(1)?.let { cleanAmount(it) } ?: 0.0
        val totalFee = serviceCharge + vat + dr

        val balance = cbeBalanceRegex.find(message)?.groupValues?.get(1)?.let { cleanAmount(it) }
        val url = urlRegex.find(message)?.value
        
        // Extract transaction number from URL if possible
        val txNumber = url?.let {
            if (it.contains("BranchReceipt/")) {
                it.substringAfter("BranchReceipt/").substringBefore("&")
            } else if (it.contains("v2-")) {
                it.substringAfter("v2-")
            } else null
        }

        return ParsedSms(
            platform = "CBE",
            amount = amount,
            serviceFee = totalFee,
            direction = direction,
            transactionNumber = txNumber,
            balanceAfter = balance,
            sourceAccount = source,
            destinationAccount = destination,
            receiptUrl = url
        )
    }

    private fun parseTelebirr(message: String): ParsedSms? {
        val amount: Double
        val direction: String
        var source: String? = null
        var destination: String? = null
        var txNumber: String? = null

        val transferredMatch = teleTransferredRegex.find(message)
        val receivedMatch = teleReceivedRegex.find(message)
        val paidMatch = telePaidRegex.find(message)

        if (transferredMatch != null) {
            amount = cleanAmount(transferredMatch.groupValues[1])
            direction = "OUT"
            destination = transferredMatch.groupValues[2]
        } else if (paidMatch != null) {
            amount = cleanAmount(paidMatch.groupValues[1])
            direction = "OUT"
            destination = paidMatch.groupValues[2]
        } else if (receivedMatch != null) {
            amount = cleanAmount(receivedMatch.groupValues[1])
            direction = "IN"
            txNumber = receivedMatch.groupValues[2]
            source = receivedMatch.groupValues[3]
            destination = receivedMatch.groupValues[4]
        } else {
            return null
        }

        if (txNumber == null) {
            txNumber = teleTransactionNumberRegex.find(message)?.groupValues?.get(1)
        }
        
        val serviceFee = teleServiceFeeRegex.find(message)?.groupValues?.get(1)?.let { cleanAmount(it) } ?: 0.0
        val vat = teleVatRegex.find(message)?.groupValues?.get(1)?.let { cleanAmount(it) } ?: 0.0
        val totalFee = serviceFee + vat

        val balance = teleBalanceRegex.find(message)?.groupValues?.get(1)?.let { cleanAmount(it) }
        val url = urlRegex.find(message)?.value

        return ParsedSms(
            platform = "TELEBIRR",
            amount = amount,
            serviceFee = totalFee,
            direction = direction,
            transactionNumber = txNumber,
            balanceAfter = balance,
            sourceAccount = source,
            destinationAccount = destination,
            receiptUrl = url
        )
    }

    private fun cleanAmount(amountStr: String): Double {
        return amountStr.replace(",", "").toDoubleOrNull() ?: 0.0
    }
}
