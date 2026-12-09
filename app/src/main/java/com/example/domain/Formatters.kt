package com.example.domain

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object Formatters {
    private val ptBrLocale = Locale("pt", "BR")

    private val currencyFormat: NumberFormat
        get() = NumberFormat.getCurrencyInstance(ptBrLocale)

    private val integerFormat: NumberFormat
        get() = NumberFormat.getIntegerInstance(ptBrLocale)

    fun formatCurrencyBrl(amount: Double): String =
        currencyFormat.format(amount)

    fun formatKm(km: Double): String =
        "${integerFormat.format(km.roundToLong())} km"

    fun formatNumber(value: Double): String =
        integerFormat.format(value.roundToLong())

    fun todayIsoDate(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun formatDatePtBr(isoDate: String): String {
        if (isoDate.isBlank()) return ""
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            parser.isLenient = false
            val parsed = parser.parse(isoDate) ?: return isoDate
            SimpleDateFormat("dd/MM/yyyy", ptBrLocale).format(parsed)
        } catch (_: Exception) {
            isoDate
        }
    }

    fun parseYearMonth(isoDate: String): Pair<Int, Int>? {
        val parts = isoDate.split("-")
        if (parts.size < 2) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        if (month !in 1..12) return null
        return year to month
    }

    fun lastSixMonths(): List<Pair<Int, Int>> {
        val cal = Calendar.getInstance()
        val result = mutableListOf<Pair<Int, Int>>()
        cal.add(Calendar.MONTH, -5)
        repeat(6) {
            result.add(cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1))
            cal.add(Calendar.MONTH, 1)
        }
        return result
    }

    fun shortMonthLabelPtBr(month: Int): String = when (month) {
        1 -> "jan"
        2 -> "fev"
        3 -> "mar"
        4 -> "abr"
        5 -> "mai"
        6 -> "jun"
        7 -> "jul"
        8 -> "ago"
        9 -> "set"
        10 -> "out"
        11 -> "nov"
        12 -> "dez"
        else -> ""
    }
}
