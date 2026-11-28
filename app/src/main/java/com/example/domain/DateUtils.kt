package com.example.domain

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DateUtils {
    private val dateKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val monthKeyFormat = SimpleDateFormat("yyyy-MM", Locale.US)
    private val displayDateFormat = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())
    private val shortDateFormat = SimpleDateFormat("dd MMM", Locale.getDefault())
    private val displayMonthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())

    fun todayDateKey(): String = synchronized(dateKeyFormat) {
        dateKeyFormat.format(Calendar.getInstance().time)
    }

    fun currentMonthKey(): String = synchronized(monthKeyFormat) {
        monthKeyFormat.format(Calendar.getInstance().time)
    }

    fun monthKeyFromDate(dateKey: String): String =
        if (dateKey.length >= 7) dateKey.substring(0, 7) else currentMonthKey()

    fun shiftDateKey(dateKey: String, deltaDays: Int): String = synchronized(dateKeyFormat) {
        val cal = Calendar.getInstance()
        val parsed = runCatching { dateKeyFormat.parse(dateKey) }.getOrNull()
        if (parsed != null) cal.time = parsed
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        dateKeyFormat.format(cal.time)
    }

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String = synchronized(monthKeyFormat) {
        val cal = Calendar.getInstance()
        val parsed = runCatching { monthKeyFormat.parse(monthKey) }.getOrNull()
        if (parsed != null) cal.time = parsed
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, deltaMonths)
        monthKeyFormat.format(cal.time)
    }

    fun formatDisplayDate(dateKey: String): String = synchronized(dateKeyFormat) {
        val parsed = runCatching { dateKeyFormat.parse(dateKey) }.getOrNull() ?: return dateKey
        synchronized(displayDateFormat) { displayDateFormat.format(parsed) }
    }

    fun formatShortDate(dateKey: String): String = synchronized(dateKeyFormat) {
        val parsed = runCatching { dateKeyFormat.parse(dateKey) }.getOrNull() ?: return dateKey
        synchronized(shortDateFormat) { shortDateFormat.format(parsed) }
    }

    fun formatDisplayMonth(monthKey: String): String = synchronized(monthKeyFormat) {
        val parsed = runCatching { monthKeyFormat.parse(monthKey) }.getOrNull() ?: return monthKey
        synchronized(displayMonthFormat) { displayMonthFormat.format(parsed) }
    }

    fun formatCurrency(amount: Double, symbol: String): String {
        val absVal = kotlin.math.abs(amount)
        val df = if (absVal % 1.0 == 0.0) {
            DecimalFormat("#,##0")
        } else {
            DecimalFormat("#,##0.00")
        }
        val sign = if (amount < -0.005) "-" else ""
        return "$sign$symbol${df.format(absVal)}"
    }

    fun formatHours(hours: Double): String {
        val df = DecimalFormat("0.##")
        return "${df.format(hours)}h"
    }

    fun formatDays(days: Double): String {
        val df = DecimalFormat("0.#")
        return df.format(days)
    }
}
