package com.truwrk.efoy.data

import android.content.Context
import androidx.paging.PagingSource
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
class TransactionDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var transactionDao: TransactionDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        
        transactionDao = db.transactionDao()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun testTagFilteringOrLogic() = runBlocking {
        // 1. Setup transactions
        val tx1Id = transactionDao.insertTransaction(Transaction(
            amount = 100.0, direction = "OUT", platform = "CBE", rawMessage = "tx1", timestamp = 1000
        )).toInt()
        val tx2Id = transactionDao.insertTransaction(Transaction(
            amount = 200.0, direction = "OUT", platform = "CBE", rawMessage = "tx2", timestamp = 2000
        )).toInt()
        val tx3Id = transactionDao.insertTransaction(Transaction(
            amount = 300.0, direction = "OUT", platform = "CBE", rawMessage = "tx3", timestamp = 3000
        )).toInt()

        // 2. Setup tags
        transactionDao.updateTransactionTags(tx1Id, listOf("TagA"))
        transactionDao.updateTransactionTags(tx2Id, listOf("TagB"))
        transactionDao.updateTransactionTags(tx3Id, listOf("TagA", "TagB"))

        // 3. Test filtering with TagA and TagB
        val tagList = listOf("TagA", "TagB")
        val pagingSource = transactionDao.getFilteredTransactionsPagedFull(
            direction = null,
            accountId = null,
            category = null,
            movType = null,
            excludeInternalTransfers = false,
            tagNames = tagList,
            hasTagFilter = true,
            dateFrom = null,
            dateTo = null
        )

        val result = pagingSource.load(
            PagingSource.LoadParams.Refresh(
                key = null,
                loadSize = 10,
                placeholdersEnabled = false
            )
        )

        if (result is PagingSource.LoadResult.Error) {
            fail("PagingSource load error: ${result.throwable}")
        }
        if (result is PagingSource.LoadResult.Invalid) {
            fail("PagingSource is invalid")
        }

        assertTrue("Load result should be a Page, but was $result", result is PagingSource.LoadResult.Page)
        val data = (result as PagingSource.LoadResult.Page).data
        
        val foundIds = data.map { it.transaction.id }
        assertEquals("Found transactions: $foundIds", 3, data.size)
        
        val ids = data.map { it.transaction.id }.toSet()
        assertTrue(ids.contains(tx1Id))
        assertTrue(ids.contains(tx2Id))
        assertTrue(ids.contains(tx3Id))
    }

    @Test
    fun testTagFilteringIndividual() = runBlocking {
        val tx1Id = transactionDao.insertTransaction(Transaction(
            amount = 100.0, direction = "OUT", platform = "CBE", rawMessage = "tx1", timestamp = 1000
        )).toInt()
        val tx2Id = transactionDao.insertTransaction(Transaction(
            amount = 200.0, direction = "OUT", platform = "CBE", rawMessage = "tx2", timestamp = 2000
        )).toInt()

        transactionDao.updateTransactionTags(tx1Id, listOf("TagA"))
        transactionDao.updateTransactionTags(tx2Id, listOf("TagB"))

        // Filter by TagA only
        val pagingSourceA = transactionDao.getFilteredTransactionsPagedFull(
            direction = null, accountId = null, category = null, movType = null,
            excludeInternalTransfers = false, tagNames = listOf("TagA"), hasTagFilter = true,
            dateFrom = null, dateTo = null
        )
        val resultA = pagingSourceA.load(PagingSource.LoadParams.Refresh(null, 10, false))
        assertEquals(1, (resultA as PagingSource.LoadResult.Page).data.size)
        assertEquals(tx1Id, resultA.data[0].transaction.id)

        // Filter by TagB only
        val pagingSourceB = transactionDao.getFilteredTransactionsPagedFull(
            direction = null, accountId = null, category = null, movType = null,
            excludeInternalTransfers = false, tagNames = listOf("TagB"), hasTagFilter = true,
            dateFrom = null, dateTo = null
        )
        val resultB = pagingSourceB.load(PagingSource.LoadParams.Refresh(null, 10, false))
        assertEquals(1, (resultB as PagingSource.LoadResult.Page).data.size)
        assertEquals(tx2Id, resultB.data[0].transaction.id)
    }
}
