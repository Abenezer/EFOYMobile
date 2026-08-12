package com.truwrk.efoy.enrichment

object EnrichmentDetector {
    fun detectPlatform(url: String): String? {
        return when {
            isCbeUrl(url) -> "CBE"
            isTelebirrUrl(url) -> "TELEBIRR"
            isAwashUrl(url) -> "AWASH"
            else -> null
        }
    }

    fun isCbeUrl(url: String): Boolean = url.contains("cbe.com.et")
    fun isTelebirrUrl(url: String): Boolean = url.contains("transactioninfo.ethiotelecom.et")
    fun isAwashUrl(url: String): Boolean = url.contains("awashpay.awashbank.com")

    fun getApiUrl(url: String, platform: String): String? {
        return when (platform) {
            "CBE" -> CbeScraper.getApiUrlFromReceiptUrl(url)
            "TELEBIRR", "AWASH" -> url
            else -> null
        }
    }
}
