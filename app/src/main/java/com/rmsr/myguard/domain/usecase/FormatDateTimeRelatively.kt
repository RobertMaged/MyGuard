package com.rmsr.myguard.domain.usecase

import android.text.format.DateFormat
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale

class FormatDateTimeRelatively(
    clock: Clock = Clock.systemDefaultZone(),
) {

    private val locale: Locale = Locale.getDefault()
    private val zoneId = ZoneId.systemDefault()
    private val weakOfMonth by lazy { WeekFields.of(locale).weekOfMonth() }
    private val nowLocalDateTime = LocalDateTime.now(clock)

    fun fromEpochMilli(epochMilli: Long): String {

        val originalLocalDateTime =
            Instant.ofEpochMilli(epochMilli).let { LocalDateTime.ofInstant(it, zoneId) }

        val patternFormat = when {
            originalLocalDateTime.year != nowLocalDateTime.year -> "MMM yy"
            originalLocalDateTime.monthValue != nowLocalDateTime.monthValue -> "d MMM"
            originalLocalDateTime.dayOfMonth == nowLocalDateTime.dayOfMonth -> "h:mma"
            originalLocalDateTime.dayOfMonth == nowLocalDateTime.dayOfMonth - 1 -> return "Yesterday"
            originalLocalDateTime[weakOfMonth] == nowLocalDateTime[weakOfMonth] -> "EEE"
            else -> "d MMM"
        }

        return originalLocalDateTime.format(DateTimeFormatter.ofPattern(patternFormat, locale))
    }

    @Deprecated("")
    operator fun invoke(date: Date): String {
        val thenCal: Calendar = GregorianCalendar().apply { timeInMillis = date.time }
        val nowCal: Calendar =
            GregorianCalendar().apply { timeInMillis = System.currentTimeMillis() }

        val inFormat = when {
            thenCal[Calendar.YEAR] != nowCal[Calendar.YEAR] -> "dd/mm/yyyy"
            thenCal[Calendar.MONTH] != nowCal[Calendar.MONTH] -> "MMM d"
            thenCal[Calendar.DAY_OF_MONTH] == nowCal[Calendar.DAY_OF_MONTH] -> "h:mm a"
            thenCal[Calendar.DAY_OF_MONTH] == nowCal[Calendar.DAY_OF_MONTH] - 1 -> return "Yesterday"
            thenCal[Calendar.WEEK_OF_MONTH] == nowCal[Calendar.WEEK_OF_MONTH] -> "EEE"
            else -> "MMM d"
        }

        return DateFormat.format(inFormat, thenCal).toString()
    }

}