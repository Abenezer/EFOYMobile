package com.truwrk.efoy

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.truwrk.efoy.data.AccountManager
import com.truwrk.efoy.data.AppDatabase
import com.truwrk.efoy.data.Transaction
import com.truwrk.efoy.data.TransactionContext
import com.truwrk.efoy.data.TransactionWithContext
import com.truwrk.efoy.enrichment.CbeScraper
import com.truwrk.efoy.enrichment.EnrichmentDetector
import com.truwrk.efoy.enrichment.EnrichmentWorker
import com.truwrk.efoy.sms.SmsRepository
import com.truwrk.efoy.sms.SmsTemplateRepository
import com.truwrk.efoy.ui.components.AddReceiptUrlDialog
import com.truwrk.efoy.ui.components.ManualTransactionBottomSheet
import com.truwrk.efoy.ui.screens.OnboardingScreen
import com.truwrk.efoy.ui.screens.ReportScreen
import com.truwrk.efoy.ui.screens.TransactionSummary
import com.truwrk.efoy.ui.screens.TransactionsScreen
import com.truwrk.efoy.ui.screens.WalletScreen
import com.truwrk.efoy.ui.theme.BottomBarDark
import com.truwrk.efoy.ui.theme.BottomBarLight
import com.truwrk.efoy.ui.theme.EfoyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var sharedUrl = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        enableEdgeToEdge()
        setContent {
            EfoyTheme {
                MainScreen(sharedUrl = sharedUrl.value, onSharedUrlConsumed = { sharedUrl.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedText ->
                sharedUrl.value = extractUrl(sharedText)
            }
        }
    }

    private fun extractUrl(text: String): String? {
        val urlRegex = """(https?://[^\s]+)""".toRegex()
        return urlRegex.find(text)?.value
    }
}

