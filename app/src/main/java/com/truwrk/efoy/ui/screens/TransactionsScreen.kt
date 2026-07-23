package com.truwrk.efoy.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.truwrk.efoy.data.TransactionWithContext
import com.truwrk.efoy.util.DateTimeUtils
import com.truwrk.efoy.util.StringUtils.toProperCase
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    modifier: Modifier = Modifier,
    hasPermissions: Boolean,
    transactions: LazyPagingItems<TransactionWithContext>,
    isRefreshing: Boolean,
    directionFilter: String,
    onDirectionFilterChange: (String) -> Unit,
    providerFilter: String,
    onProviderFilterChange: (String) -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSaveContext: (Int, String?, String?) -> Unit,
    onEnrich: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    
    var selectedTransactionForEdit by remember { mutableStateOf<TransactionWithContext?>(null) }
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()

    // Automatically trigger onLoadMore when we reach the end of the database paging
    LaunchedEffect(transactions.loadState) {
        snapshotFlow { transactions.loadState.append }
            .filter { it is LoadState.NotLoading && it.endOfPaginationReached }
            .distinctUntilChanged()
            .collect {
                onLoadMore()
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
                            .clickable { onDirectionFilterChange(option) }
                            .padding(end = 8.dp)
                    ) {
                        RadioButton(
                            selected = directionFilter == option,
                            onClick = { onDirectionFilterChange(option) }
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
                                onProviderFilterChange(selectionOption)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }

        Text(
            text = "Transactions",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            TransactionList(
                transactions = transactions,
                onRefresh = onRefresh,
                onEnrich = onEnrich
            ) { selectedTransactionForEdit = it }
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
    transactions: LazyPagingItems<TransactionWithContext>,
    onRefresh: () -> Unit,
    onEnrich: (Int) -> Unit,
    onEditTransaction: (TransactionWithContext) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        if (transactions.itemCount == 0 && transactions.loadState.refresh is LoadState.NotLoading) {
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
            items(
                count = transactions.itemCount,
                key = transactions.itemKey { it.transaction.id }
            ) { index ->
                val item = transactions[index]
                if (item != null) {
                    TransactionItem(item, onEnrich, onEditTransaction)
                    HorizontalDivider()
                }
            }

            when (val appendState = transactions.loadState.append) {
                is LoadState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
                is LoadState.Error -> {
                    item {
                        OutlinedButton(
                            onClick = { transactions.retry() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text("Retry loading more")
                        }
                    }
                }
                else -> {}
            }
        }
    }
}

@Composable
fun PlatformBadge(platform: String) {
    val textColor = when (platform.uppercase()) {
        "CBE" -> Color(0xFF8E24AA)
        "TELEBIRR" -> Color(0xFF388E3C)
        "AWASH" -> Color(0xFF1976D2)
        else -> MaterialTheme.colorScheme.secondary
    }

    Text(
        text = platform.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = textColor
    )
}

@Composable
fun CategoryChips(
    direction: String,
    selectedCategory: String?,
    onCategorySelected: (String) -> Unit
) {
    val categories = remember(direction) {
        if (direction == "OUT") {
            listOf(
                "🍔 Food", "🚖 Transport", "🛒 Shopping", "🏥 Medical",
                "🎬 Entertainment", "💸 Transfer", "💼 Business", "🏠 Home",
                "🔌 Bills", "📦 Other"
            )
        } else {
            listOf("💰 Income", "💼 Salary", "🤝 Loan", "💸 Transfer", "📦 Other")
        }
    }

    LazyHorizontalGrid(
        rows = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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

    val partyNameDisplay = remember(
        transaction.direction,
        transaction.scrapedMerchantName,
        transaction.receiverName,
        transaction.payerName
    ) {
        if (transaction.direction == "OUT") {
            transaction.scrapedMerchantName ?: transaction.receiverName
        } else {
            transaction.payerName
        }
    }

    val haptics = LocalHapticFeedback.current

    val hasNote = !context?.textNote.isNullOrBlank()
    val hasReason = !transaction.reason.isNullOrBlank()

    val dominantText = remember(context?.textNote, transaction.reason) {
        val note = context?.textNote
        val reason = transaction.reason
        when {
            !note.isNullOrBlank() -> note.toProperCase()
            !reason.isNullOrBlank() -> reason
            else -> "What was this for?"
        }
    }

    val secondaryText = remember(context?.textNote, transaction.reason, partyNameDisplay) {
        val note = context?.textNote
        val reason = transaction.reason
        buildString {
            if (!note.isNullOrBlank() && !reason.isNullOrBlank()) {
                append(reason)
                if (!partyNameDisplay.isNullOrBlank()) append(" • ")
            }
            if (!partyNameDisplay.isNullOrBlank()) {
                append(partyNameDisplay)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditTransaction(item) }
            .padding(vertical = 12.dp, horizontal = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column {
                Text(
                    text = "${if (transaction.direction == "OUT") "-" else "+"}${transaction.amount} ${transaction.currency}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (transaction.direction == "OUT") MaterialTheme.colorScheme.error else Color(0xFF388E3C)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlatformBadge(transaction.platform)
                    if (context?.assignedCategory != null) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.padding(start = 8.dp)
                        ) {
                            Text(
                                text = context.assignedCategory,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
            Text(
                text = displayDate,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = dominantText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (hasNote || hasReason) FontWeight.SemiBold else FontWeight.Normal,
                color = if (hasNote || hasReason) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )

            if (!transaction.receiptUrl.isNullOrBlank()) {
                val currentContext = LocalContext.current
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .height(28.dp)
                            .combinedClickable(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, transaction.receiptUrl.toUri())
                                    currentContext.startActivity(intent)
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onEnrich(transaction.id)
                                }
                            )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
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
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Enrich",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        if (secondaryText.isNotEmpty()) {
            Text(
                text = secondaryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }

        if (!hasNote || context?.assignedCategory == null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .alpha(0.8f)
                    .clickable { onEditTransaction(item) }
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = when {
                        !hasNote && context?.assignedCategory == null -> "Add note & category"
                        !hasNote -> "Add a note"
                        else -> "Assign category"
                    },
                    style = MaterialTheme.typography.labelSmall,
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
    var selectedCategory by remember(context?.assignedCategory) { mutableStateOf(context?.assignedCategory) }
    val focusManager = LocalFocusManager.current

    val displayDate = remember(transaction.transactionDate, transaction.timestamp) {
        DateTimeUtils.formatToShort(transaction.transactionDate ?: transaction.timestamp)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .padding(bottom = 32.dp)
    ) {
        // Transaction Details Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column {
                Text(
                    text = "${if (transaction.direction == "OUT") "Sent" else "Received"} ${transaction.amount} ${transaction.currency}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (transaction.direction == "OUT") MaterialTheme.colorScheme.error else Color(0xFF388E3C)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlatformBadge(transaction.platform)
                    if (transaction.balanceAfter != null) {
                        Text(
                            text = " • Balance: ${transaction.balanceAfter} ${transaction.currency}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
        }

        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Text(
                text = displayDate,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )

            if (transaction.serviceFee > 0) {
                Text(
                    text = "Fee: ${transaction.serviceFee} ${transaction.currency}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            if (!transaction.reason.isNullOrBlank()) {
                Text(
                    text = "Reason: ${transaction.reason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Category",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        
        CategoryChips(
            direction = transaction.direction,
            selectedCategory = selectedCategory,
            onCategorySelected = {
                selectedCategory = it
                onSaveContext(transaction.id, it, null)
            }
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
                    onDismiss()
                }
            ),
            trailingIcon = {
                IconButton(onClick = {
                    onSaveContext(transaction.id, null, noteText)
                    focusManager.clearFocus()
                    onDismiss()
                }) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = "Save Note")
                }
            }
        )
    }
}
