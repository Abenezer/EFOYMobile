package com.truwrk.efoy.util

import java.text.SimpleDateFormat
import java.util.*

object DateTimeUtils {
    private val DISPLAY_FORMAT = SimpleDateFormat("EEE MMM dd, HH:mm", Locale.getDefault())

    private val PARSE_FORMATS = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC"); isLenient = false },
        SimpleDateFormat("yyyy-MM-dd hh:mm:ss a", Locale.US).apply { isLenient = false },
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { isLenient = false },
        SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US).apply { isLenient = false },
        SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.US).apply { isLenient = false },
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false },
        SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { isLenient = false },
        SimpleDateFormat("dd-MM-yyyy", Locale.US).apply { isLenient = false },
        SimpleDateFormat("dd-MMM-yyyy HH:mm:ss", Locale.US).apply { isLenient = false },
        SimpleDateFormat("dd-MMM-yyyy", Locale.US).apply { isLenient = false },
        SimpleDateFormat("dd/MMM/yyyy", Locale.US).apply { isLenient = false },
        SimpleDateFormat("dd-MMM-yy", Locale.US).apply { isLenient = false },
        SimpleDateFormat("dd/MMM/yy", Locale.US).apply { isLenient = false }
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
                    val calendar = Calendar.getInstance()
                    calendar.time = date
                    
                    // Fix 2-digit years if they are parsed into the very distant past (like A.D. 26)
                    // We assume any transaction in this app is in the 21st century (2000-2099)
                    if (calendar.get(Calendar.YEAR) < 100) {
                        calendar.set(Calendar.YEAR, 2000 + calendar.get(Calendar.YEAR))
                    }
                    
                    return calendar.timeInMillis
                }
            } catch (e: Exception) {
                // Continue
            }
        }
        return null
    }
}
