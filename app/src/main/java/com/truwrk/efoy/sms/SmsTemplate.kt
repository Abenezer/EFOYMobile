package com.truwrk.efoy.sms

import kotlinx.serialization.Serializable

@Serializable
data class SmsConfig(
    val version: Int = 1,
    val platforms: List<PlatformConfig>
)

@Serializable
data class PlatformConfig(
    val name: String,
    val senderRegex: String,
    val globalExtractors: List<ExtractorConfig> = emptyList(),
    val templates: List<TemplateConfig>
)

@Serializable
data class ExtractorConfig(
    val field: String,
    val regex: String
)

@Serializable
data class TemplateConfig(
    val transactionType: String,
    val direction: String,
    val regex: String,
    val mapping: Map<String, Int>,
    val postProcess: List<String> = emptyList()
)
