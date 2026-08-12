package com.truwrk.efoy.sms

import android.content.Context
import android.util.Log
import com.truwrk.efoy.util.DateTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val urlRegex = Regex("https?://\\S+")
    private val dearRegex = Regex("^Dear\\s+(.*?)(?=\\s+You|\\s+A\\s+debit|\\s+your|\\s+Account|\\s+has|,|\\.|\\n|$)", RegexOption.IGNORE_CASE)

    fun initialize(context: Context) {
        scope.launch {
            val config = SmsTemplateRepository(context).getTemplates()
            if (config != null) {
                SmsTemplateLoader.injectConfig(config)
            }
        }
    }

    fun initialize(config: SmsConfig) {
        SmsTemplateLoader.injectConfig(config)
    }

    fun parse(message: String, sender: String, timestamp: Long): ParsedSms? {
        val config = SmsTemplateLoader.config ?: return null

        return try {
            for (platform in config.platforms) {
                if (Regex(platform.senderRegex).matches(sender)) {
                    return parsePlatform(message, platform, timestamp)
                }
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing SMS: $message", e)
            null
        }
    }

    private fun parsePlatform(message: String, platform: PlatformConfig, timestamp: Long): ParsedSms? {
        for (template in platform.templates) {
            val match = Regex(template.regex).find(message)
            if (match != null) {
                return extractData(message, platform, template, match, timestamp)
            }
        }
        return null
    }

    private fun extractData(
        message: String,
        platform: PlatformConfig,
        template: TemplateConfig,
        match: MatchResult,
        timestamp: Long
    ): ParsedSms {
        val values = mutableMapOf<String, String?>()
        
        // Extract from template mapping
        template.mapping.forEach { (field, groupIndex) ->
            if (groupIndex <= match.groupValues.size) {
                values[field] = match.groupValues[groupIndex].trim()
            }
        }

        // Extract from global extractors
        platform.globalExtractors.forEach { extractor ->
            Regex(extractor.regex).find(message)?.let { globalMatch ->
                if (globalMatch.groupValues.size > 1) {
                    values[extractor.field] = globalMatch.groupValues[1].trim()
                }
            }
        }

        // Generic extractions
        val dearName = dearRegex.find(message)?.groupValues?.get(1)?.trim()
            ?.removePrefix("Mr ")?.removePrefix("Mr. ")?.removeSuffix(" Mr")?.removeSuffix(" Mr.")?.removeSuffix(",")
        val url = urlRegex.find(message)?.value?.removeSuffix(".")

        // Combine and Post-process
        var result = ParsedSms(
            platform = platform.name,
            amount = values["amount"]?.let { cleanAmount(it) } ?: 0.0,
            serviceFee = calculateFee(values),
            direction = template.direction,
            transactionNumber = values["transactionNumber"],
            balanceAfter = values["balanceAfter"]?.let { cleanAmount(it) },
            sourceAccount = values["sourceAccount"],
            destinationAccount = values["destinationAccount"],
            receiptUrl = url,
            payerName = values["payerName"],
            receiverName = values["receiverName"],
            transactionDate = values["transactionDate"]?.let { DateTimeUtils.parseToTimestamp(it) },
            reason = values["reason"]?.removeSuffix("."),
            transactionType = template.transactionType
        )

        // Apply defaults based on direction and Dear Name
        if (result.direction == "IN") {
            if (result.receiverName == null) result = result.copy(receiverName = dearName)
            if (result.payerName == null) result = result.copy(payerName = result.sourceAccount)
        } else {
            if (result.payerName == null) result = result.copy(payerName = dearName)
            if (result.receiverName == null) result = result.copy(receiverName = result.destinationAccount)
        }

        // Special transaction number extraction from URL for CBE
        if (platform.name == "CBE" && result.transactionNumber == null && url != null) {
            val txFromUrl = if (url.contains("BranchReceipt/")) {
                url.substringAfter("BranchReceipt/").substringBefore("&")
            } else if (url.contains("v2-")) {
                url.substringAfter("v2-")
            } else null
            result = result.copy(transactionNumber = txFromUrl)
        }

        // Apply post-processing strategies
        template.postProcess.forEach { strategy ->
            result = applyPostProcess(result, strategy, values)
        }

        // Generate synthetic transaction number if both ID and URL are missing
        if (result.transactionNumber == null && result.receiptUrl == null) {
            val keySource = "${result.platform}|${result.amount}|${result.balanceAfter ?: ""}|${result.transactionDate ?: timestamp}|${result.sourceAccount ?: ""}|${result.destinationAccount ?: ""}"
            val hash = keySource.hashCode().toString(16).uppercase()
            result = result.copy(transactionNumber = "SYN-$hash")
        }

        return result
    }

    private fun applyPostProcess(sms: ParsedSms, strategy: String, rawValues: Map<String, String?>): ParsedSms {
        return when (strategy) {
            "cbe_split_parentheses" -> {
                val dest = sms.destinationAccount ?: return sms
                if (dest.contains(" (")) {
                    sms.copy(
                        receiverName = dest.substringAfter("(").removeSuffix(")"),
                        destinationAccount = dest.substringBefore(" (")
                    )
                } else if (sms.sourceAccount?.contains(" (") == true) {
                     val src = sms.sourceAccount
                     sms.copy(
                         payerName = src.substringAfter("(").removeSuffix(")"),
                         sourceAccount = src.substringBefore(" (")
                     )
                } else sms
            }
            "tele_split_parentheses" -> {
                val dest = sms.destinationAccount ?: return sms
                if (dest.contains(" (")) {
                    sms.copy(
                        receiverName = dest.substringBeforeLast(" ("),
                        destinationAccount = dest.substringAfterLast("(").removeSuffix(")")
                    )
                } else sms
            }
            "tele_received_split" -> {
                val dest = sms.destinationAccount ?: return sms
                if (dest.contains(" - ")) {
                    sms.copy(
                        destinationAccount = dest.substringBefore(" - "),
                        receiverName = dest.substringAfter(" - ")
                    )
                } else sms
            }
            "tele_paid_split" -> {
                val dest = sms.destinationAccount ?: return sms
                if (dest.contains(" - ")) {
                    sms.copy(
                        destinationAccount = dest.substringBefore(" - "),
                        receiverName = dest.substringAfter(" - ")
                    )
                } else sms
            }
            "awash_other_bank_merge" -> {
                val bankInfo = rawValues["bankInfo"] ?: ""
                sms.copy(destinationAccount = "${sms.destinationAccount} in $bankInfo")
            }
            "awash_telebirr_split" -> {
                val dest = sms.destinationAccount ?: return sms
                if (dest.contains(" - ")) {
                    sms.copy(
                        receiverName = dest.substringBefore(" - ").trim(),
                        destinationAccount = dest.substringAfter(" - ").trim()
                    )
                } else sms
            }
            "awash_agent_suffix" -> {
                sms.copy(destinationAccount = "${sms.destinationAccount}/AGENT")
            }
            else -> sms
        }
    }

    private fun calculateFee(values: Map<String, String?>): Double {
        val serviceFee = values["serviceFee"]?.let { cleanAmount(it) } ?: 0.0
        val vat = values["vat"]?.let { cleanAmount(it) } ?: 0.0
        val dr = values["dr"]?.let { cleanAmount(it) } ?: 0.0
        val charge = values["charge"]?.let { cleanAmount(it) } ?: 0.0
        return serviceFee + vat + dr + charge
    }

    private fun cleanAmount(amountStr: String): Double {
        return amountStr.replace(",", "").trim().removeSuffix(".").toDoubleOrNull() ?: 0.0
    }
}
