package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object MoneyFormat {
    const val MAX_AMOUNT_PAISE: Long = 100_000_000_000L // ₹100 crore cap matching rules

    /**
     * Format whole paise using the Indian numbering system (e.g., 12500000 -> "₹1,25,000").
     * Shows two decimal places only when paise remainder is non-zero.
     */
    fun formatRupees(paise: Long, includeSymbol: Boolean = true): String {
        val negative = paise < 0L
        val absPaise = if (paise == Long.MIN_VALUE) Long.MAX_VALUE else abs(paise)
        val rupees = absPaise / 100L
        val rem = absPaise % 100L
        val formattedWhole = formatIndianInteger(rupees)
        val prefix = buildString {
            if (negative) append("-")
            if (includeSymbol) append("₹")
        }
        return if (rem == 0L) {
            "$prefix$formattedWhole"
        } else {
            "$prefix$formattedWhole.${rem.toString().padStart(2, '0')}"
        }
    }

    /** Format integer rupee value with Indian grouping: 125000 -> 1,25,000 */
    private fun formatIndianInteger(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val groupedRest = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            if (count == 2) {
                groupedRest.append(',')
                count = 0
            }
            groupedRest.append(rest[i])
            count++
        }
        return groupedRest.reverse().toString() + "," + lastThree
    }

    /**
     * Convert a rupee text string (e.g., "500", "125.5", "1,250.50") into whole paise.
     * Uses BigDecimal to eliminate floating-point rounding drift.
     * Returns null if invalid or negative.
     */
    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("₹", "")
        if (cleaned.isEmpty()) return 0L
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            val scaled = bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP)
            val value = scaled.longValueExact()
            if (value > MAX_AMOUNT_PAISE) null else value
        } catch (_: Exception) {
            null
        }
    }

    /** Convert paise to plain editable rupee string without grouping commas (e.g., 50000 -> "500"). */
    fun paiseToInputString(paise: Long): String {
        if (paise == 0L) return ""
        val absPaise = abs(paise)
        val rupees = absPaise / 100L
        val rem = absPaise % 100L
        return if (rem == 0L) {
            rupees.toString()
        } else {
            val remStr = rem.toString().padStart(2, '0').trimEnd('0')
            "$rupees.$remStr"
        }
    }

    /** Validate a keypad input append so at most 2 decimals and 9 integer digits are allowed. */
    fun appendKeypadKey(current: String, key: String): String {
        return when (key) {
            "DEL" -> if (current.isNotEmpty()) current.dropLast(1) else ""
            "." -> {
                if (current.contains(".")) current
                else if (current.isEmpty()) "0."
                else "$current."
            }
            else -> {
                if (key.length != 1 || !key[0].isDigit()) return current
                if (current == "0") return key
                val dotIndex = current.indexOf('.')
                if (dotIndex >= 0) {
                    val decimals = current.length - dotIndex - 1
                    if (decimals >= 2) return current
                } else {
                    if (current.length >= 9) return current
                }
                current + key
            }
        }
    }
}

object DateFormatUtil {
    private val dayMonthYearFormat get() = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)
    private val dayMonthFormat get() = SimpleDateFormat("d MMM", Locale.ENGLISH)
    private val isoDateFormat get() = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
    private val monthShortFormat get() = SimpleDateFormat("MMM", Locale.ENGLISH)

    fun formatDate(millis: Long): String = dayMonthYearFormat.format(Date(millis))

    fun formatShortDate(millis: Long): String {
        val cal = Calendar.getInstance()
        val nowYear = cal.get(Calendar.YEAR)
        val nowDay = cal.get(Calendar.DAY_OF_YEAR)
        cal.timeInMillis = millis
        return if (cal.get(Calendar.YEAR) == nowYear && cal.get(Calendar.DAY_OF_YEAR) == nowDay) {
            "Today"
        } else if (cal.get(Calendar.YEAR) == nowYear) {
            dayMonthFormat.format(Date(millis))
        } else {
            dayMonthYearFormat.format(Date(millis))
        }
    }

    fun formatIsoDate(millis: Long): String = isoDateFormat.format(Date(millis))

    fun formatMonthShort(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return monthShortFormat.format(cal.time)
    }

    fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    /** Combine selected calendar date with current time of day so ordering within a day stays intuitive. */
    fun normalizeSelectedDate(dateMillis: Long): Long {
        val now = Calendar.getInstance()
        val picked = Calendar.getInstance().apply { timeInMillis = dateMillis }
        picked.set(Calendar.HOUR_OF_DAY, now.get(Calendar.HOUR_OF_DAY))
        picked.set(Calendar.MINUTE, now.get(Calendar.MINUTE))
        picked.set(Calendar.SECOND, now.get(Calendar.SECOND))
        picked.set(Calendar.MILLISECOND, now.get(Calendar.MILLISECOND))
        return if (picked.timeInMillis > now.timeInMillis) now.timeInMillis else picked.timeInMillis
    }
}
