package com.truwrk.efoy.data

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class AccountManagerUnitTest {
    private lateinit var accountDao: AccountDao
    private lateinit var transactionDao: TransactionDao
    private lateinit var database: AppDatabase
    private lateinit var accountManager: AccountManager

    @Before
    fun setup() {
        accountDao = mock()
        transactionDao = mock()
        database = mock {
            on { accountDao() } doReturn accountDao
            on { transactionDao() } doReturn transactionDao
        }
        
        val mockContext = mock<Context>()
        accountManager = AccountManager(mockContext, database)
    }

    @Test
    fun testFindAccountByIdentifier() {
        val accounts = listOf(
            Account(id = 1, platform = "CBE", name = "Main", accountNumber = "1000123456789"),
            Account(id = 2, platform = "CBE", name = "Masked", accountNumber = "1000****789"),
            Account(id = 3, platform = "TELEBIRR", name = "Wallet", accountNumber = "251912345678")
        )

        // 1. Exact match
        val matched1 = accountManager.findAccountByIdentifier(accounts, "1000123456789", "CBE")
        assertEquals(1, matched1?.id)

        // 2. Regex match
        val matched3 = accountManager.findAccountByIdentifier(accounts, "10008888789", "CBE")
        assertEquals(2, matched3?.id)

        // 3. Reverse Regex match
        val matched4 = accountManager.findAccountByIdentifier(accounts, "1000****789", "CBE")
        assertEquals(2, matched4?.id)
        
        // 4. Cross-platform match (Relaxed platform restriction)
        val matched5 = accountManager.findAccountByIdentifier(accounts, "251912345678", "CBE")
        assertEquals(3, matched5?.id)
    }

    @Test
    fun testBankNameNormalization() {
        assertEquals("cbe", accountManager.normalizeCounterpartyName("Commercial Bank of Ethiopia"))
        assertEquals("awash", accountManager.normalizeCounterpartyName("Awash International Bank S C"))
        assertEquals("telebirr", accountManager.normalizeCounterpartyName("Telebirr Account"))
    }

    @Test
    fun testFindAccountByName() {
        val accounts = listOf(
            Account(id = 1, platform = "AWASH", name = "My Awash", accountNumber = "01320"),
            Account(id = 2, platform = "CBE", name = "CBE Account", ownerName = "John Doe", accountNumber = "1000")
        )

        // Match by part of name
        assertEquals(1, accountManager.findAccountByName(accounts, "awash")?.id)
        // Match by owner name
        assertEquals(2, accountManager.findAccountByName(accounts, "john")?.id)
    }

    @Test
    fun testCrossPlatformTransferDetection() = runBlocking {
        // Setup accounts: Awash and Telebirr
        val idAwash = 1
        val idTele = 2
        val accountAwash = Account(id = idAwash, platform = "AWASH", name = "Awash Main", accountNumber = "01320920328000")
        val accountTele = Account(id = idTele, platform = "TELEBIRR", name = "My Telebirr", accountNumber = "251912131441")
        
        whenever(accountDao.getAllAccountsInternal()).doReturn(listOf(accountAwash, accountTele))
        whenever(transactionDao.getContextForTransaction(any())).doReturn(null)

        // --- Message 1: Awash OUT to Telebirr ---
        val txAwashOut = Transaction(
            id = 101,
            accountId = idAwash,
            amount = 1000.0,
            direction = "OUT",
            platform = "AWASH",
            sourceAccount = "01320920328000/BANK",
            destinationAccount = "251912131441",
            rawMessage = "Awash to Telebirr",
            timestamp = 2000000
        )
        whenever(transactionDao.getTransactionById(101)).doReturn(txAwashOut)
        whenever(transactionDao.findMatchingTransferLeg(any(), any(), any(), any(), any(), any())).doReturn(emptyList())

        accountManager.detectInterAccountTransaction(101)
        
        verify(transactionDao).updateTransaction(txAwashOut.copy(
            counterpartyAccountId = idTele,
            movementType = "InternalTransfer"
        ))

        // --- Message 2: Telebirr IN from Awash ---
        val txTeleIn = Transaction(
            id = 102,
            accountId = idTele,
            amount = 1000.0,
            direction = "IN",
            platform = "TELEBIRR",
            sourceAccount = "Awash International Bank S C",
            destinationAccount = "251912131441",
            rawMessage = "Telebirr from Awash",
            timestamp = 2000100
        )
        whenever(transactionDao.getTransactionById(102)).doReturn(txTeleIn)
        whenever(transactionDao.findMatchingTransferLeg(any(), any(), any(), any(), any(), any())).doReturn(listOf(txAwashOut))

        accountManager.detectInterAccountTransaction(102)

        verify(transactionDao).updateTransaction(txTeleIn.copy(
            counterpartyAccountId = idAwash,
            movementType = "InternalTransfer"
        ))
    }

    @Test
    fun testLegalNameMatchDetection() = runBlocking {
        val id1 = 1
        val id2 = 2
        val legalName = "Abenezer Meseret Wondimu"
        
        val account1 = Account(id = id1, platform = "CBE", name = "My CBE", accountNumber = "1000", ownerName = legalName)
        val account2 = Account(id = id2, platform = "TELEBIRR", name = "My Tele", accountNumber = "2519", ownerName = legalName)
        
        // When checking for account 2, it should only see account 1 as a candidate
        whenever(accountDao.getAllAccountsInternal()).doReturn(listOf(account1, account2))
        whenever(transactionDao.getContextForTransaction(any())).doReturn(null)

        // Incoming transaction to Telebirr where payer is "Abenezer ..."
        val txTeleIn = Transaction(
            id = 101,
            accountId = id2,
            amount = 100.0,
            direction = "IN",
            platform = "TELEBIRR",
            sourceAccount = "UNKNOWN",
            payerName = legalName,
            destinationAccount = "2519",
            rawMessage = "Received from $legalName",
            timestamp = 1000
        )
        whenever(transactionDao.getTransactionById(101)).doReturn(txTeleIn)
        whenever(transactionDao.findMatchingTransferLeg(any(), any(), any(), any(), any(), any())).doReturn(emptyList())

        accountManager.detectInterAccountTransaction(101)

        verify(transactionDao).updateTransaction(txTeleIn.copy(
            counterpartyAccountId = id1,
            movementType = "InternalTransfer"
        ))
    }

    @Test
    fun testInterAccountDetectionFlow() = runBlocking {
        val id1 = 1
        val id2 = 2
        
        val account2 = Account(id = id2, platform = "CBE", name = "A2", accountNumber = "222")
        
        val txOut = Transaction(
            id = 101,
            accountId = id1,
            amount = 100.0,
            direction = "OUT",
            platform = "CBE",
            sourceAccount = "111",
            destinationAccount = "222",
            rawMessage = "Send",
            timestamp = 1000
        )

        val txIn = Transaction(
            id = 102,
            accountId = id2,
            amount = 100.0,
            direction = "IN",
            platform = "CBE",
            sourceAccount = "111",
            destinationAccount = "222",
            rawMessage = "Receive",
            timestamp = 1100
        )

        // Mock DAO responses
        whenever(transactionDao.getTransactionById(101)).doReturn(txOut)
        whenever(accountDao.getAllAccountsInternal()).doReturn(listOf(account2))
        whenever(transactionDao.findMatchingTransferLeg(any(), any(), any(), any(), any(), any()))
            .doReturn(listOf(txIn))
        whenever(transactionDao.getContextForTransaction(any())).doReturn(null)

        // Run detection
        accountManager.detectInterAccountTransaction(101)

        // Verify calls
        verify(transactionDao).updateTransaction(txOut.copy(
            counterpartyAccountId = id2,
            movementType = "InternalTransfer"
        ))
        verify(transactionDao).updateTransaction(txIn.copy(
            counterpartyAccountId = id1,
            movementType = "InternalTransfer"
        ))
        verify(transactionDao, org.mockito.Mockito.times(2)).insertTransactionContext(any())
    }

    @Test
    fun testUnlinkInternalTransfer() = runBlocking {
        val id1 = 101
        val id2 = 102
        val accId1 = 1
        val accId2 = 2

        val tx1 = Transaction(
            id = id1,
            accountId = accId1,
            amount = 500.0,
            direction = "OUT",
            platform = "CBE",
            rawMessage = "Msg 1",
            timestamp = 1000,
            movementType = "InternalTransfer",
            counterpartyAccountId = id2
        )

        val tx2 = Transaction(
            id = id2,
            accountId = accId2,
            amount = 500.0,
            direction = "IN",
            platform = "TELEBIRR",
            rawMessage = "Msg 2",
            timestamp = 1100,
            movementType = "InternalTransfer",
            counterpartyAccountId = id1
        )

        whenever(transactionDao.getTransactionById(id1)).doReturn(tx1)
        whenever(transactionDao.getTransactionById(id2)).doReturn(tx2)
        whenever(transactionDao.getContextForTransaction(id2)).doReturn(TransactionContext(transactionId = id2, assignedCategory = "Transfer"))

        // Unlink tx1
        accountManager.unlinkInternalTransfer(id1)

        // Verify tx1 updated to nulls
        verify(transactionDao).updateTransaction(tx1.copy(
            movementType = null,
            counterpartyAccountId = null
        ))

        // Verify matching leg tx2 also updated to nulls
        verify(transactionDao).updateTransaction(tx2.copy(
            movementType = null,
            counterpartyAccountId = null
        ))

        // Verify category for tx2 was cleared
        verify(transactionDao).insertTransactionContext(TransactionContext(transactionId = id2, assignedCategory = null))
    }
}
