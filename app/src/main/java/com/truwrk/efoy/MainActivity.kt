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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.runtime.collectAsState
import com.truwrk.efoy.data.AppDatabase
import com.truwrk.efoy.data.Transaction
import com.truwrk.efoy.ui.theme.EfoyTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    var hasSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECEIVE_SMS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasSmsPermission = isGranted
    }

    val database = remember { AppDatabase.getDatabase(context) }
    val transactions by database.transactionDao().getAllTransactions()
        .collectAsState(initial = emptyList())

    // No need for BroadcastReceiver anymore as Room Flow handles updates

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp)) {
            if (!hasSmsPermission) {
                Button(onClick = { launcher.launch(Manifest.permission.RECEIVE_SMS) }) {
                    Text("Request SMS Permission")
                }
            }

            Text(
                text = "Recent Transactions",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            TransactionList(transactions)
        }
    }
}

@Composable
fun TransactionList(transactions: List<Transaction>) {
    LazyColumn {
        items(transactions) { transaction ->
            TransactionItem(transaction)
            HorizontalDivider()
        }
    }
}

@Composable
fun TransactionItem(transaction: Transaction) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = "${if (transaction.direction == "OUT") "-" else "+"}${transaction.amount} ${transaction.currency}",
            style = MaterialTheme.typography.titleLarge,
            color = if (transaction.direction == "OUT") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )
        Text(
            text = "${transaction.platform} | ${transaction.direction}",
            style = MaterialTheme.typography.bodySmall
        )
        if (transaction.serviceFee > 0) {
            Text(
                text = "Fee: ${transaction.serviceFee} ${transaction.currency}",
                style = MaterialTheme.typography.bodySmall
            )
        }
        transaction.sourceAccount?.let {
            if (it.isNotBlank()) {
                Text(
                    text = "From: $it",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        transaction.destinationAccount?.let {
            if (it.isNotBlank()) {
                Text(
                    text = "To: $it",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        transaction.reason?.let {
            if (it.isNotBlank()) {
                Text(
                    text = "Reason: $it",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        val displayDate = transaction.paymentDate ?: SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
            .format(Date(transaction.timestamp))
        Text(
            text = displayDate,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
