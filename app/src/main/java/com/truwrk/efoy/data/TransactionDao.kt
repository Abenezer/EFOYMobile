package com.truwrk.efoy.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction as RoomTransaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<Transaction>>

    @Insert
    suspend fun insertTransaction(transaction: Transaction): Long

    @androidx.room3.Update
    suspend fun updateTransaction(transaction: Transaction)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransactionById(id: Int): Transaction?

    @Insert
    suspend fun insertTransactionContext(context: TransactionContext)

    @Query("SELECT * FROM transaction_contexts WHERE transactionId = :transactionId")
    suspend fun getContextForTransaction(transactionId: Int): TransactionContext?
}
