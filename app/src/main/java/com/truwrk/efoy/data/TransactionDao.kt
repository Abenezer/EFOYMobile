package com.truwrk.efoy.data

import androidx.paging.PagingSource
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import androidx.room3.Transaction as RoomTransaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY transactionDate DESC, timestamp DESC")
    fun getAllTransactions(): Flow<List<Transaction>>

    @RoomTransaction
    @Query("SELECT * FROM transactions ORDER BY transactionDate DESC, timestamp DESC")
    fun getAllTransactionsWithContext(): Flow<List<TransactionWithContext>>

    @RoomTransaction
    @Query("SELECT * FROM transactions ORDER BY transactionDate DESC, timestamp DESC")
    fun getTransactionsPaged(): PagingSource<Int, TransactionWithContext>

    @RoomTransaction
    @Query("""
        SELECT * FROM transactions 
        WHERE (:direction IS NULL OR direction = :direction)
        AND (:platform IS NULL OR platform = :platform)
        ORDER BY transactionDate DESC, timestamp DESC
    """)
    fun getFilteredTransactionsPaged(direction: String?, platform: String?): PagingSource<Int, TransactionWithContext>

    @RoomTransaction
    @Query("""
        SELECT * FROM transactions 
        WHERE (:direction IS NULL OR direction = :direction)
        AND (:accountId IS NULL OR accountId = :accountId)
        ORDER BY transactionDate DESC, timestamp DESC
    """)
    fun getFilteredTransactionsByAccountPaged(direction: String?, accountId: Int?): PagingSource<Int, TransactionWithContext>

    @RoomTransaction
    @Query("""
        SELECT transactions.* FROM transactions
        LEFT JOIN transaction_contexts ON transactions.id = transaction_contexts.transactionId
        WHERE (:direction IS NULL OR direction = :direction)
        AND (:accountId IS NULL OR accountId = :accountId)
        AND (:category IS NULL OR transaction_contexts.assignedCategory = :category)
        AND (:movType IS NULL OR movementType = :movType)
        ORDER BY transactions.transactionDate DESC, transactions.timestamp DESC
    """)
    fun getFilteredTransactionsPagedFull(
        direction: String?,
        accountId: Int?,
        category: String?,
        movType: String?
    ): PagingSource<Int, TransactionWithContext>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransaction(transaction: Transaction): Long

    @Update
    suspend fun updateTransaction(transaction: Transaction)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransactionById(id: Int): Transaction?

    @Query("""
        SELECT * FROM transactions 
        WHERE accountId = :accountId AND balanceAfter IS NOT NULL 
        ORDER BY transactionDate DESC, timestamp DESC, id DESC 
        LIMIT 1
    """)
    suspend fun getLatestTransactionWithBalance(accountId: Int): Transaction?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactionContext(context: TransactionContext)

    @Query("SELECT * FROM transaction_contexts WHERE transactionId = :transactionId")
    suspend fun getContextForTransaction(transactionId: Int): TransactionContext?

    @Query("SELECT * FROM transactions WHERE transactionNumber = :transactionNumber LIMIT 1")
    suspend fun getTransactionByNumber(transactionNumber: String): Transaction?

    @Query("SELECT * FROM transactions WHERE receiptUrl = :receiptUrl LIMIT 1")
    suspend fun getTransactionByReceiptUrl(receiptUrl: String): Transaction?

    @Query("SELECT * FROM transactions WHERE transactionNumber = :transactionNumber AND id != :excludeId LIMIT 1")
    suspend fun getTransactionByNumberExcluding(transactionNumber: String, excludeId: Int): Transaction?

    @Query("""
        SELECT * FROM transactions 
        WHERE amount = :amount 
        AND accountId != :excludeAccountId 
        AND direction = :direction 
        AND (transactionDate BETWEEN :startTime AND :endTime OR timestamp BETWEEN :startTime AND :endTime)
        ORDER BY ABS(COALESCE(transactionDate, timestamp) - :targetTime) ASC
    """)
    suspend fun findMatchingTransferLeg(
        amount: Double,
        excludeAccountId: Int,
        direction: String,
        startTime: Long,
        endTime: Long,
        targetTime: Long
    ): List<Transaction>

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Int)
}
