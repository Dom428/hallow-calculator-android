// Hallow Calculator for Android - currency rates (the engine rules, section 7, as the PC's Currency.cs). OFF by default: nothing is
// fetched until you turn currency on in Settings. Then the European Central Bank's daily reference rates (eurofxref-daily.xml - no key,
// no account) are fetched at most once per calendar day, the last good file is kept so conversions work offline, and a failed fetch keeps
// the old rates and says so. Rates are euro-based: amount * rate(to) / rate(from), EUR = 1. Only the first <Cube time=...> date and the
// <Cube currency=... rate=...> entries are read; a file without a date or without any rate isn't usable and the old rates stay.
package com.hallow.calculator.core

import java.math.BigDecimal
import java.math.RoundingMode

class Rates(val date: String, perEuro: Map<String, BigDecimal>) {
    val perEuro: Map<String, BigDecimal> = LinkedHashMap(perEuro).apply { this["EUR"] = BigDecimal.ONE }
    val codes: List<String> get() = perEuro.keys.sorted()
    fun has(code: String) = perEuro.containsKey(code)

    fun convert(amount: BigDecimal, from: String, to: String): BigDecimal {
        val a = perEuro[from] ?: throw CalcError("No rate for $from")
        val b = perEuro[to] ?: throw CalcError("No rate for $to")
        return amount.multiply(b, Num.MC).divide(a, Num.MC)
    }

    /** a currency as a unit of the "currency" category (the converter's lists) - base: one euro */
    fun unit(code: String): Unit? {
        val c = code.trim().uppercase(); val r = perEuro[c] ?: return null
        return Unit(c, c, CAT, BigDecimal.ONE, r, BigDecimal.ZERO, listOf(c.lowercase()))
    }

    companion object {
        const val CAT = "currency"
        const val URL = "https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml"
        /** the ECB's currencies (known while currency is off, to say it's off) */
        val CODES = listOf("EUR", "USD", "JPY", "BGN", "CZK", "DKK", "GBP", "HUF", "PLN", "RON", "SEK", "CHF", "ISK", "NOK", "TRY", "AUD", "BRL", "CAD",
            "CNY", "HKD", "IDR", "ILS", "INR", "KRW", "MXN", "MYR", "NZD", "PHP", "SGD", "THB", "ZAR")
        fun isCode(s: String) = s.trim().uppercase() in CODES
        const val OFF = "Currency is off - turn it on in Settings"
        /** "92.59 EUR": 2 decimals, half away from zero, and the code */
        fun show(v: BigDecimal, code: String) = v.setScale(2, RoundingMode.HALF_UP).toPlainString().let { if (it == "-0.00") "0.00" else it } + " " + code.trim().uppercase()

        private val cube = Regex("""<Cube\b([^>]*)>""")
        private fun attr(a: String, name: String) = Regex("""\b$name\s*=\s*['"]([^'"]*)['"]""").find(a)?.groupValues?.get(1)?.trim()
        private val day = Regex("""^\d{4}-\d{2}-\d{2}$""")

        /** the ECB file -> rates, or null when it isn't usable (an error page, a captive portal, a cut-off download) */
        fun parse(xml: String?): Rates? {
            if (xml.isNullOrBlank()) return null
            var date: String? = null
            val m = LinkedHashMap<String, BigDecimal>()
            for (c in cube.findAll(xml)) {
                val a = c.groupValues[1]
                val t = attr(a, "time")
                if (t != null && date == null && day.matches(t) && runCatching { java.time.LocalDate.parse(t) }.isSuccess) date = t
                val cur = attr(a, "currency"); val rate = attr(a, "rate")
                if (cur != null && rate != null && cur.length == 3) { val v = rate.toBigDecimalOrNull(); if (v != null && v.signum() > 0) m[cur.uppercase()] = v }
            }
            if (date == null || m.isEmpty()) return null
            return Rates(date, m)
        }
    }
}
