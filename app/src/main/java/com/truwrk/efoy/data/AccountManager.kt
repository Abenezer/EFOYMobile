package com.truwrk.efoy.data

import android.content.Context
import android.util.Log

class AccountManager(private val context: Context) {
    private val database = AppDatabase.getDatabase(context)
    private val accountDao = database.accountDao()
    private val transactionDao = database.transactionDao()

    suspend fun matchAndLinkTransaction(transactionId: Int, ownerName: String? = null) {
        val transaction = transactionDao.getTransactionById(transactionId) ?: return
        
        val accountIdentifier = if (transaction.direction == "IN") {
            transaction.destinationAccount
        } else {
            transaction.sourceAccount
        } ?: return

        Log.d("AccountManager", "Matching transaction $transactionId with identifier: $accountIdentifier")

        val accounts = accountDao.getAccountsByPlatform(transaction.platform)
        var matchedAccount = accounts.find { it.accountNumber == accountIdentifier }

        if (matchedAccount == null) {
            // Try regex matching for masked numbers
            val pattern = accountIdentifier.replace("*", ".*").replace("x", ".*")
                .replace("..*", ".*") // clean up consecutive stars
            val regex = Regex(pattern, RegexOption.IGNORE_CASE)
            matchedAccount = accounts.find { regex.matches(it.accountNumber) }
        }

        if (matchedAccount == null) {
            // Create new account if not found
            val derivedOwnerName = ownerName ?: if (transaction.direction == "IN") transaction.receiverName else transaction.payerName
            val newAccount = Account(
                platform = transaction.platform,
                name = accountIdentifier,
                accountNumber = accountIdentifier,
                ownerName = derivedOwnerName,
                balance = transaction.balanceAfter ?: 0.0,
                lastTransactionId = transaction.id,
                lastTransactionDate = transaction.transactionDate ?: transaction.timestamp
            )
            val id = accountDao.insertAccount(newAccount)
            matchedAccount = newAccount.copy(id = id.toInt())
            Log.d("AccountManager", "Created new account for $accountIdentifier with id $id")
        } else {
            // Link existing account and update balance if this transaction is newer
            val txDate = transaction.transactionDate ?: transaction.timestamp
            val shouldUpdateBalance = matchedAccount.lastTransactionDate == null || txDate >= matchedAccount.lastTransactionDate
            val shouldUpdateOwner = ownerName != null && matchedAccount.ownerName == null
            
            if (shouldUpdateBalance || shouldUpdateOwner) {
                val updatedAccount = matchedAccount.copy(
                    balance = if (shouldUpdateBalance) (transaction.balanceAfter ?: matchedAccount.balance) else matchedAccount.balance,
                    lastTransactionId = if (shouldUpdateBalance) transaction.id else matchedAccount.lastTransactionId,
                    lastTransactionDate = if (shouldUpdateBalance) txDate else matchedAccount.lastTransactionDate,
                    ownerName = if (shouldUpdateOwner) ownerName else matchedAccount.ownerName
                )
                accountDao.updateAccount(updatedAccount)
                Log.d("AccountManager", "Updated account ${matchedAccount.accountNumber}: balance=${updatedAccount.balance}, owner=${updatedAccount.ownerName}")
            }
        }

        // Link transaction to account
        if (transaction.accountId != matchedAccount.id) {
            transactionDao.updateTransaction(transaction.copy(accountId = matchedAccount.id))
            Log.d("AccountManager", "Linked transaction $transactionId to account ${matchedAccount.id}")
        }
    }
}
