// Hallow Calculator for Android - date mode (the engine rules, section 6, as the PC's DateCalc.cs). Calendar dates only (no time of day,
// no time zones), from 0001-01-01 to 9999-12-31.
//  - Between two dates: years, months and days the calendar way (the most whole months from the earlier date - a month on from Jan 31 is
//    Feb 28/29 - then days), total days, weeks and days, and weekdays = the Monday-Friday dates from the start (counted) to the end (not
//    counted). The order doesn't matter; the answer says when the first date is the later one.
//  - Add / subtract: years, then months (month ends clamp), then weeks and days.
package com.hallow.calculator.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

object Dates {
    val MIN: LocalDate = LocalDate.of(1, 1, 1)
    val MAX: LocalDate = LocalDate.of(9999, 12, 31)

    data class Between(val from: LocalDate, val to: LocalDate, val swapped: Boolean, val years: Int, val months: Int, val days: Int, val totalDays: Long, val weekdays: Long) {
        val weeks get() = totalDays / 7
        val weekDays get() = totalDays % 7
        /** "11 months 30 days", "1 year 2 months 3 days", "Same day" */
        fun words(): String {
            if (totalDays == 0L) return "Same day"
            val parts = ArrayList<String>()
            if (years > 0) parts += plural(years.toLong(), "year")
            if (months > 0) parts += plural(months.toLong(), "month")
            if (days > 0) parts += plural(days.toLong(), "day")
            return parts.joinToString(" ")
        }
        /** "52 weeks 1 day" */
        fun weeksText(): String = if (weeks == 0L) plural(weekDays, "day") else plural(weeks, "week") + if (weekDays != 0L) " " + plural(weekDays, "day") else ""
    }

    fun plural(n: Long, w: String) = if (n == 1L) "1 $w" else "$n ${w}s"

    private val forms = Regex("""^(\d{1,4})[-/.](\d{1,2})[-/.](\d{1,2})$""")

    /** "2024-01-31" (also 2024-1-5, 2024/01/31, 2024.01.31) -> a date, or the error to show */
    fun parse(s: String): LocalDate {
        val t = s.trim()
        if (t.isEmpty()) throw CalcError("Type a date, like 2024-01-31")
        val m = forms.matchEntire(t) ?: throw CalcError("That isn't a date - type it like 2024-01-31")
        if (m.groupValues[1].length != 4) throw CalcError("That isn't a date - type it like 2024-01-31")
        return try { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()).also { if (it.isBefore(MIN)) throw CalcError("That date is out of range") } }
        catch (e: java.time.DateTimeException) { throw CalcError("That isn't a date - type it like 2024-01-31") }
    }

    fun between(a: LocalDate, b: LocalDate): Between {
        val swapped = b.isBefore(a)
        val (from, to) = if (swapped) b to a else a to b
        var months = (to.year - from.year) * 12 + to.monthValue - from.monthValue
        while (months > 0 && from.plusMonths(months.toLong()).isAfter(to)) months--
        val days = ChronoUnit.DAYS.between(from.plusMonths(months.toLong()), to).toInt()
        return Between(from, to, swapped, months / 12, months % 12, days, ChronoUnit.DAYS.between(from, to), weekdays(from, to))
    }

    /** Monday to Friday in [from, to) */
    fun weekdays(from: LocalDate, to: LocalDate): Long {
        val total = ChronoUnit.DAYS.between(from, to); if (total <= 0) return 0
        var n = (total / 7) * 5
        var d = from.plusDays((total / 7) * 7)
        while (d.isBefore(to)) { if (d.dayOfWeek != DayOfWeek.SATURDAY && d.dayOfWeek != DayOfWeek.SUNDAY) n++; d = d.plusDays(1) }
        return n
    }

    /** [d] plus (or, with [minus], minus) years, then months, then weeks and days */
    fun add(d: LocalDate, years: Long, months: Long, weeks: Long, days: Long, minus: Boolean = false): LocalDate {
        val s = if (minus) -1 else 1
        return try {
            val r = d.plusYears(s * years).plusMonths(s * months).plusDays(s * (weeks * 7 + days))
            if (r.isBefore(MIN) || r.isAfter(MAX)) throw CalcError("That date is out of range")
            r
        } catch (e: java.time.DateTimeException) { throw CalcError("That date is out of range") }
        catch (e: ArithmeticException) { throw CalcError("That date is out of range") }
    }

    fun weekday(d: LocalDate): String = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    /** "2024-02-29 (Thursday)" */
    fun show(d: LocalDate): String = "$d (${weekday(d)})"
}
