package com.truwrk.efoy.util

import java.text.SimpleDateFormat
import java.util.*

object DateTimeUtils {
    private val DISPLAY_FORMAT = SimpleDateFormat("EEE MMM dd, HH:mm", Locale.getDefault())

    private val PARSE_FORMATS = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") },
        SimpleDateFormat("yyyy-MM-dd hh:mm:ss a", Locale.US),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US),
        SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US),
        SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.US),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    )

    fun formatToShort(dateStr: String?): String? {
        if (dateStr == null) return null
        for (format in PARSE_FORMATS) {
            try {
                val date = format.parse(dateStr)
                if (date != null) {
                    return DISPLAY_FORMAT.format(date)
                }
            } catch (e: Exception) {
                // Continue to next format
            }
        }
        return dateStr
    }

    fun formatToShort(timestamp: Long): String {
        return DISPLAY_FORMAT.format(Date(timestamp))
    }

    fun parseToTimestamp(dateStr: String?): Long? {
        if (dateStr == null) return null
        for (format in PARSE_FORMATS) {
            try {
                val date = format.parse(dateStr)
                if (date != null) {
                    return date.time
                }
            } catch (e: Exception) {
                // Continue
            }
        }
        return null
    }
}
