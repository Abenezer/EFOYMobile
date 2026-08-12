package com.truwrk.efoy.sms

import com.truwrk.efoy.util.DateTimeUtils
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import java.io.File

class SmsParserTest {

    @Before
    fun setUp() {
        val jsonFile = File("src/main/assets/sms_templates.json")
        val jsonString = jsonFile.readText()
        val config = Json { ignoreUnknownKeys = true }.decodeFromString<SmsConfig>(jsonString)
        SmsParser.initialize(config)
    }

    @Test
    fun testCbeTransferOut() {
        val sms = "Dear Abnezer Meseret Wondimu You have successfully transferred ETB1480.00 from account 1**1889 to account 1**1256 (Samrawit Endale Dilnesa). Service charge of ETB 1.00 and VAT(15%) of ETB0.15 and Disaster Recovery(5%) of 0.05 with total of ETB1481.20 .Your current balance is ETB4,441.64. Thanks for Banking with CBE. https://mbreciept.cbe.com.et/v2-hfHCxzXkJdor4YuytLx8"
        val parsed = SmsParser.parse(sms, "CBE", 0L)
        
        assertNotNull(parsed)
        assertEquals("CBE", parsed?.platform)
        assertEquals(1480.0, parsed?.amount)
        assertEquals(1.20, parsed?.serviceFee!!, 0.001)
        assertEquals("OUT", parsed?.direction)
        assertEquals("1**1889", parsed?.sourceAccount)
        assertEquals("1**1256", parsed?.destinationAccount)
        assertEquals("Samrawit Endale Dilnesa", parsed?.receiverName)
        assertEquals("Abnezer Meseret Wondimu", parsed?.payerName)
        assertEquals("Transfer", parsed?.transactionType)
        assertEquals(4441.64, parsed?.balanceAfter!!, 0.001)
        assertEquals("hfHCxzXkJdor4YuytLx8", parsed?.transactionNumber)
        assertEquals("https://mbreciept.cbe.com.et/v2-hfHCxzXkJdor4YuytLx8", parsed?.receiptUrl)
    }

    @Test
    fun testCbeDebit() {
        val sms = "Dear Abnezer Meseret Wondimu A debit transaction of ETB 600.0. has occurred on your account 1****1889. Service charge of ETB 10.00 and VAT(15%) of ETB1.50 and Disaster Recovery(5%) of 0.50 with total of ETB612.00 .Your current balance is ETB261.59. Thanks for Banking with CBE. https://mbreciept.cbe.com.et/v2-hfHCxzYlrQgpGwSyONaT"
        val parsed = SmsParser.parse(sms, "CBE", 0L)

        assertNotNull(parsed)
        assertEquals(600.0, parsed?.amount)
        assertEquals(12.0, parsed?.serviceFee!!, 0.001)
        assertEquals("OUT", parsed?.direction)
        assertEquals("1****1889", parsed?.sourceAccount)
        assertEquals("Abnezer Meseret Wondimu", parsed?.payerName)
        assertEquals("Debit", parsed?.transactionType)
        assertEquals(261.59, parsed?.balanceAfter!!, 0.001)
        assertEquals("hfHCxzYlrQgpGwSyONaT", parsed?.transactionNumber)
    }

    @Test
    fun testCbeReceived() {
        val sms = "Dear Abnezer Meseret Wondimu You have received ETB 32,900.00 from account 1**0947 (Lidya Hailu Abraham) to your account 1**1889. Your current balance is ETB59,722.65. Thanks for Banking with CBE. https://mbreciept.cbe.com.et/v2-hfHCxzX1YhjHHJddLX63"
        val parsed = SmsParser.parse(sms, "CBE", 0L)

        assertNotNull(parsed)
        assertEquals(32900.0, parsed?.amount)
        assertEquals("IN", parsed?.direction)
        assertEquals("1**0947", parsed?.sourceAccount)
        assertEquals("Lidya Hailu Abraham", parsed?.payerName)
        assertEquals("1**1889", parsed?.destinationAccount)
        assertEquals("Abnezer Meseret Wondimu", parsed?.receiverName)
        assertEquals("Received", parsed?.transactionType)
        assertEquals(59722.65, parsed?.balanceAfter!!, 0.001)
    }

