package com.truwrk.efoy.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.truwrk.efoy.data.TransactionWithContext
import com.truwrk.efoy.ui.theme.HeaderBackground
import com.truwrk.efoy.util.DateTimeUtils
import com.truwrk.efoy.util.PdfExporter
import com.truwrk.efoy.util.StringUtils.formatAmount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    transactions: List<TransactionWithContext>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    val groupedTransactions = remember(transactions) {
        transactions.groupBy { tx ->
            tx.tags.firstOrNull()?.name ?: tx.context?.assignedCategory ?: "Uncategorized"
        }
    }

    val expandedStates = remember {
        mutableStateMapOf<String, Boolean>().apply {
            groupedTransactions.keys.forEach { this[it] = true }
        }
    }

    fun sharePdf() {
        scope.launch(Dispatchers.IO) {
            val file = PdfExporter.generatePdf(context, transactions, expandedStates.toMap())
            if (file != null) {
                val contentUri = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                withContext(Dispatchers.Main) {
                    context.startActivity(Intent.createChooser(shareIntent, "Share Report PDF"))
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Transaction Report", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { sharePdf() }) {
                        Icon(Icons.Default.Share, contentDescription = "Share PDF", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = HeaderBackground
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 8.dp)
        ) {
            item {
                ReportTableHeader()
            }

            groupedTransactions.forEach { (group, txs) ->
                val isExpanded = expandedStates[group] ?: false
                
                item {
                    ReportGroupHeader(
                        groupName = group,
                        isExpanded = isExpanded,
                        onToggle = { expandedStates[group] = !isExpanded }
                    )
                }

                if (isExpanded) {
                    items(txs) { tx ->
                        ReportRow(tx)
                    }
                }

                item {
                    ReportGroupSubtotal(group, txs)
                }
            }

            item {
                ReportGrandTotal(transactions)
            }
            
            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun ReportTableHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(HeaderBackground)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TableHeaderCell("Tag / Category", weight = 1.5f, color = Color.White)
        TableHeaderCell("Date", weight = 1.2f, color = Color.White)
        TableHeaderCell("Description / Note", weight = 2f, color = Color.White)
        TableHeaderCell("Platform", weight = 1f, color = Color.White)
        TableHeaderCell("Debit (In)", weight = 1.2f, color = Color.White)
        TableHeaderCell("Credit (Out)", weight = 1.2f, color = Color.White)
    }
}

@Composable
private fun RowScope.TableHeaderCell(text: String, weight: Float, color: Color = Color.Unspecified) {
    Text(
        text = text,
        modifier = Modifier.weight(weight).padding(horizontal = 4.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Start,
        color = color
    )
}

@Composable
private fun ReportGroupHeader(
    groupName: String,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            text = groupName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

@Composable
private fun ReportRow(tx: TransactionWithContext) {
    val dateStr = tx.transaction.transactionDate?.let { DateTimeUtils.formatToShort(it) } 
        ?: DateTimeUtils.formatToShort(tx.transaction.timestamp)
    
    val description = tx.context?.textNote ?: tx.transaction.reason ?: tx.transaction.scrapedMerchantName ?: ""
    val debit = if (tx.transaction.direction == "IN") formatAmount(tx.transaction.amount) else "-"
    val credit = if (tx.transaction.direction == "OUT") formatAmount(tx.transaction.amount) else "-"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        TableCell("", weight = 1.5f)
        TableCell(dateStr, weight = 1.2f)
        TableCell(description, weight = 2f)
        TableCell(tx.transaction.platform, weight = 1f)
        TableCell(debit, weight = 1.2f, textAlign = TextAlign.End)
        TableCell(credit, weight = 1.2f, textAlign = TextAlign.End)
    }
}

@Composable
private fun RowScope.TableCell(
    text: String,
    weight: Float,
    fontWeight: FontWeight = FontWeight.Normal,
    textAlign: TextAlign = TextAlign.Start,
    color: Color = Color.Unspecified
) {
    Text(
        text = text,
        modifier = Modifier.weight(weight).padding(horizontal = 4.dp),
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
        fontWeight = fontWeight,
        textAlign = textAlign,
        color = color
    )
}

@Composable
private fun ReportGroupSubtotal(groupName: String, transactions: List<TransactionWithContext>) {
    val totalDebit = transactions.filter { it.transaction.direction == "IN" }.sumOf { it.transaction.amount }
    val totalCredit = transactions.filter { it.transaction.direction == "OUT" }.sumOf { it.transaction.amount }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TableCell("Subtotal ($groupName)", weight = 1.5f, fontWeight = FontWeight.Medium)
        TableCell("", weight = 1.2f)
        TableCell("", weight = 2f)
        TableCell("", weight = 1f)
        TableCell(if (totalDebit > 0) formatAmount(totalDebit) else "-", weight = 1.2f, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
        TableCell(if (totalCredit > 0) formatAmount(totalCredit) else "-", weight = 1.2f, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
    }
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun ReportGrandTotal(transactions: List<TransactionWithContext>) {
    val totalDebit = transactions.filter { it.transaction.direction == "IN" }.sumOf { it.transaction.amount }
    val totalCredit = transactions.filter { it.transaction.direction == "OUT" }.sumOf { it.transaction.amount }
    val netBalance = totalDebit - totalCredit

    Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(HeaderBackground.copy(alpha = 0.8f))
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TableCell("TOTAL", weight = 1.5f, fontWeight = FontWeight.ExtraBold, color = Color.White)
            TableCell("", weight = 1.2f)
            TableCell("", weight = 2f)
            TableCell("", weight = 1f)
            TableCell(formatAmount(totalDebit), weight = 1.2f, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.End, color = Color.White)
            TableCell(formatAmount(totalCredit), weight = 1.2f, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.End, color = Color.White)
        }
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TableCell("NET BALANCE", weight = 1.5f, fontWeight = FontWeight.ExtraBold)
            TableCell("", weight = 1.2f)
            TableCell("", weight = 2f)
            TableCell("", weight = 1f)
            TableCell("", weight = 1.2f)
            TableCell(
                formatAmount(netBalance),
                weight = 1.2f,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.End,
                color = if (netBalance >= 0) HeaderBackground else MaterialTheme.colorScheme.error
            )
        }
    }
}
