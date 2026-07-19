package com.truwrk.efoy.data

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers

@Database(entities = [Transaction::class, TransactionContext::class], version = 6)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val appContext = context.applicationContext
                val dbFile = appContext.getDatabasePath("efoy_database_v3.db")
                val instance = Room.databaseBuilder<AppDatabase>(
                    context = appContext,
                    name = dbFile.absolutePath
                )
                .setDriver(BundledSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .fallbackToDestructiveMigration() // Simple for early development
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
