package com.truwrk.efoy

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.truwrk.efoy.data.AppDatabase
import com.truwrk.efoy.data.TransactionContext
import com.truwrk.efoy.data.TransactionWithContext
import com.truwrk.efoy.ui.theme.EfoyTheme
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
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
            MainContent(
                innerPadding = innerPadding,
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

@Composable
fun MainContent(
    innerPadding: PaddingValues,
    hasPermissions: Boolean,
    transactions: List<TransactionWithContext>,
    onRequestPermission: () -> Unit,
    onSaveContext: (Int, String?, String?) -> Unit
) {
    Column(modifier = Modifier.padding(innerPadding).padding(16.dp)) {
        if (!hasPermissions) {
            Button(onClick = onRequestPermission) {
                Text("Request Permissions")
            }
        }

        Text(
            text = "Recent Transactions",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        TransactionList(
            transactions = transactions,
            onSaveContext = onSaveContext
        )
    }
}

@Composable
fun TransactionList(
    transactions: List<TransactionWithContext>,
    onSaveContext: (Int, String?, String?) -> Unit
) {
    LazyColumn {
        items(items = transactions, key = { it.transaction.id }) { item ->
            TransactionItem(item, onSaveContext)
            HorizontalDivider()
        }
    }
}

@Composable
fun TransactionItem(
    item: TransactionWithContext,
    onSaveContext: (Int, String?, String?) -> Unit
) {
    val transaction = item.transaction
    val context = item.context

    var isEditingNote by remember { mutableStateOf(false) }
    var noteText by remember(context?.textNote) { mutableStateOf(context?.textNote ?: "") }
    var hadFocus by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${if (transaction.direction == "OUT") "-" else "+"}${transaction.amount} ${transaction.currency}",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (transaction.direction == "OUT") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${transaction.platform} | ${transaction.direction}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            
            val displayDate = transaction.paymentDate ?: SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                .format(Date(transaction.timestamp))
            Text(
                text = displayDate,
                style = MaterialTheme.typography.labelSmall
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        val partyName = if (transaction.direction == "OUT") {
            transaction.scrapedMerchantName ?: transaction.receiverName
        } else {
            transaction.payerName
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (!partyName.isNullOrBlank()) {
                    Text(
                        text = partyName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!transaction.reason.isNullOrBlank()) {
                    Text(
                        text = transaction.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (!transaction.receiptUrl.isNullOrBlank()) {
                val currentContext = LocalContext.current
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(transaction.receiptUrl))
                        currentContext.startActivity(intent)
                    },
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text("Receipt", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Category Selection
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val categories = if (transaction.direction == "OUT") {
                listOf("🍔 Food", "🚖 Transport", "🛒 Shopping", "💸 Transfer", "📦 Other")
            } else {
                listOf("💰 Income", "💸 Transfer", "📦 Other")
            }
            categories.forEach { category ->
                SuggestionChip(
                    onClick = { onSaveContext(transaction.id, category, null) },
                    label = { Text(category, style = MaterialTheme.typography.labelSmall) },
                    border = if (context?.assignedCategory == category) {
                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        null
                    }
                )
            }
        }

        // Note section
        if (isEditingNote) {
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            hadFocus = true
                        }
                        // Save on blur only if it previously had focus
                        if (!focusState.isFocused && hadFocus) {
                            onSaveContext(transaction.id, null, noteText)
                            isEditingNote = false
                            hadFocus = false
                        }
                    },
                label = { Text("Add note") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        onSaveContext(transaction.id, null, noteText)
                        isEditingNote = false
                        focusManager.clearFocus()
                    }
                ),
                trailingIcon = {
                    IconButton(onClick = {
                        onSaveContext(transaction.id, null, noteText)
                        isEditingNote = false
                        focusManager.clearFocus()
                    }) {
                        Icon(imageVector = Icons.Default.Check, contentDescription = "Save Note")
                    }
                }
            )
            LaunchedEffect(Unit) {
                focusRequester.requestFocus()
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isEditingNote = true }
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = context?.textNote ?: "Add note...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (context?.textNote == null) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (context?.textNote == null) Icons.Default.Add else Icons.Default.Edit,
                    contentDescription = "Edit Note",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}
