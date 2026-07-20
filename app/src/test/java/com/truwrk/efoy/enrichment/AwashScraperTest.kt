package com.truwrk.efoy.enrichment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AwashScraperTest {

    @Test
    fun testParseHtmlReceipt() {
        val html = """
            <!doctype html>
            <html>
            <body>
                <table class="info-table">
                    <tr><td>Transaction Date </td><td>: </td><td>2026-07-18 13:39:50</td></tr>
                    <tr><td>Transaction Type </td><td>: </td><td>Send To Bank</td></tr>
                    <tr><td>Amount </td><td>: </td><td>100,000 ETB</td></tr>
                    <tr><td>Charge </td><td>: </td><td>6.00 ETB</td></tr>
                    <tr><td>VAT </td><td>: </td><td>0.90 ETB</td></tr>
                    <tr><td>Sender Account </td><td>: </td><td>01320******900/BANK</td></tr>
                    <tr><td>Sender Name </td><td>: </td><td>LIDYA   HAILU ABRAHAM</td></tr>
                    <tr><td>Receiver Account </td><td>: </td><td>01320******000</td></tr>
                    <tr><td>Receiver Name </td><td>: </td><td>ABENEZER MESERET WONDIMU</td></tr>
                    <tr><td>Reason </td><td>: </td><td>Transfer fina</td></tr>
                    <tr><td>Transaction ID </td><td>: </td><td>260718133966738</td></tr>
                </table>
            </body>
            </html>
        """.trimIndent()

        val data = AwashScraper.parseHtmlReceipt(html)

        assertNotNull(data)
        // 2026-07-18 13:39:50
        assertEquals(1752844790000L, data.transactionDate)
        assertEquals("Transfer fina", data.reason)
        assertEquals("ABENEZER MESERET WONDIMU", data.receiverName)
        assertEquals("LIDYA HAILU ABRAHAM", data.payerName)
        assertEquals("260718133966738", data.transactionNumber)
        assertEquals("01320******900/BANK", data.sourceAccount)
        assertEquals("01320******000", data.destinationAccount)
    }

    @Test
    fun testParseTelebirrTransferReceipt() {
        val html = """
            <!doctype html>
            <html>
            <body>
                <table class="info-table">
                    <tr><td>Transaction Type </td><td>: </td><td>Telebirr Transfer</td></tr>
                    <tr><td>Customer Name </td><td>: </td><td>Abenezer Meseret Wondimu </td></tr>
                    <tr><td>Phone Number </td><td>: </td><td>251912131441</td></tr>
                    <tr><td>Source Account </td><td>: </td><td>01320******000/BANK</td></tr>
                    <tr><td>Amount </td><td>: </td><td>1,500.00</td></tr>
                    <tr><td>Reason </td><td>: </td><td>Print and ride tele bir </td></tr>
                </table>
            </body>
            </html>
        """.trimIndent()

        val data = AwashScraper.parseHtmlReceipt(html)

        assertEquals("Abenezer Meseret Wondimu - 251912131441", data.receiverName)
        assertEquals("Print and ride tele bir", data.reason)
        assertEquals("01320******000/BANK", data.sourceAccount)
    }

    @Test
    fun testParseTelebirrAgentTransferReceipt() {
        val html = """
            <!doctype html>
            <html>
            <body>
                <table class="info-table">
                    <tr><td>Transaction Type </td><td>: </td><td>Telebirr Agent to Agent Transfer</td></tr>
                    <tr><td>Agent </td><td>: </td><td>DAMA DIGITAL SOLUTIONS PLC</td></tr>
                    <tr><td>Agent Code </td><td>: </td><td>921179</td></tr>
                    <tr><td>Source Account </td><td>: </td><td>01320******000/BANK</td></tr>
                    <tr><td>Amount </td><td>: </td><td>1,200.00</td></tr>
                </table>
            </body>
            </html>
        """.trimIndent()

        val data = AwashScraper.parseHtmlReceipt(html)

        assertEquals("DAMA DIGITAL SOLUTIONS PLC - 921179", data.receiverName)
        assertEquals("921179/AGENT", data.destinationAccount)
        assertEquals("01320******000/BANK", data.sourceAccount)
    }
}
