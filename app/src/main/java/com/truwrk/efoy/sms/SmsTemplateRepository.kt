package com.truwrk.efoy.sms

import android.content.Context
import android.util.Log
import com.truwrk.efoy.data.AppDatabase
import com.truwrk.efoy.util.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Request

class SmsTemplateRepository(private val context: Context) {
    enum class SyncResult {
        UPDATED, UP_TO_DATE, FAILED
    }

    private val database = AppDatabase.getDatabase(context)
    private val dao = database.smsTemplateDao()
    private val client = NetworkClient.client
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    companion object {
        private const val TAG = "SmsTemplateRepo"
        private const val API_URL = "https://efoy.truwrk.com/api/smsTemplates"
    }

    suspend fun getTemplates(): SmsConfig? = withContext(Dispatchers.IO) {
        val entity = dao.getTemplates()
        val assetConfig = SmsTemplateLoader.load(context)

        // Seed or Update from assets if assets are newer than DB or DB is empty
        if (assetConfig != null && (entity == null || assetConfig.version > entity.version)) {
            Log.d(TAG, "Updating database templates from assets (v${entity?.version ?: "null"} -> v${assetConfig.version})")
            dao.insertTemplates(SmsTemplateEntity(
                version = assetConfig.version,
                configJson = json.encodeToString(SmsConfig.serializer(), assetConfig)
            ))
            return@withContext assetConfig
        }

        if (entity != null) {
            try {
                return@withContext json.decodeFromString<SmsConfig>(entity.configJson)
            } catch (e: Exception) {
                Log.e(TAG, "Error decoding templates from DB", e)
            }
        }
        
        assetConfig
    }

    suspend fun syncTemplates(): SyncResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(API_URL).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext SyncResult.FAILED
                
                val body = response.body?.string() ?: return@withContext SyncResult.FAILED
                val remoteConfig = json.decodeFromString<SmsConfig>(body)
                
                val localVersion = dao.getVersion() ?: 0
                if (remoteConfig.version > localVersion) {
                    dao.insertTemplates(SmsTemplateEntity(
                        version = remoteConfig.version,
                        configJson = body
                    ))
                    Log.d(TAG, "Templates updated to version ${remoteConfig.version}")
                    // Refresh parser
                    SmsParser.initialize(context)
                    return@withContext SyncResult.UPDATED
                } else {
                    Log.d(TAG, "Templates are up to date (version $localVersion)")
                    return@withContext SyncResult.UP_TO_DATE
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error syncing templates", e)
            SyncResult.FAILED
        }
    }
}
