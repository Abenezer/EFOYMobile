package com.truwrk.efoy

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.core.content.ContextCompat
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.truwrk.efoy.data.AppDatabase
import com.truwrk.efoy.data.TransactionContext
import com.truwrk.efoy.enrichment.EnrichmentWorker
import com.truwrk.efoy.sms.SmsRepository
import com.truwrk.efoy.ui.screens.TransactionsScreen
import com.truwrk.efoy.ui.theme.EfoyTheme
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EfoyTheme {
                MainScreen()
            }
        }
    }
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val database = remember { AppDatabase.getDatabase(context) }
    val smsRepository = remember { SmsRepository(context) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var directionFilter by remember { mutableStateOf("All") }
    var providerFilter by remember { mutableStateOf("ALL") }

    var isRefreshing by remember { mutableStateOf(false) }

    // Observe transactions with Paging 3
    val pager = remember(database, directionFilter, providerFilter) {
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
                val plat = when (providerFilter) {
                    "CBE" -> "CBE"
                    "TeleBirr" -> "TELEBIRR"
                    "Awash" -> "AWASH"
                    else -> null
                }
                database.transactionDao().getFilteredTransactionsPaged(dir, plat)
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

    val onRefresh = remember(smsRepository, scope) {
        {
            scope.launch {
                isRefreshing = true
                smsRepository.syncRecentSms()
                isRefreshing = false
                transactions.refresh()
            }
            Unit
        }
    }

    val onLoadMore = remember(transactions, scope, smsRepository) {
        {
            scope.launch {
                // Find the last transaction in the paged list to get its timestamp
                val lastItem = if (transactions.itemCount > 0) transactions[transactions.itemCount - 1] else null
                val lastTimestamp = lastItem?.transaction?.timestamp
                if (lastTimestamp != null) {
                    smsRepository.loadMoreSms(beforeTimestamp = lastTimestamp)
                    // Room will automatically invalidate the PagingSource and refresh the list
                }
            }
            Unit
        }
    }

    val onSaveContext = remember(database, scope) {
        { transactionId: Int, category: String?, note: String? ->
            scope.launch {
                val existingContext = database.transactionDao().getContextForTransaction(transactionId)
                val newContext = existingContext?.copy(
                    assignedCategory = category ?: existingContext.assignedCategory,
                    textNote = note ?: existingContext.textNote
                ) ?: TransactionContext(
                    transactionId = transactionId,
                    assignedCategory = category,
                    textNote = note
                )
                database.transactionDao().insertTransactionContext(newContext)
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

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        content = { innerPadding: PaddingValues ->
            TransactionsScreen(
                modifier = Modifier
                    .padding(innerPadding)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        focusManager.clearFocus()
                    },
                hasPermissions = hasPermissions,
                transactions = transactions,
                isRefreshing = isRefreshing,
                directionFilter = directionFilter,
                onDirectionFilterChange = { directionFilter = it },
                providerFilter = providerFilter,
                onProviderFilterChange = { providerFilter = it },
                onRequestPermission = {
                    val permissions = mutableListOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    launcher.launch(permissions.toTypedArray())
                },
                onRefresh = onRefresh,
                onLoadMore = onLoadMore,
                onSaveContext = onSaveContext,
                onEnrich = onEnrich
            )
        }
    )
}