    @Test
    fun testCbeCredited() {
        val sms = "Dear Mr Abenezer your Account 1****1889 has been credited with ETB 40000.00. Your Current Balance is ETB 40038.66. Thank you for Banking with CBE! for Reciept https://apps.cbe.com.et:100/BranchReceipt/FT261932QBMF&67001889"
        val parsed = SmsParser.parse(sms, "CBE", 0L)

        assertNotNull(parsed)
        assertEquals(40000.0, parsed?.amount)
        assertEquals("IN", parsed?.direction)
        assertEquals("1****1889", parsed?.destinationAccount)
        assertEquals("Abenezer", parsed?.receiverName)
        assertEquals("Credit", parsed?.transactionType)
        assertEquals(40038.66, parsed?.balanceAfter!!, 0.001)
        assertEquals("FT261932QBMF", parsed?.transactionNumber)
    }

    @Test
    fun testTelebirrTransferOut() {
        val sms = "Dear Abenezer\n" +
                "   You have transferred ETB 50.00 to Belayne Haileslase (2519****2866) on 16/07/2026 13:19:40. Your transaction number is DGG5VUX7LN. The service fee is  ETB 0.87 and  15% VAT on the service fee is ETB 0.13. Your current E-Money Account  balance is ETB 121.42. To download your payment information please click this link: https://transactioninfo.ethiotelecom.et/receipt/DGG5VUX7LN."
        val parsed = SmsParser.parse(sms, "127", 0L)

        assertNotNull(parsed)
        assertEquals("TELEBIRR", parsed?.platform)
        assertEquals("Thu Jul 16, 13:19", DateTimeUtils.formatToShort(parsed?.transactionDate!!))
        assertEquals(50.0, parsed?.amount)
        assertEquals(1.0, parsed?.serviceFee!!, 0.001)
        assertEquals("OUT", parsed?.direction)
        assertEquals("2519****2866", parsed?.destinationAccount)
        assertEquals("Belayne Haileslase", parsed?.receiverName)
        assertEquals("Abenezer", parsed?.payerName)
        assertEquals("Transfer", parsed?.transactionType)
        assertEquals("DGG5VUX7LN", parsed?.transactionNumber)
        assertEquals(121.42, parsed?.balanceAfter!!, 0.001)
    }

    @Test
    fun testTelebirrPaid() {
        val sms = "Dear Abenezer\n" +
                "   You have paid ETB 554.76 for goods purchased from 514362 - Yagout Pay Financial Technology SC on 16/07/2026 12:07:11. Your transaction number is  DGG3VSAWAH. Your current balance is ETB 203.42. To download your payment information please click this link: https://transactioninfo.ethiotelecom.et/receipt/DGG3VSAWAH"
        val parsed = SmsParser.parse(sms, "127", 0L)

        assertNotNull(parsed)
        assertEquals(554.76, parsed?.amount)
        assertEquals("OUT", parsed?.direction)
        assertEquals("514362", parsed?.destinationAccount)
        assertEquals("Yagout Pay Financial Technology SC", parsed?.receiverName)
        assertEquals("Payment", parsed?.transactionType)
        assertEquals("DGG3VSAWAH", parsed?.transactionNumber)
        assertEquals(203.42, parsed?.balanceAfter!!, 0.001)
    }