@Composable
fun MainScreen(sharedUrl: String? = null, onSharedUrlConsumed: () -> Unit = {}) {
    val context = LocalContext.current
    val database = remember { AppDatabase.getDatabase(context) }
    val smsRepository = remember { SmsRepository(context) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var selectedTab by remember { mutableIntStateOf(0) }
    val accounts by database.accountDao().getAllAccounts().collectAsState(initial = emptyList())
    var isBalanceVisible by remember { mutableStateOf(false) }
    val totalBalance = remember(accounts) { accounts.sumOf { it.balance } }

    var directionFilter by remember { mutableStateOf("All") }
    var accountFilter by remember { mutableStateOf("ALL") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }

    var showFabMenu by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var showManualSheet by remember { mutableStateOf(false) }
    var initialUrl by remember { mutableStateOf("") }

    LaunchedEffect(sharedUrl) {
        if (sharedUrl != null) {
            initialUrl = sharedUrl
            selectedTab = 1
            showUrlDialog = true
            onSharedUrlConsumed()
        }
    }

    var isRefreshing by remember { mutableStateOf(false) }

    var showReport by remember { mutableStateOf(false) }
    var reportTransactions by remember { mutableStateOf<List<TransactionWithContext>>(emptyList()) }

    var searchQuery by remember { mutableStateOf("") }

    var dateFrom by remember { mutableStateOf<Long?>(null) }
    var dateTo by remember { mutableStateOf<Long?>(null) }

    var selectedTransactionIds by remember { mutableStateOf<Set<Int>>(emptySet()) }

    val activeAccountId = remember(accounts, accountFilter) {
        if (accountFilter == "ALL") null else accounts.find { it.name == accountFilter }?.id
    }

    val allTransactions by database.transactionDao().getAllTransactionsWithContext()
        .collectAsState(initial = emptyList())
    
    val allTags by database.transactionDao().getAllTags().collectAsState(initial = emptyList())

    val searchFilteredTransactions = remember(allTransactions, searchQuery, dateFrom, dateTo, selectedCategory, selectedTags) {
        if (searchQuery.isBlank() && dateFrom == null && dateTo == null && selectedTags.isEmpty()) emptyList()
        else allTransactions.filter { tx ->
            val matchesSearch = searchQuery.isBlank() || run {
                val q = searchQuery.trim().lowercase()
                tx.transaction.reason?.lowercase()?.contains(q) == true ||
                tx.context?.textNote?.lowercase()?.contains(q) == true ||
                tx.transaction.receiverName?.lowercase()?.contains(q) == true ||
                tx.transaction.payerName?.lowercase()?.contains(q) == true ||
                tx.tags.any { it.name.lowercase().contains(q) } ||
                tx.transaction.amount.toString().contains(q)
            }
            val matchesDate = run {
                val txDate = tx.transaction.transactionDate ?: tx.transaction.timestamp
                val from = dateFrom
                val to = dateTo
                if (from == null && to == null) true
                else if (from != null && to != null) txDate in from..to
                else if (from != null) txDate >= from
                else txDate <= to!!
            }
            val matchesCategory = selectedCategory == null || tx.context?.assignedCategory == selectedCategory
            val matchesTags = selectedTags.isEmpty() || tx.tags.any { it.name in selectedTags }
            matchesSearch && matchesDate && matchesCategory && matchesTags
        }
    }

    val transactionSummary = remember(allTransactions, selectedTransactionIds, directionFilter, accountFilter, selectedCategory, selectedTags, searchQuery, dateFrom, dateTo, accounts, activeAccountId) {
        val isSelectionActive = selectedTransactionIds.isNotEmpty()
        
        val sourceList = if (isSelectionActive) {
            allTransactions.filter { it.transaction.id in selectedTransactionIds }
        } else {
            val isFilterActive = searchQuery.isNotBlank() || 
                                dateFrom != null || 
                                dateTo != null || 
                                selectedCategory != null || 
                                selectedTags.isNotEmpty() ||
                                directionFilter != "All" ||
                                accountFilter != "ALL"
            
            if (isFilterActive) {
                allTransactions.filter { tx ->
                    val matchesSearch = searchQuery.isBlank() || run {
                        val q = searchQuery.trim().lowercase()
                        tx.transaction.reason?.lowercase()?.contains(q) == true ||
                        tx.context?.textNote?.lowercase()?.contains(q) == true ||
                        tx.transaction.receiverName?.lowercase()?.contains(q) == true ||
                        tx.transaction.payerName?.lowercase()?.contains(q) == true ||
                        tx.tags.any { it.name.lowercase().contains(q) } ||
                        tx.transaction.amount.toString().contains(q)
                    }
                    val matchesDate = run {
                        val txDate = tx.transaction.transactionDate ?: tx.transaction.timestamp
                        if (dateFrom == null && dateTo == null) true
                        else if (dateFrom != null && dateTo != null) txDate in dateFrom!!..dateTo!!
                        else if (dateFrom != null) txDate >= dateFrom!!
                        else txDate <= dateTo!!
                    }
                    val matchesCategory = selectedCategory == null || tx.context?.assignedCategory == selectedCategory
                    val matchesTags = selectedTags.isEmpty() || tx.tags.any { it.name in selectedTags }
                    
                    val matchesDirection = when(directionFilter) {
                        "In" -> tx.transaction.direction == "IN" && tx.transaction.movementType != "InternalTransfer"
                        "Out" -> tx.transaction.direction == "OUT" && tx.transaction.movementType != "InternalTransfer"
                        "Transfer" -> tx.transaction.movementType == "InternalTransfer"
                        else -> true
                    }
                    
                    val matchesAccount = activeAccountId == null || tx.transaction.accountId == activeAccountId
                    
                    matchesSearch && matchesDate && matchesCategory && matchesTags && matchesDirection && matchesAccount
                }
            } else {
                emptyList()
            }
        }

        if (sourceList.isEmpty()) {
            TransactionSummary()
        } else {
            val totalIn = sourceList.filter { it.transaction.direction == "IN" }.sumOf { it.transaction.amount }
            val totalOut = sourceList.filter { it.transaction.direction == "OUT" }.sumOf { it.transaction.amount }
            TransactionSummary(
                totalIn = totalIn,
                totalOut = totalOut,
                balance = totalIn - totalOut,
                count = sourceList.size,
                selectedCount = selectedTransactionIds.size
            )
        }
    }

    // Observe transactions with Paging 3
    val pager = remember(database, directionFilter, accountFilter, selectedCategory, selectedTags, dateFrom, dateTo) {
        Pager(
            config = PagingConfig(
                pageSize = 20,
                enablePlaceholders = false,
                prefetchDistance = 5
            ),
            pagingSourceFactory = {
                val dir = when (directionFilter) {
                    "In" -> "IN"
                    "Out" -> "OUT"
                    else -> null
                }
                val movement = if (directionFilter == "Transfer") "InternalTransfer" else null
                val excludeInternal = directionFilter == "In" || directionFilter == "Out"
                
                val accId = activeAccountId
                val tagList = if (selectedTags.isEmpty()) null else selectedTags.toList()
                database.transactionDao().getFilteredTransactionsPagedFull(
                    direction = dir,
                    accountId = accId,
                    category = selectedCategory,
                    movType = movement,
                    excludeInternalTransfers = excludeInternal,
                    tagNames = tagList,
                    hasTagFilter = !tagList.isNullOrEmpty(),
                    dateFrom = dateFrom,
                    dateTo = dateTo?.let { it + 86400000 }
                )
            }
        )
    }

    val transactions = pager.flow.collectAsLazyPagingItems()

    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECEIVE_SMS
            ) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_SMS
            ) == PackageManager.PERMISSION_GRANTED &&
            (if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true)
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasPermissions = permissions.values.all { it }
    }

    val onRefresh = remember(smsRepository, scope, dateFrom, dateTo) {
        {
            scope.launch {
                isRefreshing = true
                if (dateFrom != null || dateTo != null) {
                    smsRepository.syncSmsInRange(
                        fromTimestamp = dateFrom ?: 0L,
                        toTimestamp = dateTo ?: System.currentTimeMillis()
                    )
                } else {
                    smsRepository.syncRecentSms()
                }
                isRefreshing = false
                transactions.refresh()
            }
            Unit
        }
    }

    val onLoadMore = remember(transactions, scope, smsRepository, dateFrom, dateTo) {
        {
            scope.launch {
                // Find the last transaction in the paged list to get its timestamp
                val lastItem = if (transactions.itemCount > 0) transactions[transactions.itemCount - 1] else null
                val lastTimestamp = lastItem?.transaction?.timestamp
                if (lastTimestamp != null) {
                    smsRepository.loadMoreSms(beforeTimestamp = lastTimestamp, afterTimestamp = dateFrom)
                }
            }
            Unit
        }
    }

    val onLoadNewer = remember(transactions, scope, smsRepository, dateTo) {
        {
            scope.launch {
                // Find the first transaction in the paged list to get its timestamp
                val firstItem = if (transactions.itemCount > 0) transactions[0] else null
                val firstTimestamp = firstItem?.transaction?.timestamp
                if (firstTimestamp != null) {
                    smsRepository.loadNewerSms(
                        afterTimestamp = firstTimestamp,
                        beforeTimestamp = dateTo?.let { it + 86400000 }
                    )
                }
            }
            Unit
        }
    }

    val onSaveContext = remember(database, scope, context) {
        { transactionId: Int, category: String?, note: String? ->
            scope.launch {
                val existingContext = database.transactionDao().getContextForTransaction(transactionId)
                val transaction = database.transactionDao().getTransactionById(transactionId)
                
                val newContext = existingContext?.copy(
                    assignedCategory = category ?: existingContext.assignedCategory,
                    textNote = note ?: existingContext.textNote
                ) ?: TransactionContext(
                    transactionId = transactionId,
                    assignedCategory = category,
                    textNote = note
                )
                database.transactionDao().insertTransactionContext(newContext)

                // Trigger robust internal transfer linking if category is set to Transfer
                if (category == "Transfer") {
                    AccountManager(context, database).linkInternalTransfer(transactionId)
                } else if (category != null && transaction?.movementType == "InternalTransfer") {
                    // If category is changed from Transfer to something else, unlink it
                    AccountManager(context, database).unlinkInternalTransfer(transactionId)
                }
            }
            Unit
        }
    }

    val onUpdateTags = remember(database, scope) {
        { transactionId: Int, tags: List<String> ->
            scope.launch {
                database.transactionDao().updateTransactionTags(transactionId, tags)
            }
            Unit
        }
    }

    val onEnrich = remember(context) {
        { transactionId: Int ->
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val enrichmentWork = OneTimeWorkRequestBuilder<EnrichmentWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf("transaction_id" to transactionId))
                .build()

            WorkManager.getInstance(context).enqueue(enrichmentWork)
            Log.d("MainActivity", "Enqueued manual enrichment for transaction $transactionId")
            Unit
        }
    }

    val onSyncTemplates = remember(context, scope) {
        {
            scope.launch {
                val result = SmsTemplateRepository(context).syncTemplates()
                withContext(Dispatchers.Main) {
                    when (result) {
                        SmsTemplateRepository.SyncResult.UPDATED -> {
                            Toast.makeText(context, "Templates updated successfully", Toast.LENGTH_SHORT).show()
                        }
                        SmsTemplateRepository.SyncResult.UP_TO_DATE -> {
                            Toast.makeText(context, "Templates are already up to date", Toast.LENGTH_SHORT).show()
                        }
                        SmsTemplateRepository.SyncResult.FAILED -> {
                            Toast.makeText(context, "Failed to sync templates", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            Unit
        }
    }

    val onViewReport = remember(
        allTransactions, searchQuery, dateFrom, dateTo,
        directionFilter, accountFilter, selectedCategory, selectedTags,
        selectedTransactionIds,
        database, context, scope
    ) {
        {
            scope.launch(Dispatchers.IO) {
                val transactionsToReport = if (selectedTransactionIds.isNotEmpty()) {
                    allTransactions.filter { it.transaction.id in selectedTransactionIds }
                } else {
                    val accId = if (accountFilter == "ALL") {
                        null
                    } else {
                        database.accountDao().getAccountByName(accountFilter)?.id
                    }

                    val dir = when (directionFilter) {
                        "In" -> "IN"
                        "Out" -> "OUT"
                        else -> null
                    }
                    val movement = if (directionFilter == "Transfer") "InternalTransfer" else null
                    val excludeInternal = directionFilter == "In" || directionFilter == "Out"

                    allTransactions.filter { tx ->
                        val matchesSearch = searchQuery.isBlank() || run {
                            val q = searchQuery.trim().lowercase()
                            tx.transaction.reason?.lowercase()?.contains(q) == true ||
                            tx.context?.textNote?.lowercase()?.contains(q) == true ||
                            tx.transaction.receiverName?.lowercase()?.contains(q) == true ||
                            tx.transaction.payerName?.lowercase()?.contains(q) == true ||
                            tx.tags.any { it.name.lowercase().contains(q) } ||
                            tx.transaction.amount.toString().contains(q)
                        }

                        val matchesDate = run {
                            val txDate = tx.transaction.transactionDate ?: tx.transaction.timestamp
                            val from = dateFrom
                            val to = dateTo
                            if (from == null && to == null) true
                            else if (from != null && to != null) txDate in from..to
                            else if (from != null) txDate >= from
                            else txDate <= to!!
                        }

                        val matchesCategory = selectedCategory == null || tx.context?.assignedCategory == selectedCategory
                        val matchesTags = selectedTags.isEmpty() || tx.tags.any { it.name in selectedTags }
                        val matchesDirection = dir == null || tx.transaction.direction == dir
                        val matchesMovement = movement == null || tx.transaction.movementType == movement
                        val matchesExcludeInternal = !excludeInternal || tx.transaction.movementType != "InternalTransfer"
                        val matchesAccount = accId == null || tx.transaction.accountId == accId

                        matchesSearch && matchesDate && matchesCategory && matchesTags &&
                        matchesDirection && matchesMovement && matchesExcludeInternal && matchesAccount
                    }
                }

                if (transactionsToReport.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "No transactions for report", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    reportTransactions = transactionsToReport
                    showReport = true
                }
            }
            Unit
        }
    }

    val onExport = remember(
        allTransactions, searchQuery, dateFrom, dateTo,
        directionFilter, accountFilter, selectedCategory, selectedTags,
        selectedTransactionIds,
        database, context, scope
    ) {
        {
            scope.launch(Dispatchers.IO) {
                val transactionsToExport = if (selectedTransactionIds.isNotEmpty()) {
                    allTransactions.filter { it.transaction.id in selectedTransactionIds }
                } else {
                    // 1. Get account ID if needed
                    val accId = if (accountFilter == "ALL") {
                        null
                    } else {
                        database.accountDao().getAccountByName(accountFilter)?.id
                    }

                    val dir = when (directionFilter) {
                        "In" -> "IN"
                        "Out" -> "OUT"
                        else -> null
                    }
                    val movement = if (directionFilter == "Transfer") "InternalTransfer" else null
                    val excludeInternal = directionFilter == "In" || directionFilter == "Out"

                    // 2. Filter allTransactions
                    allTransactions.filter { tx ->
                        // Search Filter
                        val matchesSearch = searchQuery.isBlank() || run {
                            val q = searchQuery.trim().lowercase()
                            tx.transaction.reason?.lowercase()?.contains(q) == true ||
                            tx.context?.textNote?.lowercase()?.contains(q) == true ||
                            tx.transaction.receiverName?.lowercase()?.contains(q) == true ||
                            tx.transaction.payerName?.lowercase()?.contains(q) == true ||
                            tx.tags.any { it.name.lowercase().contains(q) } ||
                            tx.transaction.amount.toString().contains(q)
                        }

                        // Date Filter
                        val matchesDate = run {
                            val txDate = tx.transaction.transactionDate ?: tx.transaction.timestamp
                            val from = dateFrom
                            val to = dateTo
                            if (from == null && to == null) true
                            else if (from != null && to != null) txDate in from..to
                            else if (from != null) txDate >= from
                            else txDate <= to!!
                        }

                        // Category Filter
                        val matchesCategory = selectedCategory == null || tx.context?.assignedCategory == selectedCategory

                        // Tag Filter
                        val matchesTags = selectedTags.isEmpty() || tx.tags.any { it.name in selectedTags }

                        // Direction & Movement Filter
                        val matchesDirection = dir == null || tx.transaction.direction == dir
                        val matchesMovement = movement == null || tx.transaction.movementType == movement
                        val matchesExcludeInternal = !excludeInternal || tx.transaction.movementType != "InternalTransfer"

                        // Account Filter
                        val matchesAccount = accId == null || tx.transaction.accountId == accId

                        matchesSearch && matchesDate && matchesCategory && matchesTags &&
                        matchesDirection && matchesMovement && matchesExcludeInternal && matchesAccount
                    }
                }

                if (transactionsToExport.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "No transactions to export", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                // 3. Generate CSV
                val csvData = com.truwrk.efoy.util.CsvExporter.generateCsv(transactionsToExport)

                // 4. Save to Cache
                val fileName = "Efoy_Export_${System.currentTimeMillis()}.csv"
                val file = java.io.File(context.cacheDir, fileName)
                try {
                    file.writeText(csvData)

                    // 5. Share
                    val contentUri = androidx.core.content.FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )

                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, contentUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }

                    withContext(Dispatchers.Main) {
                        context.startActivity(Intent.createChooser(shareIntent, "Export Transactions"))
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            Unit
        }
    }

    if (!hasPermissions) {
        OnboardingScreen(
            onRequestPermission = {
                val permissions = mutableListOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                launcher.launch(permissions.toTypedArray())
            }
        )
    } else if (showReport) {
        ReportScreen(
            transactions = reportTransactions,
            onBack = { showReport = false }
        )
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            bottomBar = {
                val isDark = isSystemInDarkTheme()
                val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

                NavigationBar(
                    modifier = Modifier
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.background)
                        .padding(top = 1.dp),
                    containerColor = if (isDark) BottomBarDark else BottomBarLight,
                    tonalElevation = 0.dp,
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = {
                            Icon(
                                Icons.Default.AccountBalanceWallet,
                                contentDescription = "Wallet"
                            )
                        },
                        label = { Text("Wallet") },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = {
                            Icon(
                                Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = "Transactions"
                            )
                        },
                        label = { Text("Transactions") },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    )
                }
            },
            floatingActionButton = {
                if (selectedTab == 1) {
                    Column(horizontalAlignment = Alignment.End) {
                        if (showFabMenu) {
                            SmallFloatingActionButton(
                                onClick = {
                                    showFabMenu = false
                                    showUrlDialog = true
                                },
                                modifier = Modifier.padding(bottom = 8.dp),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ) {
                                Icon(Icons.Default.Link, contentDescription = "From Receipt")
                            }
                            SmallFloatingActionButton(
                                onClick = {
                                    showFabMenu = false
                                    showManualSheet = true
                                },
                                modifier = Modifier.padding(bottom = 8.dp),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Manual")
                            }
                        }
                        FloatingActionButton(
                            onClick = { showFabMenu = !showFabMenu },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Icon(if (showFabMenu) Icons.Default.Close else Icons.Default.Add, contentDescription = "Add")
                        }
                    }
                }
            },
            content = { innerPadding: PaddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            focusManager.clearFocus()
                        }
                ) {
                    if (selectedTab == 0) {
                        WalletScreen(
                            accounts = accounts,
                            totalBalance = totalBalance,
                            isBalanceVisible = isBalanceVisible,
                            onToggleBalanceVisibility = { isBalanceVisible = !isBalanceVisible },
                            onUpdateAccount = { updated ->
                                scope.launch { database.accountDao().updateAccount(updated) }
                            },
                            onRefreshAccount = { account ->
                                scope.launch {
                                    AccountManager(context, database).reassessPlatformTransactions(account.platform)
                                }
                            }
                        )
                    } else {
                        TransactionsScreen(
                            transactions = transactions,
                            isRefreshing = isRefreshing,
                            accounts = accounts,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            searchResults = searchFilteredTransactions,
                            dateFrom = dateFrom,
                            dateTo = dateTo,
                            onDateFromChange = { dateFrom = it },
                            onDateToChange = { dateTo = it },
                            directionFilter = directionFilter,
                            onDirectionFilterChange = { directionFilter = it },
                            accountFilter = accountFilter,
                            onAccountFilterChange = { accountFilter = it },
                            selectedCategory = selectedCategory,
                            onCategoryFilterChange = { selectedCategory = it },
                            selectedTags = selectedTags,
                            onTagsFilterChange = { selectedTags = it },
                            onRefresh = onRefresh,
                            onLoadMore = onLoadMore,
                            onLoadNewer = onLoadNewer,
                            onSaveContext = onSaveContext,
                            onUpdateTags = onUpdateTags,
                            allTags = allTags,
                            onEnrich = onEnrich,
                            onSyncTemplates = onSyncTemplates,
                            onExport = onExport,
                            onViewReport = onViewReport,
                            selectedTransactionIds = selectedTransactionIds,
                            onToggleSelection = { id ->
                                selectedTransactionIds = if (selectedTransactionIds.contains(id)) {
                                    selectedTransactionIds - id
                                } else {
                                    selectedTransactionIds + id
                                }
                            },
                            onClearSelection = { selectedTransactionIds = emptySet() },
                            summary = transactionSummary
                        )
                    }
                }

                if (showUrlDialog) {
                    AddReceiptUrlDialog(
                        initialUrl = initialUrl,
                        onDismiss = { 
                            showUrlDialog = false
                            initialUrl = ""
                        },
                        onConfirm = { url ->
                            showUrlDialog = false
                            initialUrl = ""
                            val platform = EnrichmentDetector.detectPlatform(url)
                            if (platform != null) {
                                scope.launch {
                                    val transaction = Transaction(
                                        amount = 0.0,
                                        direction = "OUT",
                                        platform = platform,
                                        receiptUrl = url,
                                        rawMessage = "Imported from URL: $url",
                                        timestamp = System.currentTimeMillis()
                                    )
                                    val id = database.transactionDao().insertTransaction(transaction).toInt()
                                    val enrichmentWork = OneTimeWorkRequestBuilder<EnrichmentWorker>()
                                        .setInputData(workDataOf("transaction_id" to id))
                                        .build()
                                    WorkManager.getInstance(context).enqueue(enrichmentWork)
                                    Toast.makeText(context, "Adding transaction and fetching details...", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "Unsupported platform URL", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                if (showManualSheet) {
                    ManualTransactionBottomSheet(
                        accounts = accounts,
                        onDismiss = { showManualSheet = false },
                        onSave = { transaction ->
                            showManualSheet = false
                            scope.launch {
                                database.transactionDao().insertTransaction(transaction)
                                Toast.makeText(context, "Transaction saved manually", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        )
    }
}
