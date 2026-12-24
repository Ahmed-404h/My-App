package com.ahmed.shoghlty

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale

data class Day(
    val date: LocalDate,
    val off: Boolean = false,
    val start: LocalTime? = null,
    val end: LocalTime? = null,
    val advance: Double = 0.0,
    val shop: Double = 0.0,
    val notes: String = "",
    val rate: Double = 0.0,
) {
    /** Shifts that cross midnight count into the next day. */
    val minutes: Long
        get() {
            if (off || start == null || end == null) return 0
            val m = Duration.between(start, end).toMinutes()
            return if (m < 0) m + 24 * 60 else m
        }
    val earned: Double get() = minutes / 60.0 * rate
}

data class Summary(
    val workDays: Int,
    val offDays: Int,
    val minutes: Long,
    val gross: Double,
    val advance: Double,
    val shop: Double,
) {
    val deductions: Double get() = advance + shop
    val net: Double get() = gross - deductions
}

fun summarize(days: List<Day>) = Summary(
    workDays = days.count { !it.off },
    offDays = days.count { it.off },
    minutes = days.sumOf { it.minutes },
    gross = days.sumOf { it.earned },
    advance = days.sumOf { it.advance },
    shop = days.sumOf { it.shop },
)

/** A period is named after the month it starts in. */
fun periodOf(date: LocalDate, startDay: Int): YearMonth =
    if (date.dayOfMonth >= startDay) YearMonth.from(date) else YearMonth.from(date).minusMonths(1)

fun daysIn(all: List<Day>, period: YearMonth, startDay: Int): List<Day> =
    all.filter { periodOf(it.date, startDay) == period }.sortedByDescending { it.date }

private val months = listOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
)
private val weekdays = listOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")

fun monthName(m: YearMonth) = "${months[m.monthValue - 1]} ${m.year}"
fun dayName(d: LocalDate) = weekdays[d.dayOfWeek.value - 1]
fun shortDate(d: LocalDate) = "${d.dayOfMonth} ${months[d.monthValue - 1]}"

fun money(v: Double): String = String.format(Locale.US, "%,.2f ج", v)
fun hoursText(minutes: Long): String = String.format(Locale.US, "%d:%02d", minutes / 60, minutes % 60)

fun clock(t: LocalTime): String {
    val h = if (t.hour % 12 == 0) 12 else t.hour % 12
    return String.format(Locale.US, "%d:%02d %s", h, t.minute, if (t.hour < 12) "ص" else "م")
}

/** Accepts Arabic-Indic digits; returns null for anything that is not a non-negative number. */
fun parseAmount(text: String): Double? {
    if (text.isBlank()) return 0.0
    val normalized = text.trim().map {
        when (it) {
            in '٠'..'٩' -> '0' + (it - '٠')
            in '۰'..'۹' -> '0' + (it - '۰')
            '٫', ',' -> '.'
            else -> it
        }
    }.joinToString("")
    return normalized.toDoubleOrNull()?.takeIf { it >= 0 && it.isFinite() }
}

fun report(days: List<Day>, period: YearMonth): String {
    val s = summarize(days)
    val lines = days.sortedBy { it.date }.joinToString("\n") { d ->
        val head = "${dayName(d.date)} ${shortDate(d.date)}: " +
            if (d.off) "إجازة" else "${hoursText(d.minutes)} ساعة"
        val extra = listOfNotNull(
            d.advance.takeIf { it > 0 }?.let { "سلفة ${money(it)}" },
            d.shop.takeIf { it > 0 }?.let { "محل ${money(it)}" },
            d.notes.takeIf { it.isNotBlank() },
        )
        (listOf(head) + extra).joinToString("، ")
    }
    return """
حساب ${monthName(period)}
أيام العمل: ${s.workDays}، الإجازات: ${s.offDays}
الساعات: ${hoursText(s.minutes)}
قيمة الشغل: ${money(s.gross)}
السلف: ${money(s.advance)}
المحل والخصومات: ${money(s.shop)}
الصافي: ${money(s.net)}

$lines
""".trim()
}