    @Test
    fun testTelebirrReceived() {
        val sms = "Dear Abenezer,\n" +
                "   You have received  ETB 600.00 by transaction number DGG9VQWTWJ on 2026-07-16 11:28:53 from Commercial Bank of Ethiopia to your telebirr Account 251912131441 - Abenezer Meseret Wondimu. Your current balance is ETB 758.18."
        val parsed = SmsParser.parse(sms, "127", 0L)

        assertNotNull(parsed)
        assertEquals(600.0, parsed?.amount)
        assertEquals("IN", parsed?.direction)
        assertEquals("Commercial Bank of Ethiopia", parsed?.sourceAccount)
        assertEquals("Commercial Bank of Ethiopia", parsed?.payerName)
        assertEquals("251912131441", parsed?.destinationAccount)
        assertEquals("Abenezer Meseret Wondimu", parsed?.receiverName)
        assertEquals("Received", parsed?.transactionType)
        assertEquals("DGG9VQWTWJ", parsed?.transactionNumber)
        assertEquals(758.18, parsed?.balanceAfter!!, 0.001)
    }

    @Test
    fun testAwashCredited() {
        val sms = "Dear Customer, ETB 100,000 has been credited to your account from LIDYA   HAILU on : 2026-07-18 13:39:50  with Txn ID: 260718133966738 . Your available balance is now ETB 100,089.22. Receipt  Link: https://awashpay.awashbank.com:8225/-2KF099F5OY-59Y5PB. Contact center  8980."
        val parsed = SmsParser.parse(sms, "AWASH", 0L)

        assertNotNull(parsed)
        assertEquals("AWASH", parsed?.platform)
        assertEquals("Sat Jul 18, 13:39", DateTimeUtils.formatToShort(parsed?.transactionDate!!))
        assertEquals(100000.0, parsed?.amount)
        assertEquals("IN", parsed?.direction)
        assertEquals("LIDYA   HAILU", parsed?.sourceAccount)
        assertEquals("LIDYA   HAILU", parsed?.payerName)
        assertEquals("Customer", parsed?.receiverName)
        assertEquals("Credit", parsed?.transactionType)
        assertEquals("260718133966738", parsed?.transactionNumber)
        assertEquals(100089.22, parsed?.balanceAfter!!, 0.001)
        assertEquals("https://awashpay.awashbank.com:8225/-2KF099F5OY-59Y5PB", parsed?.receiptUrl)
    }

    @Test
    fun testAwashSent() {
        val sms = "Dear Customer, You have sent ETB 30,000 To (013201205819400) - ISRAEL HAILU ABRHAM by Transaction ID: 260703170723925 charge- 4.00 VAT- 0.60 Date 2026-07-03 17:07:24 . Your Available Balance is 406.82. Download the receipt by link https://awashpay.awashbank.com:8225/-2KETDSOXN9-54AVRN."
        val parsed = SmsParser.parse(sms, "AWASH", 0L)

        assertNotNull(parsed)
        assertEquals(30000.0, parsed?.amount)
        assertEquals("OUT", parsed?.direction)
        assertEquals("013201205819400", parsed?.destinationAccount)
        assertEquals("ISRAEL HAILU ABRHAM", parsed?.receiverName)
        assertEquals("Customer", parsed?.payerName)
        assertEquals("Send", parsed?.transactionType)
        assertEquals("Fri Jul 03, 17:07", DateTimeUtils.formatToShort(parsed?.transactionDate!!))
        assertEquals("260703170723925", parsed?.transactionNumber)
        assertEquals(4.60, parsed?.serviceFee!!, 0.001)
        assertEquals(406.82, parsed?.balanceAfter!!, 0.001)
    }

    @Test
    fun testCbeTransferWithName() {
        val sms = "Dear  Abnezer Meseret Wondimu You have successfully transferred ETB366.00 from account 1**1889 to account 1**4744 (Abera Mihretu Gebregiorgis). Service charge of ETB 0.50 and VAT(15%) of ETB0.08 and Disaster Recovery(5%) of 0.03 with total of ETB366.61 .Your current balance is ETB2,082.20. Thanks for Banking with CBE. https://mbreciept.cbe.com.et/v2-hfHCxzXRs2BxQqTSE4Ua"
        val parsed = SmsParser.parse(sms, "CBE", 0L)

        assertNotNull(parsed)
        assertEquals("1**1889", parsed?.sourceAccount)
        assertEquals("1**4744", parsed?.destinationAccount)
        assertEquals("Abera Mihretu Gebregiorgis", parsed?.receiverName)
        assertEquals("Abnezer Meseret Wondimu", parsed?.payerName)
    }

