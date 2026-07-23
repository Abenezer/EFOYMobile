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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
    
    var selectedTransactionForEdit by remember { mutableStateOf<TransactionWithContext?>(null) }
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()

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
                onEnrich = onEnrich,
                onEditTransaction = { selectedTransactionForEdit = it }
            )
        }
    }

    if (selectedTransactionForEdit != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedTransactionForEdit = null },
            sheetState = sheetState
        ) {
            TransactionEditBottomSheet(
                item = selectedTransactionForEdit!!,
                onSaveContext = { id, cat, note ->
                    onSaveContext(id, cat, note)
                },
                onDismiss = {
                    scope.launch { sheetState.hide() }.invokeOnCompletion {
                        if (!sheetState.isVisible) {
                            selectedTransactionForEdit = null
                        }
                    }
                }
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
    onEnrich: (Int) -> Unit,
    onEditTransaction: (TransactionWithContext) -> Unit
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
                TransactionItem(item, onEnrich, onEditTransaction)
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

@Composable
fun CategoryChips(
    direction: String,
    selectedCategory: String?,
    onCategorySelected: (String) -> Unit
) {
    val categories = remember(direction) {
        if (direction == "OUT") {
            listOf("🍔 Food", "🚖 Transport", "🛒 Shopping", "💸 Transfer", "💼 Business", "🏠 Home", "🔌 Bills", "📦 Other")
        } else {
            listOf("💰 Income", "💸 Transfer", "📦 Other")
        }
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 4.dp)
    ) {
        items(categories) { category ->
            SuggestionChip(
                onClick = { onCategorySelected(category) },
                label = { Text(category, style = MaterialTheme.typography.labelSmall) },
                border = if (selectedCategory == category) {
                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                } else {
                    null
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionItem(
    item: TransactionWithContext,
    onEnrich: (Int) -> Unit,
    onEditTransaction: (TransactionWithContext) -> Unit
) {
    val transaction = item.transaction
    val context = item.context

    val displayDate = remember(transaction.transactionDate, transaction.timestamp) {
        DateTimeUtils.formatToShort(transaction.transactionDate ?: transaction.timestamp)
    }

    val partyNameDisplay = remember(transaction.direction, transaction.scrapedMerchantName, transaction.receiverName, transaction.payerName) {
        if (transaction.direction == "OUT") {
            transaction.scrapedMerchantName ?: transaction.receiverName
        } else {
            transaction.payerName
        }
    }

    val haptics = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditTransaction(item) }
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
            
            val displayDate = displayDate
            Text(
                text = displayDate ?: "",
                style = MaterialTheme.typography.labelSmall
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (!partyNameDisplay.isNullOrBlank()) {
                    Text(
                        text = partyNameDisplay,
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

        if (context != null && (context.assignedCategory != null || context.textNote != null)) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (context.assignedCategory != null) {
                    SuggestionChip(
                        onClick = { onEditTransaction(item) },
                        label = { Text(context.assignedCategory, style = MaterialTheme.typography.labelSmall) },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    )
                }
                if (context.textNote != null) {
                    Text(
                        text = context.textNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            // Add a "Add Note" suggestion if nothing is set
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditTransaction(item) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Note",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Add note or category",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
fun TransactionEditBottomSheet(
    item: TransactionWithContext,
    onSaveContext: (Int, String?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val transaction = item.transaction
    val context = item.context
    
    var noteText by remember(context?.textNote) { mutableStateOf(context?.textNote ?: "") }
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .padding(bottom = 32.dp)
    ) {
        Text(
            text = "Edit Transaction",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = "Category",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        
        CategoryChips(
            direction = transaction.direction,
            selectedCategory = context?.assignedCategory,
            onCategorySelected = { onSaveContext(transaction.id, it, null) }
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = "Note",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Add note") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    onSaveContext(transaction.id, null, noteText)
                    focusManager.clearFocus()
                }
            ),
            trailingIcon = {
                IconButton(onClick = {
                    onSaveContext(transaction.id, null, noteText)
                    focusManager.clearFocus()
                }) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = "Save Note")
                }
            }
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Button(
            onClick = {
                onSaveContext(transaction.id, null, noteText)
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Done")
        }
    }
}
