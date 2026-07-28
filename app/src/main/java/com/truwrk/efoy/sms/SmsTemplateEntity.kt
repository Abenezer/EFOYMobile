package com.truwrk.efoy.sms

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "sms_templates")
data class SmsTemplateEntity(
    @PrimaryKey val id: Int = 1,
    val version: Int,
    val configJson: String
)
