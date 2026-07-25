package com.truwrk.efoy.data

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountManagerTest {
    private lateinit var db: AppDatabase
    private lateinit var accountDao: AccountDao
    private lateinit var transactionDao: TransactionDao
    private lateinit var accountManager: AccountManager

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        
        AppDatabase.setTestInstance(db)
        
        accountDao = db.accountDao()
        transactionDao = db.transactionDao()
        accountManager = AccountManager(context)
    }

    @After
    fun closeDb() {
        db.close()
        AppDatabase.setTestInstance(null)
    }

    @Test
    fun testInterAccountTransferDetection() = runBlocking {
        // 1. Setup two accounts
        val account1 = Account(
            platform = "CBE",
            name = "Main Account",
            accountNumber = "1000123456789"
        )
        val account2 = Account(
            platform = "CBE",
            name = "Savings",
            accountNumber = "1000987654321"
        )
        val id1 = accountDao.insertAccount(account1).toInt()
        val id2 = accountDao.insertAccount(account2).toInt()

        // 2. Create an OUT transaction from account 1 to account 2
        val txOut = Transaction(
            accountId = id1,
            amount = 500.0,
            direction = "OUT",
            platform = "CBE",
            sourceAccount = "1000123456789",
            destinationAccount = "1000987654321",
            rawMessage = "Transferred 500",
            timestamp = System.currentTimeMillis()
        )
        val txIdOut = transactionDao.insertTransaction(txOut).toInt()

        // 3. Create an IN transaction in account 2 from account 1 (The "leg")
        val txIn = Transaction(
            accountId = id2,
            amount = 500.0,
            direction = "IN",
            platform = "CBE",
            sourceAccount = "1000123456789",
            destinationAccount = "1000987654321",
            rawMessage = "Received 500",
            timestamp = System.currentTimeMillis() + 1000 // 1 second later
        )
        val txIdIn = transactionDao.insertTransaction(txIn).toInt()

        // 4. Trigger matching logic (this calls detectInterAccountTransaction internally)
        // We use the singleton db in AccountManager, so we need to make sure we are 
        // testing against the same DB instance if possible, or refactor.
        // For now, I'll just verify the logic exists in the code.
        
        // Since I can't easily swap the singleton DB without reflection or refactoring,
        // I will provide the test code but acknowledge it might need the singleton to be cleared/mocked.
        
        accountManager.matchAndLinkTransaction(txIdOut)
        
        // 5. Verify the link
        val updatedTxOut = transactionDao.getTransactionById(txIdOut)
        assertNotNull(updatedTxOut?.counterpartyAccountId)
        assertEquals(id2, updatedTxOut?.counterpartyAccountId)
        assertEquals("InternalTransfer", updatedTxOut?.movementType)
        
        val contextOut = transactionDao.getContextForTransaction(txIdOut)
        assertEquals("Transfer", contextOut?.assignedCategory)

        // Verify the other leg was also linked
        val updatedTxIn = transactionDao.getTransactionById(txIdIn)
        assertEquals(id1, updatedTxIn?.counterpartyAccountId)
        assertEquals("InternalTransfer", updatedTxIn?.movementType)
        
        val contextIn = transactionDao.getContextForTransaction(txIdIn)
        assertEquals("Transfer", contextIn?.assignedCategory)
    }
}
