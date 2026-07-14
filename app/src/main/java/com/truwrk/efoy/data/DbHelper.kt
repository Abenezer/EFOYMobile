package com.truwrk.efoy.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.onStart

class DbHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "efoy.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_TRANSACTIONS = "transactions"
        private const val COLUMN_ID = "id"
        private const val COLUMN_SENDER = "sender"
        private const val COLUMN_AMOUNT = "amount"
        private const val COLUMN_CURRENCY = "currency"
        private const val COLUMN_TIMESTAMP = "timestamp"
        private const val COLUMN_RAW_MESSAGE = "raw_message"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE $TABLE_TRANSACTIONS (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_SENDER TEXT,
                $COLUMN_AMOUNT REAL,
                $COLUMN_CURRENCY TEXT,
                $COLUMN_TIMESTAMP INTEGER,
                $COLUMN_RAW_MESSAGE TEXT
            )
        """.trimIndent()
        db.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_TRANSACTIONS")
        onCreate(db)
    }

    fun insertTransaction(transaction: Transaction) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_SENDER, transaction.sender)
            put(COLUMN_AMOUNT, transaction.amount)
            put(COLUMN_CURRENCY, transaction.currency)
            put(COLUMN_TIMESTAMP, transaction.timestamp)
            put(COLUMN_RAW_MESSAGE, transaction.rawMessage)
        }
        db.insert(TABLE_TRANSACTIONS, null, values)
    }

    fun getAllTransactions(): List<Transaction> {
        val transactions = mutableListOf<Transaction>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_TRANSACTIONS,
            null, null, null, null, null,
            "$COLUMN_TIMESTAMP DESC"
        )

        with(cursor) {
            while (moveToNext()) {
                transactions.add(
                    Transaction(
                        id = getInt(getColumnIndexOrThrow(COLUMN_ID)),
                        sender = getString(getColumnIndexOrThrow(COLUMN_SENDER)),
                        amount = getDouble(getColumnIndexOrThrow(COLUMN_AMOUNT)),
                        currency = getString(getColumnIndexOrThrow(COLUMN_CURRENCY)),
                        timestamp = getLong(getColumnIndexOrThrow(COLUMN_TIMESTAMP)),
                        rawMessage = getString(getColumnIndexOrThrow(COLUMN_RAW_MESSAGE))
                    )
                )
            }
            close()
        }
        return transactions
    }
}
