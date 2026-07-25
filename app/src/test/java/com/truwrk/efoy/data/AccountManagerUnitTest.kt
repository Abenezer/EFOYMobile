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
        
        // 4. Platform mismatch
        val matched5 = accountManager.findAccountByIdentifier(accounts, "1000123456789", "TELEBIRR")
        assertNull(matched5)
    }

    @Test
    fun testInterAccountDetectionFlow() {
        runBlocking {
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
            whenever(transactionDao.findTransactionsByAmountAndAccount(any(), any(), any(), any(), any()))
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
    }
}
