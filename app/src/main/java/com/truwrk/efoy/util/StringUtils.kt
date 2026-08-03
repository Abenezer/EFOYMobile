package com.truwrk.efoy.util

import java.util.Locale

object StringUtils {
    fun String.toProperCase(): String {
        if (isEmpty()) return this
        return lowercase(Locale.getDefault())
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

    fun formatAmount(amount: Double): String {
        return "%,.2f".format(Locale.US, amount)
    }
}
