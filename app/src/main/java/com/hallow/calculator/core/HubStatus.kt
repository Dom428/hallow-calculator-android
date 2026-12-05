// Hallow Calculator for Android - the one-line status Hallow Hub shows for this app (the Hallow Hub contract, version 1, section 1).
// A calculator is always ready: "Ready", or with currency on "Ready - rates from 2 Dec" / "Ready - rates not fetched yet". Plain words
// only - never a calculation, a result or anything from the history. HubStatusProvider (content://com.hallow.calculator.hubstatus/status)
// answers with the row built here; only Hallow Hub may read it.
package com.hallow.calculator.core

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

object HubStatus {
    const val CONTRACT = 1
    const val MAX_LINE = 60
    const val OK = "ok"; const val ATTENTION = "attention"; const val OFF = "off"; const val SETUP = "setup"
    val STATES = setOf(OK, ATTENTION, OFF, SETUP)
    /** the columns, in the contract's order */
    val COLUMNS = arrayOf("state", "line", "updated_at", "contract")

    class Row(val state: String, line: String, val updatedAt: Long) {
        val line: String = line.trim().take(MAX_LINE)
        init { require(state in STATES) { "unknown state $state" } }
        fun values(): Array<Any> = arrayOf(state, line, updatedAt, CONTRACT)
        override fun toString() = "$state: $line"
    }

    /** reads only the settings: currency on or off, and the cached rates' date */
    fun of(s: Settings, now: Long): Row {
        if (!s.currency) return Row(OK, "Ready", now)
        if (s.ratesSource == "mine") return Row(OK, if (s.myRates() == null) "Ready - no currency rates typed yet" else "Ready - currency rates you typed", now)
        val r = s.rates() ?: return Row(OK, "Ready - currency rates not fetched yet", now)
        val d = try { LocalDate.parse(r.date) } catch (e: Exception) { null } ?: return Row(OK, "Ready", now)
        return Row(OK, "Ready - currency rates from ${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}", s.ratesFetched ?: now)
    }
}
