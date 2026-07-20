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
        // Check formatted date
        // 17:45 UTC -> 20:45 EAT (assuming +3)
        assertEquals(1752515100000L, data.transactionDate) // 2026-07-14T17:45:00Z
    }

    @Test
    fun `test get api url from receipt url`() {
        val receiptUrl = "https://mbreciept.cbe.com.et/v2-hfHCxzXRs2BxQqTSE4Ua"
        val expectedApiUrl = "https://mb.cbe.com.et/api/v1/transactions/public/transaction-detail/v2-hfHCxzXRs2BxQqTSE4Ua"
        
        assertEquals(expectedApiUrl, CbeScraper.getApiUrlFromReceiptUrl(receiptUrl))
    }
}
