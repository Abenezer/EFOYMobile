package com.truwrk.efoy.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDateRangePickerState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.truwrk.efoy.data.Account
import com.truwrk.efoy.data.TransactionWithContext
import com.truwrk.efoy.ui.theme.HeaderBackground
import com.truwrk.efoy.util.DateTimeUtils
import com.truwrk.efoy.util.StringUtils.toProperCase
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    modifier: Modifier = Modifier,
    transactions: LazyPagingItems<TransactionWithContext>,
    isRefreshing: Boolean,
    accounts: List<Account>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchResults: List<TransactionWithContext>,
    dateFrom: Long?,
    dateTo: Long?,
    onDateFromChange: (Long?) -> Unit,
    onDateToChange: (Long?) -> Unit,
    directionFilter: String,
    onDirectionFilterChange: (String) -> Unit,
    accountFilter: String,
    onAccountFilterChange: (String) -> Unit,
    selectedCategory: String?,
    onCategoryFilterChange: (String?) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSaveContext: (Int, String?, String?) -> Unit,
    onEnrich: (Int) -> Unit,
    onSyncTemplates: () -> Unit
) {
    var accountExpanded by remember { mutableStateOf(false) }
    var selectedTransactionForEdit by remember { mutableStateOf<TransactionWithContext?>(null) }
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(transactions.loadState) {
        snapshotFlow { transactions.loadState.append }
            .filter { it is LoadState.NotLoading && it.endOfPaginationReached }
            .distinctUntilChanged()
            .collect {
                onLoadMore()
            }
    }

    var datePickerDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        TransactionsHeaderPanel(
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            dateFrom = dateFrom,
            dateTo = dateTo,
            onDateFromChange = onDateFromChange,
            onDateToChange = onDateToChange,
            directionFilter = directionFilter,
            onDirectionFilterChange = onDirectionFilterChange,
            accounts = accounts,
            accountFilter = accountFilter,
            onAccountFilterChange = onAccountFilterChange,
            accountExpanded = accountExpanded,
            onAccountExpandedChange = { accountExpanded = it },
            selectedCategory = selectedCategory,
            onCategoryFilterChange = onCategoryFilterChange
        )

        TransactionsHeader(
            count = if (searchQuery.isNotBlank()) searchResults.size else transactions.itemCount,
            onSyncTemplates = onSyncTemplates,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        val isSearching = searchQuery.isNotBlank()

        if (isSearching) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                if (searchResults.isEmpty() && searchQuery.isNotBlank()) {
                    item {
                        EmptySearchResult()
                    }
                } else {
                    items(searchResults, key = { it.transaction.id }) { item ->
                        TransactionCard(
                            item = item,
                            onEnrich = onEnrich,
                            onEditTransaction = { selectedTransactionForEdit = it }
                        )
                    }
                }
            }
        } else {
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
                onEnrich = onEnrich,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionsHeaderPanel(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    dateFrom: Long?,
    dateTo: Long?,
    onDateFromChange: (Long?) -> Unit,
    onDateToChange: (Long?) -> Unit,
    directionFilter: String,
    onDirectionFilterChange: (String) -> Unit,
    accounts: List<Account>,
    accountFilter: String,
    onAccountFilterChange: (String) -> Unit,
    accountExpanded: Boolean,
    onAccountExpandedChange: (Boolean) -> Unit,
    selectedCategory: String?,
    onCategoryFilterChange: (String?) -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }

    val directionCategories = remember(directionFilter) {
        when (directionFilter) {
            "In" -> listOf(
                "Income" to "💰",
                "Salary" to "💵",
                "Loan" to "🤝",
                "Transfer" to "💸",
                "Other" to "📦"
            )
            "Out" -> listOf(
                "Food" to "🍔",
                "Transport" to "🚖",
                "Shopping" to "🛒",
                "Medical" to "🏥",
                "Entertainment" to "🎬",
                "Transfer" to "💸",
                "Business" to "💼",
                "Home" to "🏠",
                "Bills" to "🔌",
                "Other" to "📦"
            )
            else -> listOf(
                "Income" to "💰",
                "Salary" to "💵",
                "Loan" to "🤝",
                "Food" to "🍔",
                "Transport" to "🚖",
                "Shopping" to "🛒",
                "Medical" to "🏥",
                "Entertainment" to "🎬",
                "Transfer" to "💸",
                "Business" to "💼",
                "Home" to "🏠",
                "Bills" to "🔌",
                "Other" to "📦"
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        shadowElevation = 12.dp,
        color = HeaderBackground
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text("Search", color = Color.White.copy(alpha = 0.5f))
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = Color.White.copy(alpha = 0.6f)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyMedium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White.copy(alpha = 0.12f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White.copy(alpha = 0.8f)
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("All", "In", "Out", "Transfer").forEach { option ->
                    val isSelected = directionFilter == option
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onDirectionFilterChange(option)
                            onCategoryFilterChange(null)
                        },
                        label = {
                            if (option == "Transfer") {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                                    contentDescription = "Transfer",
                                    modifier = Modifier.size(20.dp),
                                    tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f)
                                )
                            } else {
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f)
                                )
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.White.copy(alpha = 0.2f),
                            containerColor = Color.Transparent
                        ),
                        border = null
                    )
                }

                val dateLabel = when {
                    dateFrom != null && dateTo != null -> {
                        val fmt = java.text.SimpleDateFormat("MMM dd", java.util.Locale.getDefault())
                        "${fmt.format(java.util.Date(dateFrom))} - ${fmt.format(java.util.Date(dateTo))}"
                    }
                    dateFrom != null -> {
                        val fmt = java.text.SimpleDateFormat("MMM dd", java.util.Locale.getDefault())
                        "Since ${fmt.format(java.util.Date(dateFrom))}"
                    }
                    dateTo != null -> {
                        val fmt = java.text.SimpleDateFormat("MMM dd", java.util.Locale.getDefault())
                        "Until ${fmt.format(java.util.Date(dateTo))}"
                    }
                    else -> "Date"
                }
                val hasDateFilter = dateFrom != null || dateTo != null

                FilterChip(
                    selected = hasDateFilter,
                    onClick = { showDatePicker = true },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (hasDateFilter) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear date",
                                    modifier = Modifier.size(14.dp),
                                    tint = Color.White.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasDateFilter) Color.White else Color.White.copy(alpha = 0.6f)
                            )
                        }
                    },
                    trailingIcon = {
                        if (!hasDateFilter) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = "Select date range",
                                modifier = Modifier.size(16.dp),
                                tint = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color.White.copy(alpha = 0.2f),
                        containerColor = Color.Transparent
                    ),
                    border = null
                )

                ExposedDropdownMenuBox(
                    expanded = accountExpanded,
                    onExpandedChange = onAccountExpandedChange,
                    modifier = Modifier.width(150.dp)
                ) {
                    OutlinedTextField(
                        value = accountFilter,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        textStyle = MaterialTheme.typography.labelMedium,
                        singleLine = true,
                        placeholder = { Text("Account", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.5f)) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountExpanded)
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White.copy(alpha = 0.12f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White.copy(alpha = 0.8f)
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = accountExpanded,
                        onDismissRequest = { onAccountExpandedChange(false) }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text("All Accounts", color = MaterialTheme.colorScheme.onSurface)
                            },
                            onClick = {
                                onAccountFilterChange("ALL")
                                onAccountExpandedChange(false)
                            }
                        )
                        accounts.forEach { account ->
                            val platformColor = platformColor(account.platform)
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            account.platform,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = platformColor
                                        )
                                        Text(
                                            account.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                },
                                onClick = {
                                    onAccountFilterChange(account.name)
                                    onAccountExpandedChange(false)
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                directionCategories.forEach { (category, emoji) ->
                    val isSelected = selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onCategoryFilterChange(if (isSelected) null else category)
                        },
                        label = {
                            Text(
                                text = "$emoji $category",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.White.copy(alpha = 0.2f),
                            containerColor = Color.Transparent
                        ),
                        border = null
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = dateFrom,
            initialSelectedEndDateMillis = dateTo
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selected = datePickerState.selectedStartDateMillis
                    if (selected != null) {
                        onDateFromChange(selected)
                        onDateToChange(datePickerState.selectedEndDateMillis)
                    }
                    showDatePicker = false
                }) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    onDateFromChange(null)
                    onDateToChange(null)
                    showDatePicker = false
                }) {
                    Text("Clear")
                }
            }
        ) {
            DateRangePicker(
                state = datePickerState,
                modifier = Modifier.height(500.dp),
                title = {
                    Text(
                        text = "Select date range",
                        modifier = Modifier.padding(16.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun EmptySearchResult() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 80.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "No matching transactions",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Try a different search term",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
    }
}

@Composable
private fun TransactionsHeader(
    count: Int,
    onSyncTemplates: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onSyncTemplates,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Receipt,
                    contentDescription = "Sync Templates",
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Transactions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        if (count > 0) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.SemiBold
                )
            }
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
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        if (transactions.itemCount == 0 && transactions.loadState.refresh is LoadState.NotLoading) {
            item {
                EmptyState(onRefresh = onRefresh)
            }
        } else {
            items(
                count = transactions.itemCount,
                key = transactions.itemKey { it.transaction.id }
            ) { index ->
                val item = transactions[index]
                if (item != null) {
                    TransactionCard(
                        item = item,
                        onEnrich = onEnrich,
                        onEditTransaction = onEditTransaction
                    )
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
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.5.dp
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
                                .padding(horizontal = 4.dp)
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
private fun EmptyState(onRefresh: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 80.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Inbox,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "No transactions yet",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Sync your accounts to see your transactions here",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onRefresh) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Get Transactions")
        }
    }
}

@Composable
fun PlatformBadge(platform: String) {
    val color = platformColor(platform)
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text = platform.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun platformColor(platform: String): Color = when (platform.uppercase()) {
    "CBE" -> Color(0xFF8E24AA)
    "TELEBIRR" -> Color(0xFF2E7D32)
    "AWASH" -> Color(0xFF1565C0)
    else -> MaterialTheme.colorScheme.secondary
}

private fun categoryEmoji(category: String): String = when (category) {
    "Food" -> "🍔"
    "Transport" -> "🚖"
    "Shopping" -> "🛒"
    "Medical" -> "🏥"
    "Entertainment" -> "🎬"
    "Transfer" -> "💸"
    "Business" -> "💼"
    "Home" -> "🏠"
    "Bills" -> "🔌"
    "Income" -> "💰"
    "Salary" -> "💵"
    "Loan" -> "🤝"
    "Other" -> "📦"
    else -> category
}

@Composable
fun TransactionCard(
    item: TransactionWithContext,
    onEnrich: (Int) -> Unit,
    onEditTransaction: (TransactionWithContext) -> Unit
) {
    val transaction = item.transaction
    val context = item.context
    val isOut = transaction.direction == "OUT"
    val accentColor = platformColor(transaction.platform)
    val amountColor = if (isOut) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)

    val displayDate = remember(transaction.transactionDate, transaction.timestamp) {
        DateTimeUtils.formatToShort(transaction.transactionDate ?: transaction.timestamp)
    }

    val partyNameDisplay = remember(
        transaction.direction,
        transaction.scrapedMerchantName,
        transaction.receiverName,
        transaction.payerName
    ) {
        if (isOut) {
            transaction.scrapedMerchantName ?: transaction.receiverName
        } else {
            transaction.payerName
        }
    }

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

    val secondaryText = remember(context?.textNote, transaction.reason, partyNameDisplay, item.counterpartyAccount) {
        val note = context?.textNote
        val reason = transaction.reason
        val cpAccount = item.counterpartyAccount
        buildString {
            if (cpAccount != null) {
                append(if (isOut) "To " else "From ")
                append(cpAccount.name)
                if (!partyNameDisplay.isNullOrBlank() || !reason.isNullOrBlank()) append(" • ")
            }
            if (!note.isNullOrBlank() && !reason.isNullOrBlank()) {
                append(reason)
                if (!partyNameDisplay.isNullOrBlank()) append(" • ")
            }
            if (!partyNameDisplay.isNullOrBlank()) {
                append(partyNameDisplay)
            }
        }
    }

    val hasContext = hasNote || context?.assignedCategory != null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditTransaction(item) },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(120.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
                    .background(accentColor.copy(alpha = 0.6f))
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${if (isOut) "-" else "+"}${transaction.amount} ${transaction.currency}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = amountColor
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlatformBadge(transaction.platform)
                            
                            if (transaction.movementType == "InternalTransfer") {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                    )
                                ) {
                                    Text(
                                        text = "Internal Transfer",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            if (context?.assignedCategory != null) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                                    )
                                ) {
                                    Text(
                                        text = "${categoryEmoji(context.assignedCategory)} ${context.assignedCategory}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dominantText,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (hasContext) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (hasContext) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (secondaryText.isNotEmpty()) {
                    Text(
                        text = secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!hasContext) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onEditTransaction(item) }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Add details",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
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
    val isOut = direction == "OUT"

    val categories = remember(direction) {
        if (isOut) {
            listOf(
                "Food" to "🍔",
                "Transport" to "🚖",
                "Shopping" to "🛒",
                "Medical" to "🏥",
                "Entertainment" to "🎬",
                "Transfer" to "💸",
                "Business" to "💼",
                "Home" to "🏠",
                "Bills" to "🔌",
                "Other" to "📦"
            )
        } else {
            listOf(
                "Income" to "💰",
                "Salary" to "💵",
                "Loan" to "🤝",
                "Transfer" to "💸",
                "Other" to "📦"
            )
        }
    }

    val rows = categories.chunked((categories.size + 1) / 2)

    Column(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { (category, emoji) ->
                    if (selectedCategory == category) {
                        Surface(
                            onClick = { onCategorySelected(category) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = emoji,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = category,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { onCategorySelected(category) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = emoji,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionEditBottomSheet(
    item: TransactionWithContext,
    onSaveContext: (Int, String?, String?) -> Unit,
    onEnrich: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val transaction = item.transaction
    val context = item.context
    val isOut = transaction.direction == "OUT"

    var noteText by remember(context?.textNote) { mutableStateOf(context?.textNote ?: "") }
    var selectedCategory by remember(context?.assignedCategory) { mutableStateOf(context?.assignedCategory) }
    val focusManager = LocalFocusManager.current

    val displayDate = remember(transaction.transactionDate, transaction.timestamp) {
        DateTimeUtils.formatToShort(transaction.transactionDate ?: transaction.timestamp)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${if (isOut) "Sent" else "Received"} ${transaction.amount} ${transaction.currency}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isOut) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlatformBadge(transaction.platform)
                    
                    if (transaction.movementType == "InternalTransfer") {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                            )
                        ) {
                            Text(
                                text = "Internal Transfer",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    if (transaction.balanceAfter != null) {
                        Text(
                            text = "Balance: ${transaction.balanceAfter} ${transaction.currency}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = displayDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )

                if (!transaction.receiptUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val currentContext = LocalContext.current
                        Surface(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, transaction.receiptUrl.toUri())
                                currentContext.startActivity(intent)
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (transaction.enrichmentJson != null) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (transaction.enrichmentJson != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Receipt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Receipt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        if (transaction.enrichmentJson == null) {
                            IconButton(
                                onClick = { onEnrich(transaction.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = "Enrich",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (transaction.serviceFee > 0) {
                    Text(
                        text = "Service fee: ${transaction.serviceFee} ${transaction.currency}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            if (!transaction.reason.isNullOrBlank()) {
                Text(
                    text = transaction.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Category,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Category",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        CategoryChips(
            direction = transaction.direction,
            selectedCategory = selectedCategory,
            onCategorySelected = {
                selectedCategory = it
                onSaveContext(transaction.id, it, null)
            }
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.EditNote,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Note",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Add a note about this transaction") },
            shape = RoundedCornerShape(12.dp),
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
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Save Note",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )
    }
}
