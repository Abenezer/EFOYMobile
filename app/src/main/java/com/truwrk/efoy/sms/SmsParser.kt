package com.truwrk.efoy.sms

import android.util.Log
import com.truwrk.efoy.util.DateTimeUtils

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
    val payerName: String? = null,
    val receiverName: String? = null,
    val transactionDate: Long? = null,
    val reason: String? = null,
    val transactionType: String? = null
)

object SmsParser {
    private const val TAG = "SmsParser"

    // Generic Patterns
    private val urlRegex = Regex("https?://\\S+")
    private val dearRegex = Regex("^Dear\\s+(.*?)(?=\\s+You|\\s+A\\s+debit|\\s+your|\\s+Account|\\s+has|,|\\.|\\n|$)", RegexOption.IGNORE_CASE)

    // CBE Specific Patterns
    private val cbeTransferredRegex = Regex("transferred ETB\\s*([\\d,]+\\.?\\d*) from account (.*?) to account (.*?)(?=\\s*\\.|\\s*Thanks|\\s*Your|$)", RegexOption.IGNORE_CASE)
    private val cbeReceivedRegex = Regex("received ETB\\s*([\\d,]+\\.?\\d*) from account (.*?) to your account (.*?)(?=\\s*\\.|\\s*Thanks|\\s*Your|$)", RegexOption.IGNORE_CASE)
    private val cbeDebitRegex = Regex("debit transaction of ETB\\s*([\\d,]+\\.?\\d*)\\.?\\s+has occurred on your account (.*?)(?=\\s*\\.|\\s*Thanks|\\s*Your|$)", RegexOption.IGNORE_CASE)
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
    private val teleDateRegex = Regex("on\\s+([\\d/\\-]+\\s+[\\d:]+)", RegexOption.IGNORE_CASE)

    // Awash Specific Patterns
    private val awashCreditedRegex = Regex("ETB\\s*([\\d,]+\\.?\\d*)\\s+has been credited to your account from\\s+(.*?)\\s+on", RegexOption.IGNORE_CASE)
    private val awashWithdrawalRegex = Regex("Your withdrawal request of\\s+([\\d,]+\\.?\\d*)\\s+using.*?from your account\\s+(.*?)\\s+on", RegexOption.IGNORE_CASE)
    private val awashSentRegex = Regex("You\\s+have\\s+sent\\s+ETB\\s+([\\d,]+\\.?\\d*)\\s+To\\s+\\(([^)]+)\\)\\s+-\\s+(.+?)(?=\\s+by|\\s+Transaction|\\s+charge|\\s+Date|\\s*\\.|$)", RegexOption.IGNORE_CASE)
    private val awashTransferredOtherRegex = Regex("You\\s+have\\s+transferred\\s+to\\s+other\\s+bank\\s+ETB\\s+([\\d,]+\\.?\\d*)\\s+To\\s+(\\d+)\\s+\\((.*?)\\)\\s+In\\s+(.*?)\\s+VAT:\\s*([\\d,]+\\.?\\d*)", RegexOption.IGNORE_CASE)
    private val awashTelebirrTransferRegex = Regex("Telebirr\\s+Transfer\\s+of\\s+([\\d,]+\\.?\\d*)\\s+ETB\\s+to\\s+(.*?)\\s+from\\s+(.*?),", RegexOption.IGNORE_CASE)
    private val awashTelebirrAgentTransferRegex = Regex("Telebirr\\s+Agent\\s+Transfer\\s+of\\s+([\\d,]+\\.?\\d*)\\s+to\\s+Ac\\s*:\\s*(.*?)\\s+at\\s+agent:\\s*(.*?)\\s*Agent\\s+Code:\\s*(\\d+)", RegexOption.IGNORE_CASE)
    private val awashMerchantPaymentRegex = Regex("Merchant\\s+payment\\s+of\\s+([\\d,]+\\.?\\d*)\\s+ETB\\s+to\\s+(.*?)\\s+for\\s+(.*?)\\s+Ref\\s+(\\d+)", RegexOption.IGNORE_CASE)
    private val awashDebitedRegex = Regex("your\\s+Account\\s+(.*?)\\s+has\\s+been\\s+Debited\\s+with\\s+ETB\\s+-?([\\d,]+\\.?\\d*)\\s+on", RegexOption.IGNORE_CASE)
    