    @Test
    fun testAwashDebited() {
        val sms = "Dear Customer, your Account 01320xxxxx8000 has been Debited with ETB -300.00 on 2026-07-04 11:54:36. Your balance now is ETB 85.22. For any complaint or enquiry, please call 8980. Thank You. Awash Bank."
        val parsed = SmsParser.parse(sms, "AWASH", 0L)

        assertNotNull(parsed)
        assertEquals(300.0, parsed?.amount)
        assertEquals("OUT", parsed?.direction)
        assertEquals("01320xxxxx8000", parsed?.sourceAccount)
        assertEquals("Customer", parsed?.payerName)
        assertEquals("Debit", parsed?.transactionType)
        assertEquals("Sat Jul 04, 11:54", DateTimeUtils.formatToShort(parsed?.transactionDate!!))
        assertEquals(85.22, parsed?.balanceAfter!!, 0.001)
    }

    @Test
    fun testAwashTelebirrTransfer() {
        val sms = "Dear Customer; Telebirr Transfer of 1,500.00 ETB to Abenezer Meseret Wondimu  - 251912131441 from 01320920328000/BANK,  Reason- Print and ride tele bir , Charge 5.00 VAT: 0.75 . Your Balance is  ETB 295.22 . Receipt Link: https://awashpay.awashbank.com:8225/-2KEX0NZEVJ-573IEB. Contact Center 8980."
        val parsed = SmsParser.parse(sms, "AWASH", 0L)

        assertNotNull(parsed)
        assertEquals(1500.0, parsed?.amount)
        assertEquals("OUT", parsed?.direction)
        assertEquals("251912131441", parsed?.destinationAccount)
        assertEquals("Abenezer Meseret Wondimu", parsed?.receiverName)
        assertEquals("01320920328000/BANK", parsed?.sourceAccount)
        assertEquals("Telebirr Transfer", parsed?.transactionType)
        assertEquals("Print and ride tele bir", parsed?.reason)
        assertEquals(5.75, parsed?.serviceFee!!, 0.001)
        assertEquals(295.22, parsed?.balanceAfter!!, 0.001)
    }

    @Test
    fun testAwashTransferredOtherBank() {
        val sms = "Dear Customer , You have transferred to other bank ETB  3,000  To 1000067001889 (ABNEZER MESERET WONDIMU) In Commercial Bank of Ethiopia VAT: 2.70. Your available Balance is  ETB 385.22. Receipt Link: https://awashpay.awashbank.com:8225/-2KETEA88VE-54DOJ4. Contact Center  8980."
        val parsed = SmsParser.parse(sms, "AWASH", 0L)

        assertNotNull(parsed)
        assertEquals(3000.0, parsed?.amount)
        assertEquals("OUT", parsed?.direction)
        assertEquals("1000067001889 in Commercial Bank of Ethiopia", parsed?.destinationAccount)
        assertEquals("ABNEZER MESERET WONDIMU", parsed?.receiverName)
        assertEquals("Transfer to Other Bank", parsed?.transactionType)
        assertEquals(2.70, parsed?.serviceFee!!, 0.001)
        assertEquals(385.22, parsed?.balanceAfter!!, 0.001)
    }

