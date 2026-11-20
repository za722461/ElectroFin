package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object FormatUtils {
    private val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    private val shortDateFormat = SimpleDateFormat("dd/MM/yy", Locale.getDefault())
    private val numberFormat = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = 0
    }

    fun formatCurrency(amount: Double, symbol: String = "Rs."): String {
        val rounded = amount.roundToLong()
        val formatted = numberFormat.format(kotlin.math.abs(rounded))
        return if (rounded < 0) "-$symbol $formatted" else "$symbol $formatted"
    }

    fun formatDate(millis: Long): String = dateFormat.format(Date(millis))

    fun formatDateTime(millis: Long): String = dateTimeFormat.format(Date(millis))

    fun formatShortDate(millis: Long): String = shortDateFormat.format(Date(millis))

    fun startOfTodayMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun daysAgoMillis(days: Int): Long {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -days)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun addPeriodMillis(startMillis: Long, periods: Int, isWeekly: Boolean): Long {
        return Calendar.getInstance().apply {
            timeInMillis = startMillis
            if (isWeekly) {
                add(Calendar.WEEK_OF_YEAR, periods)
            } else {
                add(Calendar.MONTH, periods)
            }
        }.timeInMillis
    }

    fun addDaysMillis(startMillis: Long, days: Int): Long {
        return Calendar.getInstance().apply {
            timeInMillis = startMillis
            add(Calendar.DAY_OF_YEAR, days)
        }.timeInMillis
    }

    fun generateInvoiceNumber(prefix: String = "INV"): String {
        val stamp = SimpleDateFormat("yyMMdd-HHmmss", Locale.US).format(Date())
        val rand = (100..999).random()
        return "$prefix-$stamp-$rand"
    }
}
