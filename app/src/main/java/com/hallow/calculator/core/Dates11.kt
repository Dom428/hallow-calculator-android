// Hallow Calculator for Android 1.1 - more date maths (docs/ENGINE.md section 6, as the PC's Dates12.cs): a date plus or minus N workdays
// (Monday to Friday, one day at a time, no public holidays), and an age on a day with the next birthday.
package com.hallow.calculator.core

import java.time.DayOfWeek
import java.time.LocalDate

object Dates11 {
    const val MAX_WORKDAYS = 100000

    class Age(val diff: Dates.Between, val birthdayToday: Boolean, val next: LocalDate?, val daysToNext: Long)

    private fun workday(d: LocalDate) = d.dayOfWeek != DayOfWeek.SATURDAY && d.dayOfWeek != DayOfWeek.SUNDAY

    /** one day at a time, counting each Monday-Friday date reached, until [n] are counted (n = 0: the same date) */
    fun addWorkdays(d: LocalDate, minus: Boolean, n: Long): LocalDate {
        if (n < 0 || n > MAX_WORKDAYS) throw CalcError("Workdays has to be a whole number from 0 to $MAX_WORKDAYS")
        var x = d; var done = 0L
        while (done < n) {
            x = x.plusDays(if (minus) -1 else 1)
            if (x.isBefore(Dates.MIN) || x.isAfter(Dates.MAX)) throw CalcError("That date is out of range")
            if (workday(x)) done++
        }
        return x
    }

    fun age(birth: LocalDate, on: LocalDate): Age {
        if (birth.isAfter(on)) throw CalcError("The birth date is after that day")
        val b = Dates.between(birth, on)
        val today = birth.plusYears(b.years.toLong()) == on
        val next = birth.plusYears(b.years + 1L)
        return if (next.isAfter(Dates.MAX)) Age(b, today, null, -1) else Age(b, today, next, java.time.temporal.ChronoUnit.DAYS.between(on, next))
    }

    /** "36 years 6 months 20 days; next birthday 2027-05-15 (in 161 days)" / "36 years; birthday today" */
    fun ageText(a: Age): String {
        val w = if (a.diff.totalDays == 0L) "0 days" else a.diff.words()
        if (a.birthdayToday) return "$w; birthday today"
        val n = a.next ?: return w
        return "$w; next birthday $n (in ${Dates.plural(a.daysToNext, "day")})"
    }
}
