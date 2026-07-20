package com.truwrk.efoy.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.remember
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.truwrk.efoy.data.TransactionWithContext
import com.truwrk.efoy.util.DateTimeUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    modifier: Modifier = Modifier,
    hasPermissions: Boolean,
    transactions: List<TransactionWithContext>,
    isRefreshing: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSaveContext: (Int, String?, String?) -> Unit,
    onEnrich: (Int) -> Unit
) {
    var directionFilter by remember { mutableStateOf("All") }
    var providerFilter by remember { mutableStateOf("ALL") }
    var expanded by remember { mutableStateOf(false) }

    val filteredTransactions = remember(transactions, directionFilter, providerFilter) {
        transactions.filter { item ->
            val matchesDirection = when (directionFilter) {
                "In" -> item.transaction.direction == "IN"
                "Out" -> item.transaction.direction == "OUT"
                else -> true
            }
            val matchesProvider = when (providerFilter) {
                "CBE" -> item.transaction.platform == "CBE"
                "TeleBirr" -> item.transaction.platform == "TELEBIRR"
                "Awash" -> item.transaction.platform == "AWASH"
                else -> true
            }
            matchesDirection && matchesProvider
        }
    }

    Column(modifier = modifier.padding(16.dp)) {
        if (!hasPermissions) {
            Button(onClick = onRequestPermission, modifier = Modifier.padding(bottom = 16.dp)) {
                Text("Request Permissions")
            }
        }

        // Filters Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Direction Filter (Radio Buttons)
            Row(verticalAlignment = Alignment.CenterVertically) {
                listOf("All", "In", "Out").forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { directionFilter = option }
                            .padding(end = 8.dp)
                    ) {
                        RadioButton(
                            selected = directionFilter == option,
                            onClick = { directionFilter = option }
                        )
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Provider Filter (Dropdown)
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded },
                modifier = Modifier.width(130.dp)
            ) {
                OutlinedTextField(
                    value = providerFilter,
                    onValueChange = {},
                    readOnly = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    textStyle = MaterialTheme.typography.bodySmall,
                    label = { Text("Provider", style = MaterialTheme.typography.labelSmall) }
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    listOf("ALL", "CBE", "TeleBirr", "Awash").forEach { selectionOption ->
                        DropdownMenuItem(
                            text = { Text(selectionOption) },
                            onClick = {
                                providerFilter = selectionOption
                                expanded = false
                            }
                        )
                    }
                }
            }
        }

        Text(
            text = "Recent Transactions (${filteredTransactions.size})",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            TransactionList(
                transactions = filteredTransactions,
                onSaveContext = onSaveContext,
                onLoadMore = onLoadMore,
                onRefresh = onRefresh,
                onEnrich = onEnrich
            )
        }
    }
}

@Composable
fun TransactionList(
    transactions: List<TransactionWithContext>,
    onSaveContext: (Int, String?, String?) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onEnrich: (Int) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        if (transactions.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillParentMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No transactions found yet.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onRefresh) {
                        Text("Get Transactions")
                    }
                }
            }
        } else {
            items(items = transactions, key = { it.transaction.id }) { item ->
                TransactionItem(item, onSaveContext, onEnrich)
                HorizontalDivider()
            }
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    OutlinedButton(onClick = onLoadMore) {
                        Text("Fetch More")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionItem(
    item: TransactionWithContext,
    onSaveContext: (Int, String?, String?) -> Unit,
    onEnrich: (Int) -> Unit
) {
    val transaction = item.transaction
    val context = item.context

    var isEditingNote by remember { mutableStateOf(false) }
    var noteText by remember(context?.textNote) { mutableStateOf(context?.textNote ?: "") }
    var hadFocus by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current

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
            
            val displayDate = DateTimeUtils.formatToShort(transaction.transactionDate ?: transaction.timestamp)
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = androidx.compose.ui.graphics.Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .height(32.dp)
                            .combinedClickable(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(transaction.receiptUrl))
                                    currentContext.startActivity(intent)
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onEnrich(transaction.id)
                                }
                            )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Receipt",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    if (transaction.enrichmentJson == null) {
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = { onEnrich(transaction.id) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Enrich",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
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
                listOf("🍔 Food", "🚖 Transport", "🛒 Shopping", "💸 Transfer", "💼 Business", "🏠 Home", "🔌 Bills", "📦 Other")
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
