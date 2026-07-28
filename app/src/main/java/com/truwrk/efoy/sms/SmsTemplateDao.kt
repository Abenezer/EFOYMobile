package com.truwrk.efoy.sms

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query

@Dao
interface SmsTemplateDao {
    @Query("SELECT * FROM sms_templates WHERE id = 1")
    suspend fun getTemplates(): SmsTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: SmsTemplateEntity)

    @Query("SELECT version FROM sms_templates WHERE id = 1")
    suspend fun getVersion(): Int?
}
