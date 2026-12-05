package com.example.engine

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object PkrFormatter {
    val karachiZone: ZoneId = ZoneId.of("Asia/Karachi")
    private val pkLocale: Locale = Locale.Builder().setLanguage("en").setRegion("PK").build()
    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy", pkLocale)
    private val shortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM", pkLocale)
    private val monthYearFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", pkLocale)

    private val numberFormat: ThreadLocal<DecimalFormat> = ThreadLocal.withInitial {
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ','
        }
        DecimalFormat("#,##0", symbols)
    }

    fun formatPkr(amountPkr: Long): String {
        val absFormatted = numberFormat.get()?.format(kotlin.math.abs(amountPkr)) ?: kotlin.math.abs(amountPkr).toString()
        return if (amountPkr < 0) "-Rs. $absFormatted" else "Rs. $absFormatted"
    }

    fun formatCompactPkr(amountPkr: Long): String {
        val abs = kotlin.math.abs(amountPkr)
        val sign = if (amountPkr < 0) "-" else ""
        return when {
            abs >= 10_000_000L -> "${sign}Rs. ${String.format(Locale.US, "%.1f", abs / 10_000_000.0)}Cr"
            abs >= 100_000L -> "${sign}Rs. ${String.format(Locale.US, "%.1f", abs / 100_000.0)}L"
            else -> formatPkr(amountPkr)
        }
    }

    fun formatDate(epochMs: Long): String {
        if (epochMs <= 0L) return "--"
        val date = Instant.ofEpochMilli(epochMs).atZone(karachiZone).toLocalDate()
        return date.format(dateFormatter)
    }

    fun formatShortDate(epochMs: Long): String {
        if (epochMs <= 0L) return "--"
        val date = Instant.ofEpochMilli(epochMs).atZone(karachiZone).toLocalDate()
        return date.format(shortDateFormatter)
    }

    fun formatMonthYear(date: LocalDate): String = date.format(monthYearFormatter)

    fun toLocalDate(epochMs: Long): LocalDate =
        Instant.ofEpochMilli(epochMs).atZone(karachiZone).toLocalDate()

    fun todayKarachi(): LocalDate = LocalDate.now(karachiZone)

    fun startOfDayEpochMs(date: LocalDate): Long =
        date.atStartOfDay(karachiZone).toInstant().toEpochMilli()

    fun endOfDayEpochMs(date: LocalDate): Long =
        date.plusDays(1).atStartOfDay(karachiZone).toInstant().toEpochMilli() - 1L

    fun startOfWeekMonday(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}
