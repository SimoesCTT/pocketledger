package com.simoesctt.pocketledger.data

object Money {
    fun parseMinor(raw: String): Long? {
        val normalized = raw.trim().replace(",", "")
        if (!normalized.matches(Regex("\\d+(\\.\\d{1,2})?"))) return null
        return runCatching { (normalized.toBigDecimal() * 100.toBigDecimal()).longValueExact() }.getOrNull()?.takeIf { it > 0 }
    }

    fun symbol(currency: String): String = mapOf("SGD" to "S$", "USD" to "US$", "EUR" to "€", "GBP" to "£", "AUD" to "A$", "INR" to "₹", "JPY" to "¥")[currency] ?: "$currency "

    fun format(minor: Long, currency: String): String {
        val amount = kotlin.math.abs(minor).toBigDecimal().movePointLeft(2)
        val sign = if (minor < 0) "-" else ""
        return "$sign${symbol(currency)}${"%,.2f".format(java.util.Locale.US, amount)}"
    }
}