    private val awashBalanceRegex = Regex("(?:available balance is now|updated balance is|Your(?:\\s+Available)?\\s+Balance is|balance now is)\\s+(?:ETB\\s+)?([\\d,.-]+\\d*)", RegexOption.IGNORE_CASE)
    private val awashDateRegex = Regex("(?:on\\s*:\\s*|Date\\s+|on\\s+)([\\d/\\-]+\\s+[\\d:]+)", RegexOption.IGNORE_CASE)
    private val awashTxnIdRegex = Regex("(?:Txn ID|Ref|Transaction ID|Transaction Id)[:\\-]?\\s*(\\d+)", RegexOption.IGNORE_CASE)
    private val awashChargeRegex = Regex("charge[-:]?\\s*([\\d,]+\\.?\\d*)", RegexOption.IGNORE_CASE)
    private val awashVatRegex = Regex("VAT[-:]?\\s*([\\d,]+\\.?\\d*)", RegexOption.IGNORE_CASE)

    fun parse(message: String, sender: String): ParsedSms? {
        return try {
            if (sender.contains("CBE", ignoreCase = true)) {
                parseCbe(message)
            } else if (sender == "127") {
                parseTelebirr(message)
            } else if (sender.contains("AWASH", ignoreCase = true)) {
                parseAwash(message)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing SMS: $message", e)
            null
        }
    }

    private fun parseAwash(message: String): ParsedSms? {
        val amount: Double
        val direction: String
        var source: String? = null
        var destination: String? = null
        var txNumber: String? = null
        var reason: String? = null
        var payer: String? = null
        var receiver: String? = null

        val dearMatch = dearRegex.find(message)
        val dearName = dearMatch?.groupValues?.get(1)?.trim()?.removeSuffix(",")

        val creditedMatch = awashCreditedRegex.find(message)
        val withdrawalMatch = awashWithdrawalRegex.find(message)
        val sentMatch = awashSentRegex.find(message)
        val transferredOtherMatch = awashTransferredOtherRegex.find(message)
        val telebirrTransferMatch = awashTelebirrTransferRegex.find(message)
        val telebirrAgentMatch = awashTelebirrAgentTransferRegex.find(message)
        val merchantMatch = awashMerchantPaymentRegex.find(message)
        val debitedMatch = awashDebitedRegex.find(message)

        val type: String
        if (creditedMatch != null) {
            amount = cleanAmount(creditedMatch.groupValues[1])
            direction = "IN"
            source = creditedMatch.groupValues[2].trim()
            payer = source
            receiver = dearName
            type = "Credit"
        } else if (withdrawalMatch != null) {
            amount = cleanAmount(withdrawalMatch.groupValues[1])
            direction = "OUT"
            source = withdrawalMatch.groupValues[2].trim()
            payer = dearName
            type = "Withdrawal"
        } else if (sentMatch != null) {
            amount = cleanAmount(sentMatch.groupValues[1])
            direction = "OUT"
            receiver = sentMatch.groupValues[3].trim()
            destination = sentMatch.groupValues[2].trim()
            payer = dearName
            type = "Send"
        } else if (transferredOtherMatch != null) {
            amount = cleanAmount(transferredOtherMatch.groupValues[1])
            direction = "OUT"
            receiver = transferredOtherMatch.groupValues[3].trim()
            destination = "${transferredOtherMatch.groupValues[2].trim()} in ${transferredOtherMatch.groupValues[4].trim()}"
            payer = dearName
            type = "Transfer to Other Bank"
        } else if (telebirrTransferMatch != null) {
            amount = cleanAmount(telebirrTransferMatch.groupValues[1])
            direction = "OUT"
            val rawDest = telebirrTransferMatch.groupValues[2].trim()
            if (rawDest.contains(" - ")) {
                receiver = rawDest.substringBefore(" - ").trim()
                destination = rawDest.substringAfter(" - ").trim()
            } else {
                destination = rawDest
                receiver = rawDest
            }
            source = telebirrTransferMatch.groupValues[3].trim()
            payer = dearName
            reason = Regex("Reason-\\s*(.*?)\\s*,").find(message)?.groupValues?.get(1)
            type = "Telebirr Transfer"
        } else if (telebirrAgentMatch != null) {
            amount = cleanAmount(telebirrAgentMatch.groupValues[1])
            direction = "OUT"
            receiver = telebirrAgentMatch.groupValues[3].trim()
            destination = "${telebirrAgentMatch.groupValues[4].trim()}/AGENT"
            source = telebirrAgentMatch.groupValues[2].trim()
            payer = dearName
            type = "Telebirr Agent Transfer"
        } else if (merchantMatch != null) {
            amount = cleanAmount(merchantMatch.groupValues[1])
            direction = "OUT"
            receiver = merchantMatch.groupValues[2].trim()
            destination = receiver
            reason = merchantMatch.groupValues[3]
            txNumber = merchantMatch.groupValues[4]
            payer = dearName
            type = "Merchant Payment"
        } else if (debitedMatch != null) {
            amount = cleanAmount(debitedMatch.groupValues[2])
            direction = "OUT"
            source = debitedMatch.groupValues[1].trim()
            payer = dearName
            type = "Debit"
        } else {
            return null
        }

        if (txNumber == null) {
            txNumber = awashTxnIdRegex.find(message)?.groupValues?.get(1)
        }

        val charge = awashChargeRegex.find(message)?.groupValues?.get(1)?.let { cleanAmount(it) } ?: 0.0
        val vat = awashVatRegex.find(message)?.groupValues?.get(1)?.let { cleanAmount(it) } ?: 0.0
        val totalFee = charge + vat

        val balance = awashBalanceRegex.find(message)?.groupValues?.get(1)?.let { cleanAmount(it) }
        val rawDate = awashDateRegex.find(message)?.groupValues?.get(1)
        val transactionDate = DateTimeUtils.parseToTimestamp(rawDate)
        val url = urlRegex.find(message)?.value?.removeSuffix(".")

        return ParsedSms(
            platform = "AWASH",
            amount = amount,
            serviceFee = totalFee,
            direction = direction,
            transactionNumber = txNumber,
            balanceAfter = balance,
            sourceAccount = source,
            destinationAccount = destination,
            receiptUrl = url,
            payerName = payer,
            receiverName = receiver,
            transactionDate = transactionDate,
            reason = reason?.trim()?.removeSuffix("."),
            transactionType = type
        )
    }

    private fun parseCbe(message: String): ParsedSms? {
        val amount: Double
        val direction: String
        var source: String? = null
        var destination: String? = null
        var payer: String? = null
        var receiver: String? = null

        val dearMatch = dearRegex.find(message)
        val dearName = dearMatch?.groupValues?.get(1)?.trim()
            ?.removePrefix("Mr ")?.removePrefix("Mr. ")
            ?.removeSuffix(" Mr")?.removeSuffix(" Mr.")

        val transferredMatch = cbeTransferredRegex.find(message)
        val receivedMatch = cbeReceivedRegex.find(message)
        val debitMatch = cbeDebitRegex.find(message)
        val creditedMatch = cbeCreditedRegex.find(message)

        val type: String
        if (transferredMatch != null) {
            amount = cleanAmount(transferredMatch.groupValues[1])
            direction = "OUT"
            source = transferredMatch.groupValues[2].trim()
            payer = dearName
            type = "Transfer"
            
            val rawDest = transferredMatch.groupValues[3].trim().removeSuffix(".")
            if (rawDest.contains(" (")) {
                receiver = rawDest.substringAfter("(").removeSuffix(")")
                destination = rawDest.substringBefore(" (")
            } else {
                destination = rawDest
                receiver = rawDest
            }
        } else if (debitMatch != null) {
            amount = cleanAmount(debitMatch.groupValues[1])
            direction = "OUT"
            source = debitMatch.groupValues[2].trim().removeSuffix(".")
            payer = dearName
            type = "Debit"
        } else if (receivedMatch != null) {
            amount = cleanAmount(receivedMatch.groupValues[1])
            direction = "IN"
            receiver = dearName
            type = "Received"
            
            val rawSource = receivedMatch.groupValues[2].trim()
            if (rawSource.contains(" (")) {
                payer = rawSource.substringAfter("(").removeSuffix(")")
                source = rawSource.substringBefore(" (")
            } else {
                source = rawSource
                payer = rawSource
            }
            destination = receivedMatch.groupValues[3].trim().removeSuffix(".")
        } else if (creditedMatch != null) {
            amount = cleanAmount(creditedMatch.groupValues[2])
            direction = "IN"
            destination = creditedMatch.groupValues[1].trim()
            receiver = dearName
            type = "Credit"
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
            receiptUrl = url,
            payerName = payer,
            receiverName = receiver,
            transactionType = type
        )
    }

    private fun parseTelebirr(message: String): ParsedSms? {
        val amount: Double
        val direction: String
        var source: String? = null
        var destination: String? = null
        var txNumber: String? = null
        var payer: String? = null
        var receiver: String? = null

        val dearMatch = dearRegex.find(message)
        val dearName = dearMatch?.groupValues?.get(1)?.trim()?.removeSuffix(",")

        val transferredMatch = teleTransferredRegex.find(message)
        val receivedMatch = teleReceivedRegex.find(message)
        val paidMatch = telePaidRegex.find(message)

        val type: String
        if (transferredMatch != null) {
            amount = cleanAmount(transferredMatch.groupValues[1])
            direction = "OUT"
            val rawDest = transferredMatch.groupValues[2].trim()
            if (rawDest.contains(" (")) {
                receiver = rawDest.substringBeforeLast(" (")
                destination = rawDest.substringAfterLast("(").removeSuffix(")")
            } else {
                destination = rawDest
                receiver = rawDest
            }
            payer = dearName
            type = "Transfer"
        } else if (paidMatch != null) {
            amount = cleanAmount(paidMatch.groupValues[1])
            direction = "OUT"
            val rawDest = paidMatch.groupValues[2].trim()
            if (rawDest.contains(" - ")) {
                destination = rawDest.substringBefore(" - ")
                receiver = rawDest.substringAfter(" - ")
            } else {
                destination = rawDest
                receiver = rawDest
            }
            payer = dearName
            type = "Payment"
        } else if (receivedMatch != null) {
            amount = cleanAmount(receivedMatch.groupValues[1])
            direction = "IN"
            txNumber = receivedMatch.groupValues[2]
            source = receivedMatch.groupValues[3].trim()
            payer = source
            type = "Received"
            
            val rawDest = receivedMatch.groupValues[4].trim()
            if (rawDest.contains(" - ")) {
                destination = rawDest.substringBefore(" - ")
                receiver = rawDest.substringAfter(" - ")
            } else {
                destination = rawDest
                receiver = dearName
            }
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
        val rawDate = teleDateRegex.find(message)?.groupValues?.get(1)
        val transactionDate = DateTimeUtils.parseToTimestamp(rawDate)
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
            receiptUrl = url,
            payerName = payer,
            receiverName = receiver,
            transactionDate = transactionDate,
            transactionType = type
        )
    }

    private fun cleanAmount(amountStr: String): Double {
        return amountStr.replace(",", "").trim().removeSuffix(".").toDoubleOrNull() ?: 0.0
    }
}
