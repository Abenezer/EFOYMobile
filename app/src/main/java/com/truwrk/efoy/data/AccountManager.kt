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
            // Enrichment data (ownerName != null) should trigger updates for more accurate bank data
            val isIdentifierBetter = accountIdentifier != null && 
                                   !accountIdentifier.contains("*") && !accountIdentifier.contains("x") &&
                                   (matchedAccount.accountNumber != accountIdentifier && 
                                    (matchedAccount.accountNumber.contains("*") || matchedAccount.accountNumber.contains("x") || 
                                     matchedAccount.accountNumber.startsWith("HIDDEN-") || ownerName != null))
            
            val isNameBetter = (ownerName != null && matchedAccount.ownerName != ownerName) ||
                             (matchedAccount.name.startsWith("HIDDEN-") && accountIdentifier != null)

            if (isIdentifierBetter || isNameBetter) {
                val upgradedAccount = matchedAccount.copy(
                    accountNumber = if (isIdentifierBetter) accountIdentifier else matchedAccount.accountNumber,
                    name = if (isIdentifierBetter && (matchedAccount.name.startsWith("HIDDEN-") || matchedAccount.name == matchedAccount.accountNumber)) accountIdentifier else matchedAccount.name,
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

    suspend fun linkInternalTransfer(transactionId: Int) = mutex.withLock {
        val transaction = transactionDao.getTransactionById(transactionId) ?: return@withLock
        
        // 1. Mark current as Transfer
        transactionDao.updateTransaction(transaction.copy(
            movementType = "InternalTransfer"
        ))
        
        val existingContext = transactionDao.getContextForTransaction(transactionId)
        val newContext = existingContext?.copy(assignedCategory = "Transfer", isAutoLabeled = false)
            ?: TransactionContext(transactionId = transactionId, assignedCategory = "Transfer", isAutoLabeled = false)
        transactionDao.insertTransactionContext(newContext)

        // 2. Proactively search for the leg
        detectInterAccountTransaction(transaction.id, forceSearch = true)
    }

    internal suspend fun detectInterAccountTransaction(transactionId: Int, forceSearch: Boolean = false) {
        val transaction = transactionDao.getTransactionById(transactionId) ?: return
        
        val counterpartyIdentifier = if (transaction.direction == "IN") {
            transaction.sourceAccount
        } else {
            transaction.destinationAccount
        }

        val counterpartyName = if (transaction.direction == "IN") {
            transaction.payerName
        } else {
            transaction.receiverName
        }

        Log.d("AccountManager", "Detecting inter-account transfer for $transactionId. ID: $counterpartyIdentifier, Name: $counterpartyName")

        // 1. Find if the counterparty is one of our own accounts
        // Exclude the current account to prevent self-linking
        val allAccounts = accountDao.getAllAccountsInternal().filter { it.id != transaction.accountId }
        
        var matchedAccount: Account? = null
        
        if (counterpartyIdentifier != null) {
            matchedAccount = findAccountByIdentifier(allAccounts, counterpartyIdentifier, transaction.platform)

            // 2. Fallback: Try name-based matching using the identifier (bank names often appear here)
            if (matchedAccount == null) {
                val normalizedIdentifier = normalizeCounterpartyName(counterpartyIdentifier)
                matchedAccount = findAccountByName(allAccounts, normalizedIdentifier)
            }
        }

        // 3. Robust Fallback: Try matching the actual payer/receiver name against account owners
        if (matchedAccount == null && counterpartyName != null) {
            matchedAccount = findAccountByName(allAccounts, counterpartyName)
        }

        // 4. Try to find the matching "leg" in the counterparty account or across all accounts
        val oppositeDirection = if (transaction.direction == "IN") "OUT" else "IN"
        val timeWindow = 60 * 60 * 1000 // 1 hour
        val txTime = transaction.transactionDate ?: transaction.timestamp
        
        var matchingLeg: Transaction? = null

        // Try by Transaction Number first (most reliable)
        if (transaction.transactionNumber != null) {
            matchingLeg = transactionDao.getTransactionByNumberExcluding(transaction.transactionNumber, transaction.id)
            if (matchingLeg != null && matchedAccount == null) {
                matchedAccount = allAccounts.find { it.id == matchingLeg?.accountId }
            }
        }

        // Search by amount and date window
        if (matchingLeg == null) {
            val possibleLegs = transactionDao.findMatchingTransferLeg(
                amount = transaction.amount,
                excludeAccountId = transaction.accountId ?: -1,
                direction = oppositeDirection,
                startTime = txTime - timeWindow,
                endTime = txTime + timeWindow,
                targetTime = txTime
            )
            
            // Prefer the matched account if we have one
            if (matchedAccount != null) {
                matchingLeg = possibleLegs.find { it.accountId == matchedAccount?.id }
            }
            
            // If still no leg and we are forcing search, take the best match from any account
            if (matchingLeg == null && (forceSearch || matchedAccount != null)) {
                matchingLeg = possibleLegs.firstOrNull()
                if (matchingLeg != null && matchedAccount == null) {
                    matchedAccount = allAccounts.find { it.id == matchingLeg?.accountId }
                }
            }
        }

        if (matchedAccount != null) {
            Log.d("AccountManager", "Inter-account transfer detected! Linked to account ${matchedAccount.id}")
            
            // 2. Link the current transaction
            transactionDao.updateTransaction(transaction.copy(
                counterpartyAccountId = matchedAccount.id,
                movementType = "InternalTransfer"
            ))
            
            // 3. Set category to "Transfer"
            val existingContext = transactionDao.getContextForTransaction(transactionId)
            if (existingContext?.assignedCategory != "Transfer") {
                val newContext = existingContext?.copy(assignedCategory = "Transfer", isAutoLabeled = true)
                    ?: TransactionContext(transactionId = transactionId, assignedCategory = "Transfer", isAutoLabeled = true)
                transactionDao.insertTransactionContext(newContext)
            }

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
        // 1. Try to match on the same platform first (Most accurate)
        val samePlatform = accounts.filter { it.platform == platform }
        findInList(samePlatform, identifier)?.let { return it }

        // 2. Try to match on ANY platform (Cross-platform transfers)
        return findInList(accounts, identifier)
    }

    private fun findInList(accounts: List<Account>, identifier: String): Account? {
        // Direct Match
        var matched = accounts.find { it.accountNumber == identifier }
        if (matched != null) return matched

        // Regex Match (Identifier as Pattern vs Existing Accounts)
        val pattern = identifier.replace("*", ".*").replace("x", ".*").replace("..*", ".*")
        val regex = try { Regex(pattern, RegexOption.IGNORE_CASE) } catch (e: Exception) { null }
        if (regex != null) {
            matched = accounts.find { regex.matches(it.accountNumber) }
            if (matched != null) return matched
        }

        // Reverse Regex Match (Existing Account as Pattern vs New Identifier)
        matched = accounts.find { existing ->
            val existingPattern = existing.accountNumber.replace("*", ".*").replace("x", ".*").replace("..*", ".*")
            val existingRegex = try { Regex(existingPattern, RegexOption.IGNORE_CASE) } catch (e: Exception) { null }
            existingRegex?.matches(identifier) == true
        }
        
        return matched
    }

    internal fun findAccountByName(accounts: List<Account>, name: String): Account? {
        return accounts.find { 
            it.name.contains(name, ignoreCase = true) || 
            it.ownerName?.contains(name, ignoreCase = true) == true ||
            name.contains(it.name, ignoreCase = true) ||
            (it.ownerName != null && name.contains(it.ownerName, ignoreCase = true))
        }
    }

    internal fun normalizeCounterpartyName(rawName: String): String {
        return rawName.lowercase()
            .replace("commercial bank of ethiopia", "cbe")
            .replace("awash international bank s c", "awash")
            .replace("awash international bank", "awash")
            .replace("awash bank", "awash")
            .replace("telebirr account", "telebirr")
            .replace("telebirr", "telebirr")
            .trim()
    }

    private suspend fun syncAccountBalance(accountId: Int, enrichedOwnerName: String? = null) {
        val account = accountDao.getAccountById(accountId) ?: return
        val latestTx = transactionDao.getLatestTransactionWithBalance(accountId)
        
        val shouldUpdateOwner = enrichedOwnerName != null && account.ownerName != enrichedOwnerName
        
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
