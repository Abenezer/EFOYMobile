package com.truwrk.efoy.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AccountManager(
    private val context: Context,
    private val database: AppDatabase = AppDatabase.getDatabase(context)
) {
    private val accountDao = database.accountDao()
    private val transactionDao = database.transactionDao()

    companion object {
        private val mutex = Mutex()
    }

    suspend fun matchAndLinkTransaction(transactionId: Int, ownerName: String? = null) = mutex.withLock {
        val transaction = transactionDao.getTransactionById(transactionId) ?: return@withLock
        
        val accountIdentifier = if (transaction.direction == "IN") {
            transaction.destinationAccount
        } else {
            transaction.sourceAccount
        }

        Log.d("AccountManager", "Matching transaction $transactionId [${transaction.platform}] Identifier: $accountIdentifier, Name: $ownerName")

        val accounts = accountDao.getAccountsByPlatform(transaction.platform)
        var matchedAccount: Account? = null

        // --- STAGE 1: Explicit Identifier Matching (Bidirectional Regex) ---
        if (accountIdentifier != null) {
            // 1a: Direct Match
            matchedAccount = accounts.find { it.accountNumber == accountIdentifier }
            
            if (matchedAccount == null) {
                // 1b: Regex Match (Identifier as Pattern vs Existing Accounts)
                val pattern = accountIdentifier.replace("*", ".*").replace("x", ".*").replace("..*", ".*")
                val regex = Regex(pattern, RegexOption.IGNORE_CASE)
                matchedAccount = accounts.find { regex.matches(it.accountNumber) }
            }
            
            if (matchedAccount == null) {
                // 1c: Reverse Regex Match (Existing Account as Pattern vs New Identifier)
                matchedAccount = accounts.find { existing ->
                    val existingPattern = existing.accountNumber.replace("*", ".*").replace("x", ".*").replace("..*", ".*")
                    val existingRegex = Regex(existingPattern, RegexOption.IGNORE_CASE)
                    existingRegex.matches(accountIdentifier)
                }
            }
        }

        // --- STAGE 2: Name-Based Matching (Especially for Telebirr OUT) ---
        if (matchedAccount == null) {
            val transactionName = ownerName ?: if (transaction.direction == "IN") transaction.receiverName else transaction.payerName
            if (transactionName != null) {
                matchedAccount = accounts.find { 
                    it.ownerName?.equals(transactionName, ignoreCase = true) == true ||
                    it.name.equals(transactionName, ignoreCase = true)
                }
            }
        }

        // --- STAGE 3: Implicit Platform Matching (If only one account exists for this platform) ---
        if (matchedAccount == null && accounts.size == 1) {
            matchedAccount = accounts[0]
            Log.d("AccountManager", "Implicitly linking to the only existing account for ${transaction.platform}: ${matchedAccount.accountNumber}")
        }

        // --- STAGE 4: Creation or Upgrading ---
        if (matchedAccount == null) {
            // Create new account
            val derivedOwnerName = ownerName ?: if (transaction.direction == "IN") transaction.receiverName else transaction.payerName
            val newAccount = Account(
                platform = transaction.platform,
                name = accountIdentifier ?: derivedOwnerName ?: "Unknown Account",
                accountNumber = accountIdentifier ?: "HIDDEN-${System.currentTimeMillis()}",
                ownerName = derivedOwnerName,
                balance = transaction.balanceAfter ?: 0.0,
                lastTransactionId = transaction.id,
                lastTransactionDate = transaction.transactionDate ?: transaction.timestamp
            )
            val id = accountDao.insertAccount(newAccount)
            matchedAccount = newAccount.copy(id = id.toInt())
            Log.d("AccountManager", "Created new account for $accountIdentifier with id $id")
        } else {
            // Check for upgrades (Mask -> Full Number or Null -> Name)
            val isIdentifierBetter = accountIdentifier != null && 
                                   (matchedAccount.accountNumber.contains("*") || matchedAccount.accountNumber.contains("x") || matchedAccount.accountNumber.startsWith("HIDDEN-")) &&
                                   !accountIdentifier.contains("*") && !accountIdentifier.contains("x")
            
            val isNameBetter = (ownerName != null && matchedAccount.ownerName == null) ||
                             (matchedAccount.name.startsWith("HIDDEN-") && accountIdentifier != null)

            if (isIdentifierBetter || isNameBetter) {
                val upgradedAccount = matchedAccount.copy(
                    accountNumber = if (isIdentifierBetter) accountIdentifier else matchedAccount.accountNumber,
                    name = if (isIdentifierBetter) accountIdentifier else matchedAccount.name,
                    ownerName = ownerName ?: matchedAccount.ownerName
                )
                accountDao.updateAccount(upgradedAccount)
                matchedAccount = upgradedAccount
                Log.d("AccountManager", "Upgraded account ${matchedAccount.id}: ID=${matchedAccount.accountNumber}, Name=${matchedAccount.ownerName}")
            }
        }

        // Link transaction to account
        if (transaction.accountId != matchedAccount.id) {
            val updatedTransaction = transaction.copy(accountId = matchedAccount.id)
            transactionDao.updateTransaction(updatedTransaction)
            Log.d("AccountManager", "Linked transaction $transactionId to account ${matchedAccount.id}")
        }

        // Always sync account balance from the absolute latest transaction in the database
        syncAccountBalance(matchedAccount.id, ownerName)

        // Detect inter-account transfers
        detectInterAccountTransaction(transaction.id)
    }

    internal suspend fun detectInterAccountTransaction(transactionId: Int) {
        val transaction = transactionDao.getTransactionById(transactionId) ?: return
        
        val counterpartyIdentifier = if (transaction.direction == "IN") {
            transaction.sourceAccount
        } else {
            transaction.destinationAccount
        } ?: return

        Log.d("AccountManager", "Detecting inter-account transfer for $transactionId. Counterparty: $counterpartyIdentifier")

        // 1. Find if the counterparty is one of our own accounts
        val allAccounts = accountDao.getAllAccountsInternal()
        val matchedAccount = findAccountByIdentifier(allAccounts, counterpartyIdentifier, transaction.platform)

        if (matchedAccount != null) {
            Log.d("AccountManager", "Inter-account transfer detected! Linked to account ${matchedAccount.id}")
            
            // 2. Link the current transaction
            transactionDao.updateTransaction(transaction.copy(
                counterpartyAccountId = matchedAccount.id,
                movementType = "InternalTransfer"
            ))
            
            // 3. Set category to "Transfer"
            val existingContext = transactionDao.getContextForTransaction(transactionId)
            val newContext = existingContext?.copy(assignedCategory = "Transfer", isAutoLabeled = true)
                ?: TransactionContext(transactionId = transactionId, assignedCategory = "Transfer", isAutoLabeled = true)
            transactionDao.insertTransactionContext(newContext)

            // 4. Try to find the matching "leg" in the counterparty account
            // Look for a transaction with same amount, opposite direction, same platform, within 10 minutes
            val oppositeDirection = if (transaction.direction == "IN") "OUT" else "IN"
            val timeWindow = 10 * 60 * 1000 // 10 minutes
            val txTime = transaction.transactionDate ?: transaction.timestamp
            
            val possibleLegs = transactionDao.findTransactionsByAmountAndAccount(
                amount = transaction.amount,
                accountId = matchedAccount.id,
                direction = oppositeDirection,
                startTime = txTime - timeWindow,
                endTime = txTime + timeWindow
            )

            val matchingLeg = possibleLegs.firstOrNull() // Take the closest or first match
            if (matchingLeg != null) {
                Log.d("AccountManager", "Found matching leg for inter-account transfer: ${matchingLeg.id}")
                
                // Link the other leg back to our current account
                transactionDao.updateTransaction(matchingLeg.copy(
                    counterpartyAccountId = transaction.accountId,
                    movementType = "InternalTransfer"
                ))
                
                // Categorize the other leg too
                val legContext = transactionDao.getContextForTransaction(matchingLeg.id)
                val newLegContext = legContext?.copy(assignedCategory = "Transfer", isAutoLabeled = true)
                    ?: TransactionContext(transactionId = matchingLeg.id, assignedCategory = "Transfer", isAutoLabeled = true)
                transactionDao.insertTransactionContext(newLegContext)
            }
        }
    }

    internal fun findAccountByIdentifier(accounts: List<Account>, identifier: String, platform: String): Account? {
        // Only match accounts on the same platform for now (or relax this if needed)
        val platformAccounts = accounts.filter { it.platform == platform }
        
        // Direct Match
        var matched = platformAccounts.find { it.accountNumber == identifier }
        if (matched != null) return matched

        // Regex Match (Identifier as Pattern vs Existing Accounts)
        val pattern = identifier.replace("*", ".*").replace("x", ".*").replace("..*", ".*")
        val regex = try { Regex(pattern, RegexOption.IGNORE_CASE) } catch (e: Exception) { null }
        if (regex != null) {
            matched = platformAccounts.find { regex.matches(it.accountNumber) }
            if (matched != null) return matched
        }

        // Reverse Regex Match (Existing Account as Pattern vs New Identifier)
        matched = platformAccounts.find { existing ->
            val existingPattern = existing.accountNumber.replace("*", ".*").replace("x", ".*").replace("..*", ".*")
            val existingRegex = try { Regex(existingPattern, RegexOption.IGNORE_CASE) } catch (e: Exception) { null }
            existingRegex?.matches(identifier) == true
        }
        
        return matched
    }

    private suspend fun syncAccountBalance(accountId: Int, enrichedOwnerName: String? = null) {
        val account = accountDao.getAccountById(accountId) ?: return
        val latestTx = transactionDao.getLatestTransactionWithBalance(accountId)
        
        val shouldUpdateOwner = enrichedOwnerName != null && account.ownerName == null
        
        if (latestTx != null) {
            val txDate = latestTx.transactionDate ?: latestTx.timestamp
            
            // Only update balance if the latest transaction in DB is newer than or equal to current account state
            if (account.lastTransactionDate == null || txDate >= account.lastTransactionDate) {
                val updatedAccount = account.copy(
                    balance = latestTx.balanceAfter ?: account.balance,
                    lastTransactionId = latestTx.id,
                    lastTransactionDate = txDate,
                    ownerName = if (shouldUpdateOwner) enrichedOwnerName else account.ownerName
                )
                accountDao.updateAccount(updatedAccount)
                Log.d("AccountManager", "Synced account $accountId balance to ${updatedAccount.balance} from tx ${latestTx.id}")
            } else if (shouldUpdateOwner) {
                accountDao.updateAccount(account.copy(ownerName = enrichedOwnerName))
            }
        } else if (shouldUpdateOwner) {
            accountDao.updateAccount(account.copy(ownerName = enrichedOwnerName))
        }
    }
}
