package com.truwrk.efoy.enrichment

import org.junit.Assert.*
import org.junit.Test

class TelebirrScraperTest {

    @Test
    fun testParseHtmlReceipt() {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <body>
                <table>
                    <tr>
                        <td>የከፋይ ስም/Payer Name</td>
                        <td style="text-align: left"> Abenezer Meseret Wondimu</td>
                    </tr>
                    <tr>
                        <td>የከፋይ ቴሌብር ቁ./Payer telebirr no.</td>
                        <td style="text-align: left"> 2519****1441</td>
                    </tr>
                    <tr>
                        <td>የገንዘብ ተቀባይ ስም/Credited Party name</td>
                        <td style="text-align: left"> Menasilassie Tedila Mesgena</td>
                    </tr>
                    <tr>
                        <td>የገንዘብ ተቀባይ ቴሌብር ቁ./Credited party account no</td>
                        <td style="text-align: left"> 999825 </td>
                    </tr>
                </table>
                <table style="width:98%" cellpadding="3" cellspacing="0">
                    <tr style="margin-left: 21px;">
                        <td colspan="3">የክፍያ ዝርዝር/ Invoice details</td>
                    </tr>
                    <tr>
                        <td>የክፍያ ቁጥር/Invoice No.</td>
                        <td>የክፍያ ቀን/Payment date</td>
                        <td>የተከፈለው መጠን/Settled Amount</td>
                    </tr>
                    <tr>
                        <td> DGF1VAFUJV</td>
                        <td> 15-07-2026 20:42:54</td>
                        <td> 160 Birr</td>
                    </tr>
                </table>
                <table>
                    <tr>
                        <td> የክፍያ ዘዴ/Payment Mode</td>
                        <td>telebirr</td>
                    </tr>
                    <tr>
                        <td> የክፍያ ምክንያት/Payment Reason</td>
                        <td>Buy Goods</td>
                    </tr>
                    <tr>
                        <td> የክፍያ መንገድ/Payment channel</td>
                        <td>API/App</td>
                    </tr>
                </table>
            </body>
            </html>
        """.trimIndent()

        val data = TelebirrScraper.parseHtmlReceipt(html)

        assertEquals("Abenezer Meseret Wondimu", data.payerName)
        assertEquals("2519****1441", data.sourceAccount)
        assertEquals("Menasilassie Tedila Mesgena", data.receiverName)
        assertEquals("999825", data.destinationAccount)
        assertEquals("DGF1VAFUJV", data.transactionNumber)
        assertEquals("Buy Goods (API/App)", data.reason)
        assertEquals("telebirr", data.transactionType)
        
        // Verify date parsing (15-07-2026 20:42:54)
        assertNotNull(data.transactionDate)
    }

    @Test
    fun testIsTelebirrUrl() {
        assertTrue(EnrichmentDetector.isTelebirrUrl("https://transactioninfo.ethiotelecom.et/receipt/DGF1VAFUJV"))
        assertFalse(EnrichmentDetector.isTelebirrUrl("https://mb.cbe.com.et/api/v1/"))
    }
}
