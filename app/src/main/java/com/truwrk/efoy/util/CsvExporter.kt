package com.truwrk.efoy.util

import com.truwrk.efoy.data.TransactionWithContext

object CsvExporter {
    fun generateCsv(transactions: List<TransactionWithContext>): String {
        val header = listOf(
            "Date",
            "Amount",
            "Currency",
            "Direction",
            "Movement Type",
            "Platform",
            "Transaction Number",
            "Source Account",
            "Destination Account",
            "Counterparty",
            "Category",
            "Note",
            "Tags",
            "Raw Message"
        ).joinToString(",")

        val rows = transactions.map { item ->
            val tx = item.transaction
            val ctx = item.context
            val isOut = tx.direction == "OUT"
            val counterparty = if (isOut) {
                tx.scrapedMerchantName ?: tx.receiverName
            } else {
                tx.payerName
            }

            listOf(
                DateTimeUtils.formatToShort(tx.transactionDate ?: tx.timestamp),
                tx.amount.toString(),
                tx.currency,
                tx.direction,
                tx.movementType ?: "",
                tx.platform,
                tx.transactionNumber ?: "",
                tx.sourceAccount ?: "",
                tx.destinationAccount ?: "",
                counterparty ?: "",
                ctx?.assignedCategory ?: "",
                ctx?.textNote ?: "",
                item.tags.joinToString("; ") { it.name },
                tx.rawMessage.replace("\n", " ").replace("\r", " ")
            ).joinToString(",") { escapeCsv(it) }
        }

        return (listOf(header) + rows).joinToString("\n")
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n")
        return if (needsQuotes) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }
}
