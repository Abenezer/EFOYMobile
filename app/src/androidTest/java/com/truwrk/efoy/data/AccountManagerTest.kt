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
        val id1 = accountDao.insertAccount(Account(platform = "CBE", name = "A1", accountNumber = "111")).toInt()
        val id2 = accountDao.insertAccount(Account(platform = "CBE", name = "A2", accountNumber = "222")).toInt()

        val txOut = Transaction(
            accountId = id1, amount = 500.0, direction = "OUT", platform = "CBE",
            sourceAccount = "111", destinationAccount = "222",
            rawMessage = "msg", timestamp = System.currentTimeMillis()
        )
        val txIdOut = transactionDao.insertTransaction(txOut).toInt()

        val txIn = Transaction(
            accountId = id2, amount = 500.0, direction = "IN", platform = "CBE",
            sourceAccount = "111", destinationAccount = "222",
            rawMessage = "msg", timestamp = System.currentTimeMillis() + 1000
        )
        val txIdIn = transactionDao.insertTransaction(txIn).toInt()

        accountManager.matchAndLinkTransaction(txIdOut)
        
        val updatedTxOut = transactionDao.getTransactionById(txIdOut)
        assertEquals(id2, updatedTxOut?.counterpartyAccountId)
        assertEquals("InternalTransfer", updatedTxOut?.movementType)
        
        val updatedTxIn = transactionDao.getTransactionById(txIdIn)
        assertEquals(id1, updatedTxIn?.counterpartyAccountId)
        assertEquals("InternalTransfer", updatedTxIn?.movementType)
    }

    @Test
    fun testLongTimeWindowTransferDetection() = runBlocking {
        val id1 = accountDao.insertAccount(Account(platform = "CBE", name = "A1", accountNumber = "111")).toInt()
        val id2 = accountDao.insertAccount(Account(platform = "CBE", name = "A2", accountNumber = "222")).toInt()

        val now = System.currentTimeMillis()
        val txIdOut = transactionDao.insertTransaction(Transaction(
            accountId = id1, amount = 100.0, direction = "OUT", platform = "CBE",
            sourceAccount = "111", destinationAccount = "222", rawMessage = "msg", timestamp = now
        )).toInt()

        val txIdIn = transactionDao.insertTransaction(Transaction(
            accountId = id2, amount = 100.0, direction = "IN", platform = "CBE",
            sourceAccount = "111", destinationAccount = "222", rawMessage = "msg", timestamp = now + 45 * 60 * 1000 // 45 mins later
        )).toInt()

        accountManager.matchAndLinkTransaction(txIdOut)

        val updatedOut = transactionDao.getTransactionById(txIdOut)
        assertEquals("InternalTransfer", updatedOut?.movementType)
        assertEquals(id2, updatedOut?.counterpartyAccountId)

        val updatedIn = transactionDao.getTransactionById(txIdIn)
        assertEquals("InternalTransfer", updatedIn?.movementType)
        assertEquals(id1, updatedIn?.counterpartyAccountId)
    }

    @Test
    fun testManualLinkInternalTransfer() = runBlocking {
        val id1 = accountDao.insertAccount(Account(platform = "CBE", name = "A1", accountNumber = "111")).toInt()
        val id2 = accountDao.insertAccount(Account(platform = "CBE", name = "A2", accountNumber = "222")).toInt()

        val now = System.currentTimeMillis()
        // Create transactions without clear identifiers
        val txIdOut = transactionDao.insertTransaction(Transaction(
            accountId = id1, amount = 200.0, direction = "OUT", platform = "CBE",
            sourceAccount = "111", rawMessage = "msg", timestamp = now
        )).toInt()

        val txIdIn = transactionDao.insertTransaction(Transaction(
            accountId = id2, amount = 200.0, direction = "IN", platform = "CBE",
            destinationAccount = "222", rawMessage = "msg", timestamp = now + 500
        )).toInt()

        // Manually link
        accountManager.linkInternalTransfer(txIdOut)

        val updatedOut = transactionDao.getTransactionById(txIdOut)
        assertEquals("InternalTransfer", updatedOut?.movementType)
        assertEquals(id2, updatedOut?.counterpartyAccountId)

        val updatedIn = transactionDao.getTransactionById(txIdIn)
        assertEquals("InternalTransfer", updatedIn?.movementType)
        assertEquals(id1, updatedIn?.counterpartyAccountId)
    }

    @Test
    fun testRobustCrossPlatformTransferDetection() = runBlocking {
        val cbeId = accountDao.insertAccount(Account(platform = "CBE", name = "My CBE", accountNumber = "1000")).toInt()
        val teleId = accountDao.insertAccount(Account(platform = "TELEBIRR", name = "My Tele", accountNumber = "0911")).toInt()

        val now = System.currentTimeMillis()

        // CBE SMS: "transferred 1000 ETB to Telebirr (0911...)"
        val txOut = Transaction(
            accountId = cbeId, amount = 1000.0, direction = "OUT", platform = "CBE",
            sourceAccount = "1000", destinationAccount = "Telebirr (0911...)",
            rawMessage = "transferred 1000 ETB to Telebirr (0911...)", timestamp = now
        )
        val txIdOut = transactionDao.insertTransaction(txOut).toInt()

        // Telebirr SMS: "received 1000 ETB from CBE"
        val txIn = Transaction(
            accountId = teleId, amount = 1000.0, direction = "IN", platform = "TELEBIRR",
            sourceAccount = "CBE", destinationAccount = "0911",
            rawMessage = "received 1000 ETB from CBE", timestamp = now + 5000
        )
        val txIdIn = transactionDao.insertTransaction(txIn).toInt()

        // Run detection on CBE transaction
        accountManager.matchAndLinkTransaction(txIdOut)

        val updatedOut = transactionDao.getTransactionById(txIdOut)
        assertEquals("InternalTransfer", updatedOut?.movementType)
        assertEquals(teleId, updatedOut?.counterpartyAccountId)

        val updatedIn = transactionDao.getTransactionById(txIdIn)
        assertEquals("InternalTransfer", updatedIn?.movementType)
        assertEquals(cbeId, updatedIn?.counterpartyAccountId)
    }
}