    @Test
    fun testAwashMerchantPayment() {
        val sms = "Dear Customer, Merchant payment of 1,688.00 ETB to MEQREZ HEALTH SERVICE SHARE COMPANY for OnCall and. Ref 260629193384528 on 2026-06-29 19:33:22. Receipt Link: https://awashpay.awashbank.com:8225/-2KDVECHT8W-52VTG3 Your have earned 0 ETB Cashback. Thank You for banking with us! Awash Bank!"
        val parsed = SmsParser.parse(sms, "AWASH", 0L)

        assertNotNull(parsed)
        assertEquals(1688.0, parsed?.amount)
        assertEquals("OUT", parsed?.direction)
        assertEquals("MEQREZ HEALTH SERVICE SHARE COMPANY", parsed?.receiverName)
        assertEquals("Merchant Payment", parsed?.transactionType)
        assertEquals("OnCall and", parsed?.reason)
        assertEquals("260629193384528", parsed?.transactionNumber)
    }

    @Test
    fun testAwashTelebirrAgentTransfer() {
        val sms = "Dear Customer, Telebirr Agent Transfer of 1,200.00   to  Ac : 01138**300/BANK at agent: DAMA DIGITAL SOLUTIONS PLCAgent Code: 921179 Transaction Id: 260707215023084.Receipt from Link: https://awashpay.awashbank.com:8225/-2KEV8OKAUK-55VVHM. Contact Center 8980."
        val parsed = SmsParser.parse(sms, "AWASH", 0L)

        assertNotNull(parsed)
        assertEquals(1200.0, parsed?.amount)
        assertEquals("OUT", parsed?.direction)
        assertEquals("921179/AGENT", parsed?.destinationAccount)
        assertEquals("DAMA DIGITAL SOLUTIONS PLC", parsed?.receiverName)
        assertEquals("Telebirr Agent Transfer", parsed?.transactionType)
        assertEquals("01138**300/BANK", parsed?.sourceAccount)
        assertEquals("260707215023084", parsed?.transactionNumber)
    }

    @Test
    fun testAwashNoReceiptUrl() {
        val sms = "Abenezer Meseret: Dear Customer, You have sent 400 ETB From 01320**000/BANK to 251912131441.  Charge:  1.80  ETB , VAT: 0.27  EDRRF 0.09 ETB . Your last digit secret code is 5901. Please send it to the recipient. The code Expires on  2026-07-31 06:59:45.  Your Balance is ETB 12,509.54. contact Center 8980."
        val parsed = SmsParser.parse(sms, "AWASH", 1722401985000L)

        assertNotNull(parsed)
        assertEquals("AWASH", parsed?.platform)
        assertEquals(400.0, parsed?.amount)
        assertEquals(2.16, parsed?.serviceFee!!, 0.001)
        assertEquals("OUT", parsed?.direction)
        assertEquals("01320**000/BANK", parsed?.sourceAccount)
        assertEquals("251912131441", parsed?.destinationAccount)
        assertEquals(12509.54, parsed?.balanceAfter!!, 0.001)
        // Verify synthetic transaction number is generated
        assertNotNull(parsed?.transactionNumber)
        assert(parsed?.transactionNumber?.startsWith("SYN-") == true)
        assertEquals(null, parsed?.receiptUrl)
    }

    @Test
    fun testAhaduNoReceiptUrl() {
        val sms = "Dear ASSEFA ,Your Account XXXXX43510101 is credited with ETB 12,000.00 on 08-07-2026 08:49:09 . Your available balance is ETB 19,732.98 ."
        val parsed = SmsParser.parse(sms, "AHADU", 1722401985000L)

        assertNotNull(parsed)
        assertEquals("AHADU", parsed?.platform)
        assertEquals(12000.0, parsed?.amount)
        assertEquals("IN", parsed?.direction)
        assertEquals("XXXXX43510101", parsed?.destinationAccount)
        assertEquals(19732.98, parsed?.balanceAfter!!, 0.001)
        // Verify synthetic transaction number is generated
        assertNotNull(parsed?.transactionNumber)
        assert(parsed?.transactionNumber?.startsWith("SYN-") == true)
    }
}
