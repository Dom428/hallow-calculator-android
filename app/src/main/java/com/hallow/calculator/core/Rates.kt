// Hallow Calculator for Android - currency rates (the engine rules, section 7, as the PC's Currency.cs). OFF by default: nothing is
// fetched until you turn currency on in Settings. Then the European Central Bank's daily reference rates (eurofxref-daily.xml - no key,
// no account) are fetched at most once per calendar day, the last good file is kept so conversions work offline, and a failed fetch keeps
// the old rates and says so. Rates are euro-based: amount * rate(to) / rate(from), EUR = 1. Only the first <Cube time=...> date and the
// <Cube currency=... rate=...> entries are read; a file without a date or without any rate isn't usable and the old rates stay.
package com.hallow.calculator.core

import java.math.BigDecimal
import java.math.RoundingMode

/** [base]: 1.1 - rates you type have their own base (1 base = rate CODE); the ECB's is EUR. [perEuro] is "per base" then. */
class Rates(val date: String, perEuro: Map<String, BigDecimal>, val base: String = "EUR") {
    val perEuro: Map<String, BigDecimal> = LinkedHashMap(perEuro).apply { this[base] = BigDecimal.ONE }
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
        const val NONE_TYPED = "No exchange rates yet - type them in Convert > Currency"
        private val rateLine = Regex("""^\s*([A-Za-z]{3})\s*(?:=|:|\t|\s)\s*([0-9]+(?:\.[0-9]+)?|\.[0-9]+)\s*$""")
        private val code3 = Regex("^[A-Z]{3}$")

        /** 1.1: rates you type (docs/ENGINE.md section 7) - "USD 1.08", "USD = 1.08", "USD: 1.08" or "USD<TAB>1.08" a line, 1 [baseCode] =
         *  rate CODE; empty lines and # lines skipped. -> the rates, or null and what's wrong (the old rates stay). Nothing is downloaded. */
        fun parseTyped(baseCode: String, text: String, saved: String): Pair<Rates?, String?> {
            val b = baseCode.trim().uppercase()
            if (!code3.matches(b)) return null to "The base has to be a 3-letter code, like EUR"
            val m = LinkedHashMap<String, BigDecimal>()
            for ((i, raw) in text.replace("\r", "").split('\n').withIndex()) {
                val l = raw.trim()
                if (l.isEmpty() || l.startsWith("#")) continue
                val r = rateLine.matchEntire(l)
                val v = r?.groupValues?.get(2)?.let { if (it.startsWith(".")) "0$it" else it }?.toBigDecimalOrNull()
                if (r == null || v == null || v.signum() <= 0) return null to "Line ${i + 1} isn't a rate - type it like USD 1.08"
                m[r.groupValues[1].uppercase()] = v
            }
            m[b] = BigDecimal.ONE
            if (m.size < 2) return null to "Type at least one rate, like USD 1.08"
            return Rates(saved, m, b) to null
        }
        /** "92.59 EUR": 2 decimals, half away from zero, and the code */
        fun show(v: BigDecimal, code: String) = v.setScale(2, RoundingMode.HALF_UP).toPlainString().let { if (it == "-0.00") "0.00" else it } + " " + code.trim().uppercase()

        private val cube = Regex("""<Cube\b([^>]*)>""")
        // 1.3: the three attribute patterns compiled once, not three times per line of the file
        private val attrs = listOf("time", "currency", "rate").associateWith { Regex("""\b$it\s*=\s*['"]([^'"]*)['"]""") }
        private fun attr(a: String, name: String) = attrs.getValue(name).find(a)?.groupValues?.get(1)?.trim()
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
