package com.truwrk.efoy.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AccountManager(
    private val context: Context,
    private val database: AppDatabase = AppDatabase.getDatabase(context)
) {
    private val accountDao = database.accountDao()
    private val transactionDao = database.transactionDao()

    companion object {
        private val mutex = Mutex()
    }

    suspend fun matchAndLinkTransaction(transactionId: Int, ownerName: String? = null) = withContext(Dispatchers.IO) {
        mutex.withLock {
            matchAndLinkTransactionInternal(transactionId, ownerName)
        }
    }

    private suspend fun matchAndLinkTransactionInternal(transactionId: Int, ownerName: String? = null) {
        val transaction = transactionDao.getTransactionById(transactionId) ?: return
        
        val rawIdentifier = if (transaction.direction == "IN") {
            transaction.destinationAccount
        } else {
            transaction.sourceAccount
        }
        val cleanedIdentifier = rawIdentifier?.let { cleanIdentifier(it) }

        Log.d("AccountManager", "Matching transaction $transactionId [${transaction.platform}] rawId: $rawIdentifier cleanId: $cleanedIdentifier Name: $ownerName")

        val accounts = accountDao.getAccountsByPlatform(transaction.platform)
        Log.d("AccountManager", "Found ${accounts.size} existing accounts for platform ${transaction.platform}")
        var matchedAccount: Account? = null

        // --- STAGE 1: Explicit Identifier Matching (Bidirectional Regex) ---
        // Try raw identifier first, then cleaned
        val identifiersToTry = listOfNotNull(rawIdentifier, cleanedIdentifier).distinct()
        for (identifier in identifiersToTry) {
            Log.d("AccountManager", "Trying identifier match for: $identifier")
            // 1a: Direct Match
            matchedAccount = accounts.find { it.accountNumber == identifier }
            if (matchedAccount != null) {
                Log.d("AccountManager", "Direct match found: ${matchedAccount.id}")
                break
            }

            // 1a-sub: Cleaned match (compare cleaned versions of both sides)
            matchedAccount = accounts.find { cleanIdentifier(it.accountNumber) == identifier }
            if (matchedAccount != null) {
                Log.d("AccountManager", "Cleaned match found: ${matchedAccount.id}")
                break
            }

            // 1b: Regex Match (Identifier as Pattern vs Existing Accounts)
            val pattern = identifier.replace("*", ".*").replace("x", ".*").replace("..*", ".*")
            val regex = try { Regex(pattern, RegexOption.IGNORE_CASE) } catch (e: Exception) { null }
            matchedAccount = accounts.find { regex?.matches(it.accountNumber) == true }
            if (matchedAccount != null) {
                Log.d("AccountManager", "Regex match found (identifier as pattern): ${matchedAccount.id}")
                break
            }

            // 1b-sub: Cleaned regex on both sides
            matchedAccount = accounts.find { regex?.matches(cleanIdentifier(it.accountNumber)) == true }
            if (matchedAccount != null) {
                Log.d("AccountManager", "Cleaned regex match found (identifier as pattern): ${matchedAccount.id}")
                break
            }

            // 1c: Reverse Regex Match (Existing Account as Pattern vs New Identifier)
            matchedAccount = accounts.find { existing ->
                val existingPattern = cleanIdentifier(existing.accountNumber)
                    .replace("*", ".*").replace("x", ".*").replace("..*", ".*")
                val existingRegex = try { Regex(existingPattern, RegexOption.IGNORE_CASE) } catch (e: Exception) { null }
                existingRegex?.matches(identifier) == true
            }
            if (matchedAccount != null) {
                Log.d("AccountManager", "Reverse regex match found: ${matchedAccount.id}")
                break
            }
        }

        // --- STAGE 2: Name-Based Matching ---
        if (matchedAccount == null) {
            val transactionName = ownerName ?: if (transaction.direction == "IN") transaction.receiverName else transaction.payerName
            Log.d("AccountManager", "Stage 1 failed. Trying name-based match with: $transactionName")
            if (transactionName != null) {
                matchedAccount = accounts.find { 
                    it.ownerName?.equals(transactionName, ignoreCase = true) == true ||
                    it.name.equals(transactionName, ignoreCase = true) ||
                    it.ownerName?.contains(transactionName, ignoreCase = true) == true ||
                    it.name.contains(transactionName, ignoreCase = true) ||
                    (it.ownerName != null && transactionName.contains(it.ownerName, ignoreCase = true))
                }
                if (matchedAccount != null) Log.d("AccountManager", "Name-based match found: ${matchedAccount.id}")
            }
        }

        // --- STAGE 3: Implicit Platform Matching ---
        if (matchedAccount == null && accounts.size == 1) {
            matchedAccount = accounts[0]
            Log.d("AccountManager", "Implicitly linking to the only existing account for ${transaction.platform}: ${matchedAccount.accountNumber}")
        }

        // --- STAGE 3.5: Prefer the only real account when there are multiple ---
        if (matchedAccount == null && accounts.size > 1) {
            val realAccounts = accounts.filter { !it.accountNumber.startsWith("HIDDEN-") }
            if (realAccounts.size == 1) {
                matchedAccount = realAccounts[0]
                Log.d("AccountManager", "Linking to the only non-HIDDEN account for ${transaction.platform}: ${matchedAccount.accountNumber}")
            }
        }

        // --- STAGE 4: Creation or Upgrading ---
        if (matchedAccount == null) {
            val derivedOwnerName = ownerName ?: if (transaction.direction == "IN") transaction.receiverName else transaction.payerName
            val newAccount = Account(
                platform = transaction.platform,
                name = cleanedIdentifier ?: derivedOwnerName ?: "Unknown Account",
                accountNumber = cleanedIdentifier ?: rawIdentifier ?: "HIDDEN-${System.currentTimeMillis()}",
                ownerName = derivedOwnerName,
                balance = transaction.balanceAfter ?: 0.0,
                lastTransactionId = transaction.id,
                lastTransactionDate = transaction.transactionDate ?: transaction.timestamp
            )
            val id = accountDao.insertAccount(newAccount)
            matchedAccount = newAccount.copy(id = id.toInt())
            Log.d("AccountManager", "Created new account for $rawIdentifier with id $id")
        } else {
            val bestIdentifier = cleanedIdentifier ?: rawIdentifier
            val isIdentifierBetter = bestIdentifier != null && 
                                   !bestIdentifier.contains("*") && !bestIdentifier.contains("x") &&
                                   (matchedAccount.accountNumber != bestIdentifier && 
                                    (matchedAccount.accountNumber.contains("*") || matchedAccount.accountNumber.contains("x") || 
                                     matchedAccount.accountNumber.startsWith("HIDDEN-") || ownerName != null))
            
            val isNameBetter = (ownerName != null && matchedAccount.ownerName != ownerName) ||
                             (matchedAccount.name.startsWith("HIDDEN-") && bestIdentifier != null)

            if (isIdentifierBetter || isNameBetter) {
                val upgradedAccount = matchedAccount.copy(
                    accountNumber = if (isIdentifierBetter) bestIdentifier else matchedAccount.accountNumber,
                    name = if (isIdentifierBetter && (matchedAccount.name.startsWith("HIDDEN-") || matchedAccount.name == matchedAccount.accountNumber)) bestIdentifier else matchedAccount.name,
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

    suspend fun linkInternalTransfer(transactionId: Int) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val transaction = transactionDao.getTransactionById(transactionId) ?: return@withLock
            
            transactionDao.updateTransaction(transaction.copy(
                movementType = "InternalTransfer"
            ))
            
            val existingContext = transactionDao.getContextForTransaction(transactionId)
            val newContext = existingContext?.copy(assignedCategory = "Transfer", isAutoLabeled = false)
                ?: TransactionContext(transactionId = transactionId, assignedCategory = "Transfer", isAutoLabeled = false)
            transactionDao.insertTransactionContext(newContext)

            detectInterAccountTransactionInternal(transaction.id, forceSearch = true)
        }
    }

    suspend fun unlinkInternalTransfer(transactionId: Int) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val transaction = transactionDao.getTransactionById(transactionId) ?: return@withLock
            
            // 1. Unlink current transaction
            transactionDao.updateTransaction(transaction.copy(
                movementType = null,
                counterpartyAccountId = null
            ))

            // 2. Find and unlink matching leg if it exists
            val counterpartyId = transaction.counterpartyAccountId
            if (counterpartyId != null) {
                val matchingLeg = transactionDao.getTransactionById(counterpartyId)
                if (matchingLeg != null && matchingLeg.counterpartyAccountId == transaction.id) {
                    transactionDao.updateTransaction(matchingLeg.copy(
                        movementType = null,
                        counterpartyAccountId = null
                    ))
                    
                    // Also clear category for the leg if it was "Transfer"
                    val legContext = transactionDao.getContextForTransaction(matchingLeg.id)
                    if (legContext?.assignedCategory == "Transfer") {
                        transactionDao.insertTransactionContext(legContext.copy(assignedCategory = null))
                    }
                }
            }
        }
    }

    internal suspend fun detectInterAccountTransaction(transactionId: Int, forceSearch: Boolean = false) {
        detectInterAccountTransactionInternal(transactionId, forceSearch)
    }

    private suspend fun detectInterAccountTransactionInternal(transactionId: Int, forceSearch: Boolean = false) {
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

        Log.d("AccountManager", "Detecting inter-account transfer for $transactionId. ID: $counterpartyIdentifier, Name: $counterpartyName forceSearch=$forceSearch")

        val allAccounts = accountDao.getAllAccountsInternal().filter { it.id != transaction.accountId }
        
        var matchedAccount: Account? = null
        
        if (counterpartyIdentifier != null) {
            matchedAccount = findAccountByIdentifier(allAccounts, counterpartyIdentifier, transaction.platform)

            if (matchedAccount == null) {
                val normalizedIdentifier = normalizeCounterpartyName(counterpartyIdentifier)
                matchedAccount = findAccountByName(allAccounts, normalizedIdentifier)
            }
        }

        if (matchedAccount == null && counterpartyName != null) {
            matchedAccount = findAccountByName(allAccounts, counterpartyName)
        }

        // --- STAGE 2.5: Platform-based guessing (Critical for un-enriched SMS) ---
        val guessedPlatform = counterpartyIdentifier?.let { guessPlatform(it) } ?: counterpartyName?.let { guessPlatform(it) }
        if (matchedAccount == null && guessedPlatform != null) {
            val platformAccounts = allAccounts.filter { it.platform == guessedPlatform }
            if (platformAccounts.size == 1) {
                matchedAccount = platformAccounts[0]
                Log.d("AccountManager", "Guessed platform $guessedPlatform from $counterpartyIdentifier/$counterpartyName. Potential match: ${matchedAccount.id}")
            }
        }

        if (matchedAccount == null && transaction.transactionType?.contains("Transfer", ignoreCase = true) == true && !forceSearch) {
            Log.d("AccountManager", "Skipping auto-detect for $transactionId: transfer template but no counterparty matched; only forceSearch can activate")
            return
        }

        val oppositeDirection = if (transaction.direction == "IN") "OUT" else "IN"
        val baseWindow = 60 * 60 * 1000L // 1 hour
        val wideWindow = 3 * 60 * 60 * 1000L // 3 hours
        val txTime = transaction.transactionDate ?: transaction.timestamp
        
        var matchingLeg: Transaction? = null

        if (transaction.transactionNumber != null) {
            matchingLeg = transactionDao.getTransactionByNumberExcluding(transaction.transactionNumber, transaction.id)
            if (matchingLeg != null && matchedAccount == null) {
                matchedAccount = allAccounts.find { it.id == matchingLeg?.accountId }
            }
        }

        if (matchingLeg == null) {
            val possibleLegsClose = transactionDao.findMatchingTransferLeg(
                amount = transaction.amount,
                excludeAccountId = transaction.accountId ?: -1,
                direction = oppositeDirection,
                startTime = txTime - baseWindow,
                endTime = txTime + baseWindow,
                targetTime = txTime
            )
            Log.d("AccountManager", "Searching legs for $transactionId in close window. Found ${possibleLegsClose.size} potential legs.")
            
            if (matchedAccount != null) {
                matchingLeg = possibleLegsClose.find { it.accountId == matchedAccount?.id }
                if (matchingLeg != null) Log.d("AccountManager", "Matched leg ${matchingLeg?.id} for targeted account ${matchedAccount?.id} in close window")
            }

            // If we have a guessed platform, strongly prefer legs from that platform
            if (matchingLeg == null && guessedPlatform != null) {
                matchingLeg = possibleLegsClose.find { leg -> 
                    allAccounts.find { it.id == leg.accountId }?.platform == guessedPlatform 
                }
                if (matchingLeg != null) {
                    Log.d("AccountManager", "Matched leg ${matchingLeg?.id} for guessed platform $guessedPlatform in close window")
                    if (matchedAccount == null) {
                        matchedAccount = allAccounts.find { it.id == matchingLeg?.accountId }
                    }
                }
            }

            if (matchingLeg == null && forceSearch) {
                matchingLeg = possibleLegsClose.firstOrNull { it.accountId != null && it.accountId != transaction.accountId }
            }
            
            if (matchingLeg == null && forceSearch) {
                matchingLeg = possibleLegsClose.firstOrNull()
            }

            if (matchingLeg == null && (forceSearch || matchedAccount != null || guessedPlatform != null)) {
                val possibleLegsWide = transactionDao.findMatchingTransferLeg(
                    amount = transaction.amount,
                    excludeAccountId = transaction.accountId ?: -1,
                    direction = oppositeDirection,
                    startTime = txTime - wideWindow,
                    endTime = txTime + wideWindow,
                    targetTime = txTime
                )
                
                if (matchedAccount != null) {
                    matchingLeg = possibleLegsWide.find { it.accountId == matchedAccount?.id }
                }
                
                if (matchingLeg == null && guessedPlatform != null) {
                    matchingLeg = possibleLegsWide.find { leg -> 
                        allAccounts.find { it.id == leg.accountId }?.platform == guessedPlatform 
                    }
                    if (matchingLeg != null && matchedAccount == null) {
                        matchedAccount = allAccounts.find { it.id == matchingLeg?.accountId }
                    }
                }

                if (matchingLeg == null && forceSearch) {
                    matchingLeg = possibleLegsWide.firstOrNull { it.accountId != null && it.accountId != transaction.accountId }
                }
                if (matchingLeg == null && forceSearch) {
                    matchingLeg = possibleLegsWide.firstOrNull()
                }
            }

            if (matchingLeg != null && matchedAccount == null) {
                matchedAccount = allAccounts.find { it.id == matchingLeg?.accountId }
            }
        }

        if (matchingLeg != null && transaction.accountId == null && matchingLeg.accountId != null) {
            val findAccountForCurrent = accountDao.getAccountById(matchingLeg.accountId!!)
            if (findAccountForCurrent != null && allAccounts.contains(findAccountForCurrent)) {
                matchedAccount = findAccountForCurrent
            }
        }

        if (matchedAccount != null) {
            Log.d("AccountManager", "Inter-account transfer detected! Linked to account ${matchedAccount.id}")
            
            transactionDao.updateTransaction(transaction.copy(
                counterpartyAccountId = matchedAccount.id,
                movementType = "InternalTransfer"
            ))
            
            val existingContext = transactionDao.getContextForTransaction(transactionId)
            if (existingContext?.assignedCategory != "Transfer") {
                val newContext = existingContext?.copy(assignedCategory = "Transfer", isAutoLabeled = true)
                    ?: TransactionContext(transactionId = transactionId, assignedCategory = "Transfer", isAutoLabeled = true)
                transactionDao.insertTransactionContext(newContext)
            }

            if (matchingLeg != null) {
                Log.d("AccountManager", "Found matching leg for inter-account transfer: ${matchingLeg.id}")
                
                transactionDao.updateTransaction(matchingLeg.copy(
                    counterpartyAccountId = transaction.accountId,
                    movementType = "InternalTransfer"
                ))
                
                val legContext = transactionDao.getContextForTransaction(matchingLeg.id)
                val newLegContext = legContext?.copy(assignedCategory = "Transfer", isAutoLabeled = true)
                    ?: TransactionContext(transactionId = matchingLeg.id, assignedCategory = "Transfer", isAutoLabeled = true)
                transactionDao.insertTransactionContext(newLegContext)
            }
        } else if (matchingLeg != null && forceSearch) {
            Log.d("AccountManager", "Found matching leg ${matchingLeg.id} but counterparty account could not be resolved for $transactionId")
        }
    }

    suspend fun reassessPlatformTransactions(platform: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val threeMonthsMs = 90L * 24 * 60 * 60 * 1000
            val now = System.currentTimeMillis()
            val cutoffTime = now - threeMonthsMs

            Log.d("AccountManager", "Reassessing platform $platform from ${java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(cutoffTime))} to now")

            // 1. Update account linking: Find transactions that haven't been associated with an account yet
            val unlinkedTxs = transactionDao.getUnlinkedTransactionsByPlatformAndDateRange(platform, cutoffTime, now)
            Log.d("AccountManager", "Found ${unlinkedTxs.size} unlinked transactions for $platform")

            for (tx in unlinkedTxs) {
                Log.d("AccountManager", "Processing unlinked tx: id=${tx.id}, amount=${tx.amount}, date=${tx.transactionDate ?: tx.timestamp}")
                matchAndLinkTransactionInternal(tx.id)
            }

            // 2. Update internal transfers: Re-detect matches for transactions that don't have a counterparty linked
            val allPlatformTxs = transactionDao.getTransactionsByPlatformAndDateRange(platform, cutoffTime, now)
            val potentiallyMissingTransfers = allPlatformTxs.filter { it.counterpartyAccountId == null }
            
            Log.d("AccountManager", "Re-detecting transfers among ${potentiallyMissingTransfers.size} transactions for $platform")

            for (tx in potentiallyMissingTransfers) {
                Log.d("AccountManager", "Processing potential transfer: id=${tx.id}, amount=${tx.amount}, type=${tx.transactionType}")
                detectInterAccountTransactionInternal(tx.id, forceSearch = true)
            }

            // 3. Update account balances based on the latest transaction data for this platform
            val platformAccounts = accountDao.getAccountsByPlatform(platform)
            for (account in platformAccounts) {
                syncAccountBalance(account.id)
            }

            Log.d("AccountManager", "Reassessment complete for $platform")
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

    private fun guessPlatform(input: String): String? {
        val normalized = input.lowercase()
        return when {
            normalized.contains("cbe") || normalized.contains("commercial bank") -> "CBE"
            normalized.contains("telebirr") -> "TELEBIRR"
            normalized.contains("awash") -> "AWASH"
            normalized.contains("abyssinia") || normalized.contains("boa") -> "BOA"
            normalized.contains("berhan") -> "BERHAN"
            normalized.contains("ahadu") -> "AHADU"
            else -> null
        }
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

    internal fun cleanIdentifier(identifier: String): String {
        return identifier
            .replace(Regex("""\s*[-–]\s*.*$"""), "")    // strip " - Name" suffix
            .replace(Regex("""\s*\(.*?\)\s*$"""), "")   // strip trailing "(Name)"
            .replace("/BANK", "")
            .replace("/ACC", "")
            .replace("\\b", "")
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
