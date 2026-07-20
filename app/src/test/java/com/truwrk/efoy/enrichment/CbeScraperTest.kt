package com.truwrk.efoy.enrichment

import org.junit.Assert.assertEquals
import org.junit.Test

class CbeScraperTest {

    @Test
    fun `test parsing cbe api json response`() {
        val json = """
        {
            "id": "FT26196M23V4",
            "debitTheirRef": "fruit",
            "creditAccountHolder": "Abera Mihretu Gebregiorgis",
            "dateTimes": [
                "2026-07-14T17:45:00Z"
            ]
        }
        """.trimIndent()

        val data = CbeScraper.parseJsonResponse(json)

        assertEquals("fruit", data.reason)
        assertEquals("Abera Mihretu Gebregiorgis", data.beneficiaryName)
        assertEquals(1784051100000L, data.transactionDate)
    }

    @Test
    fun `test parsing cbe api json response with paymentDetails`() {
        val json = """
        {
            "id": "FT261998TBNJ",
            "debitTheirRef": "antibiotic and c",
            "paymentDetails": [
                "antibiotic and castor ababa"
            ],
            "creditAccountHolder": "Hiwet Belete Tilaye",
            "dateTimes": [
                "2026-07-18T11:22:00Z"
            ]
        }
        """.trimIndent()

        val data = CbeScraper.parseJsonResponse(json)

        assertEquals("antibiotic and castor ababa", data.reason)
        assertEquals("Hiwet Belete Tilaye", data.beneficiaryName)
    }

    @Test
    fun `test get api url from receipt url`() {
        val receiptUrl = "https://mbreciept.cbe.com.et/v2-hfHCxzXRs2BxQqTSE4Ua"
        val expectedApiUrl = "https://mb.cbe.com.et/api/v1/transactions/public/transaction-detail/v2-hfHCxzXRs2BxQqTSE4Ua"
        
        assertEquals(expectedApiUrl, CbeScraper.getApiUrlFromReceiptUrl(receiptUrl))
    }
}
