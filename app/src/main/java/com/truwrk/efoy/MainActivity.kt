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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.core.content.ContextCompat
import com.truwrk.efoy.data.AppDatabase
import com.truwrk.efoy.data.TransactionContext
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
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    // Observe transactions with a remembered flow for stability
    val transactions by remember(database) {
        database.transactionDao().getAllTransactionsWithContext()
            .onEach { Log.d("MainActivity", "Flow emitted ${it.size} transactions") }
    }.collectAsState(initial = emptyList())

    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECEIVE_SMS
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

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                focusManager.clearFocus()
            },
        content = { innerPadding: PaddingValues ->
            TransactionsScreen(
                modifier = Modifier.padding(innerPadding),
                hasPermissions = hasPermissions,
                transactions = transactions,
                onRequestPermission = {
                    val permissions = mutableListOf(Manifest.permission.RECEIVE_SMS)
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    launcher.launch(permissions.toTypedArray())
                },
                onSaveContext = { transactionId: Int, category: String?, note: String? ->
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
                }
            )
        }
    )
}
