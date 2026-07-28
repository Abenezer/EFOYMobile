package com.truwrk.efoy.data

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.DaoReturnTypeConverters
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.paging.PagingSourceDaoReturnTypeConverter
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.truwrk.efoy.sms.SmsTemplateDao
import com.truwrk.efoy.sms.SmsTemplateEntity
import kotlinx.coroutines.Dispatchers

@Database(
    entities = [Transaction::class, TransactionContext::class, Account::class, SmsTemplateEntity::class, Tag::class, TransactionTagCrossRef::class],
    version = 15,
    autoMigrations = [
        AutoMigration(from = 9, to = 10),
        AutoMigration(from = 10, to = 11),
        AutoMigration(from = 11, to = 12),
        AutoMigration(from = 12, to = 13),
        AutoMigration(from = 13, to = 14),
        AutoMigration(from = 14, to = 15)
    ],
    exportSchema = true
)
@DaoReturnTypeConverters(PagingSourceDaoReturnTypeConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun accountDao(): AccountDao
    abstract fun smsTemplateDao(): SmsTemplateDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun setTestInstance(instance: AppDatabase?) {
            INSTANCE = instance
        }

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
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
