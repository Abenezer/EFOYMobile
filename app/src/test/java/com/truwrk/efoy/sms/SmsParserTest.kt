package com.truwrk.efoy.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SmsParserTest {

    @Test
    fun testCbeTransferOut() {
        val sms = "Dear Abnezer Meseret Wondimu You have successfully transferred ETB1480.00 from account 1**1889 to account 1**1256 (Samrawit Endale Dilnesa). Service charge of ETB 1.00 and VAT(15%) of ETB0.15 and Disaster Recovery(5%) of 0.05 with total of ETB1481.20 .Your current balance is ETB4,441.64. Thanks for Banking with CBE. https://mbreciept.cbe.com.et/v2-hfHCxzXkJdor4YuytLx8"
        val parsed = SmsParser.parse(sms, "CBE")
        
        assertNotNull(parsed)
        assertEquals("CBE", parsed?.platform)
        assertEquals(1480.0, parsed?.amount)
        assertEquals(1.20, parsed?.serviceFee!!, 0.001)
        assertEquals("OUT", parsed?.direction)
        assertEquals("1**1889", parsed?.sourceAccount)
        assertEquals("1**1256 (Samrawit Endale Dilnesa)", parsed?.destinationAccount)
        assertEquals(4441.64, parsed?.balanceAfter!!, 0.001)
        assertEquals("hfHCxzXkJdor4YuytLx8", parsed?.transactionNumber)
        assertEquals("https://mbreciept.cbe.com.et/v2-hfHCxzXkJdor4YuytLx8", parsed?.receiptUrl)
    }

    @Test
    fun testCbeDebit() {
        val sms = "Dear Abnezer Meseret Wondimu A debit transaction of ETB 600.0. has occurred on your account 1****1889. Service charge of ETB 10.00 and VAT(15%) of ETB1.50 and Disaster Recovery(5%) of 0.50 with total of ETB612.00 .Your current balance is ETB261.59. Thanks for Banking with CBE. https://mbreciept.cbe.com.et/v2-hfHCxzYlrQgpGwSyONaT"
        val parsed = SmsParser.parse(sms, "CBE")

        assertNotNull(parsed)
        assertEquals(600.0, parsed?.amount)
        assertEquals(12.0, parsed?.serviceFee!!, 0.001)
        assertEquals("OUT", parsed?.direction)
        assertEquals("1****1889", parsed?.sourceAccount)
        assertEquals(261.59, parsed?.balanceAfter!!, 0.001)
        assertEquals("hfHCxzYlrQgpGwSyONaT", parsed?.transactionNumber)
    }

    @Test
    fun testCbeReceived() {
        val sms = "Dear Abnezer Meseret Wondimu You have received ETB 32,900.00 from account 1**0947 (Lidya Hailu Abraham) to your account 1**1889. Your current balance is ETB59,722.65. Thanks for Banking with CBE. https://mbreciept.cbe.com.et/v2-hfHCxzX1YhjHHJddLX63"
        val parsed = SmsParser.parse(sms, "CBE")

        assertNotNull(parsed)
        assertEquals(32900.0, parsed?.amount)
        assertEquals("IN", parsed?.direction)
        assertEquals("1**0947 (Lidya Hailu Abraham)", parsed?.sourceAccount)
        assertEquals("1**1889", parsed?.destinationAccount)
        assertEquals(59722.65, parsed?.balanceAfter!!, 0.001)
    }

    @Test
    fun testCbeCredited() {
        val sms = "Dear Mr Abenezer your Account 1****1889 has been credited with ETB 40000.00. Your Current Balance is ETB 40038.66. Thank you for Banking with CBE! for Reciept https://apps.cbe.com.et:100/BranchReceipt/FT261932QBMF&67001889"
        val parsed = SmsParser.parse(sms, "CBE")

        assertNotNull(parsed)
        assertEquals(40000.0, parsed?.amount)
        assertEquals("IN", parsed?.direction)
        assertEquals("1****1889", parsed?.destinationAccount)
        assertEquals(40038.66, parsed?.balanceAfter!!, 0.001)
        assertEquals("FT261932QBMF", parsed?.transactionNumber)
    }

    @Test
    fun testTelebirrTransferOut() {
        val sms = "Dear Abenezer\n" +
                "   You have transferred ETB 50.00 to Belayne Haileslase (2519****2866) on 16/07/2026 13:19:40. Your transaction number is DGG5VUX7LN. The service fee is  ETB 0.87 and  15% VAT on the service fee is ETB 0.13. Your current E-Money Account  balance is ETB 121.42. To download your payment information please click this link: https://transactioninfo.ethiotelecom.et/receipt/DGG5VUX7LN."
        val parsed = SmsParser.parse(sms, "127")

        assertNotNull(parsed)
        assertEquals("TELEBIRR", parsed?.platform)
        assertEquals(50.0, parsed?.amount)
        assertEquals(1.0, parsed?.serviceFee!!, 0.001)
        assertEquals("OUT", parsed?.direction)
        assertEquals("Belayne Haileslase (2519****2866)", parsed?.destinationAccount)
        assertEquals("DGG5VUX7LN", parsed?.transactionNumber)
        assertEquals(121.42, parsed?.balanceAfter!!, 0.001)
    }

    @Test
    fun testTelebirrPaid() {
        val sms = "Dear Abenezer\n" +
                "   You have paid ETB 554.76 for goods purchased from 514362 - Yagout Pay Financial Technology SC on 16/07/2026 12:07:11. Your transaction number is  DGG3VSAWAH. Your current balance is ETB 203.42. To download your payment information please click this link: https://transactioninfo.ethiotelecom.et/receipt/DGG3VSAWAH"
        val parsed = SmsParser.parse(sms, "127")

        assertNotNull(parsed)
        assertEquals(554.76, parsed?.amount)
        assertEquals("OUT", parsed?.direction)
        assertEquals("514362 - Yagout Pay Financial Technology SC", parsed?.destinationAccount)
        assertEquals("DGG3VSAWAH", parsed?.transactionNumber)
        assertEquals(203.42, parsed?.balanceAfter!!, 0.001)
    }

    @Test
    fun testTelebirrReceived() {
        val sms = "Dear Abenezer,\n" +
                "   You have received  ETB 600.00 by transaction number DGG9VQWTWJ on 2026-07-16 11:28:53 from Commercial Bank of Ethiopia to your telebirr Account 251912131441 - Abenezer Meseret Wondimu. Your current balance is ETB 758.18."
        val parsed = SmsParser.parse(sms, "127")

        assertNotNull(parsed)
        assertEquals(600.0, parsed?.amount)
        assertEquals("IN", parsed?.direction)
        assertEquals("Commercial Bank of Ethiopia", parsed?.sourceAccount)
        assertEquals("251912131441 - Abenezer Meseret Wondimu", parsed?.destinationAccount)
        assertEquals("DGG9VQWTWJ", parsed?.transactionNumber)
        assertEquals(758.18, parsed?.balanceAfter!!, 0.001)
    }
}
