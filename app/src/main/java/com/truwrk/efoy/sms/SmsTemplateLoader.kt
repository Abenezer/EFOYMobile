package com.truwrk.efoy.sms

import android.content.Context
import android.util.Log
import kotlinx.serialization.json.Json
import java.io.InputStreamReader

object SmsTemplateLoader {
    private const val TAG = "SmsTemplateLoader"
    private const val ASSET_FILE = "sms_templates.json"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    var config: SmsConfig? = null
        private set

    fun injectConfig(config: SmsConfig) {
        this.config = config
    }

    fun load(context: Context): SmsConfig? {
        return try {
            context.assets.open(ASSET_FILE).use { inputStream ->
                InputStreamReader(inputStream).use { reader ->
                    val jsonString = reader.readText()
                    config = json.decodeFromString<SmsConfig>(jsonString)
                    Log.d(TAG, "Successfully loaded SMS templates from assets")
                    config
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading SMS templates from assets", e)
            null
        }
    }
}
