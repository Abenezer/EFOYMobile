package com.truwrk.efoy.sms

object SmsParser {
    private val totalAmountRegex = Regex("total of ETB\\s?([\\d,]+\\.\\d{2})")
    private val genericAmountRegex = Regex("ETB\\s?([\\d,]+\\.\\d{2})")

    fun extractAmount(message: String): Double? {
        // Try to find the "total of ETB..." first
        val totalMatch = totalAmountRegex.find(message)
        if (totalMatch != null) {
            return totalMatch.groupValues[1].replace(",", "").toDoubleOrNull()
        }

        // Fallback to the first ETB amount found
        val genericMatch = genericAmountRegex.find(message)
        return genericMatch?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
    }

    fun isBankSms(message: String): Boolean {
        return message.contains("CBE", ignoreCase = true) || 
               message.contains("transferred", ignoreCase = true)
    }
}
