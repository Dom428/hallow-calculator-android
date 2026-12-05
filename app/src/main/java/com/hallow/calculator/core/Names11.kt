// Hallow Calculator for Android 1.1 - named values ("rent = 1450", then "rent * 12"; docs/ENGINE.md section 9), compound amounts
// ("5 ft 11 in in cm", section 4) and digit grouping in the box (section 11), as the PC's Names12.cs. The names are kept on the phone with
// the history (Settings.names), only while "Keep a history" is on.
package com.hallow.calculator.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

object Names {
    const val MAX = 100
    const val MAX_LEN = 24
    private val BUILTIN = setOf("pi", "π", "e", "tau", "τ", "ans", "mem", "x", "mod", "of", "in", "to", "as", "at")
    private val assign = Regex("""^([A-Za-z][A-Za-z_]*)\s*=(?!=)\s*(.*)$""", RegexOption.DOT_MATCHES_ALL)

    /** "rent = 1450" -> (rent, 1450); "rent =" -> (rent, ""); null when the line isn't "name = ..." */
    fun splitAssign(s: String): Pair<String, String>? {
        val m = assign.find(s.trim()) ?: return null
        return m.groupValues[1] to m.groupValues[2].trim()
    }
    fun isBuiltin(name: String) = name.lowercase().let { it in BUILTIN || it in Engine.FUNCS }
    fun isName(name: String) = assign.matches("$name=1") && !isBuiltin(name)

    fun check(name: String, vars: Map<String, Value>) {
        if (isBuiltin(name)) throw CalcError("'$name' is a built-in name - pick another")
        if (name.length > MAX_LEN) throw CalcError("A name can be at most $MAX_LEN letters")
        if (!vars.containsKey(name.lowercase()) && vars.size >= MAX) throw CalcError("You can keep up to $MAX names - forget one first")
    }

    // kept as one name a line: name, the value (plain), 1 when approximate - split by U+001F
    private const val SEP = '\u001F'
    fun encode(vars: Map<String, Value>): String = vars.toSortedMap().entries.joinToString("\n") { (k, v) ->
        "$k$SEP${if (v.inDec) v.n.toPlainString() else v.f.toString()}$SEP${if (v.approx) 1 else 0}"
    }
    fun decode(s: String?): Map<String, Value> {
        val m = LinkedHashMap<String, Value>()
        for (l in s?.lines() ?: emptyList()) {
            if (m.size >= MAX) break
            val f = l.split(SEP); if (f.size < 2 || !isName(f[0])) continue
            val v = f[1].toBigDecimalOrNull()?.let { if (it.abs() <= Num.DEC_MAX) Value(it, f.getOrNull(2) == "1") else Num.fromDouble(it.toDouble()) }
                ?: f[1].toDoubleOrNull()?.let { Num.fromDouble(it) } ?: continue
            m[f[0].lowercase()] = v
        }
        return m
    }
}

/** "5 ft 11 in in cm": two or more "<number> <unit>" terms of one category, added up */
object Compound {
    private val term = Regex("""\G\s*(\d+(?:\.\d+)?|\.\d+)\s*([^\d\s][^\d]*?)\s*(?=\d|\.\d|$)""")

    /** the terms, or null when the left side isn't two or more known "<number> <unit>" terms */
    fun parse(lhs: String): List<Pair<BigDecimal, Unit>>? {
        val terms = ArrayList<Pair<BigDecimal, Unit>>(); var p = 0
        while (p < lhs.length) {
            if (lhs.substring(p).isBlank()) break
            val m = term.find(lhs, p)?.takeIf { it.range.first == p && it.value.isNotEmpty() } ?: return null
            val u = Units.find(m.groupValues[2]) ?: return null
            terms += BigDecimal(m.groupValues[1].let { if (it.startsWith(".")) "0$it" else it }) to u
            p = m.range.last + 1
        }
        return if (terms.size >= 2) terms else null
    }

    fun convert(lhs: String, target: String): Answer? {
        val terms = parse(lhs) ?: return null
        val first = terms[0].second
        for ((_, u) in terms) if (u.cat != first.cat) throw CalcError("Can't add ${first.sym} and ${u.sym} - ${first.cat} vs ${u.cat}")
        val to = Units.find(target) ?: throw CalcError("Unknown unit '$target'")
        if (to.cat != first.cat) throw CalcError("Can't convert ${first.sym} to ${to.sym} - ${first.cat} vs ${to.cat}")
        var b = BigDecimal.ZERO
        for ((n, u) in terms) b = b.add(u.toBase(n), Num.MC)
        val x = to.fromBase(b)
        if (x.abs() > Num.DEC_MAX) throw CalcError("Number too big")
        return Answer(Units.show(x, to), x.round(MathContext(10, RoundingMode.HALF_UP)))
    }
}

/** digit grouping in the box: "1234567.5+12345" <-> "1,234,567.5+12,345" */
object Grouping {
    private fun thousandsComma(s: String, i: Int): Boolean {
        if (i >= s.length || s[i] != ',') return false
        for (k in 1..3) if (i + k >= s.length || !s[i + k].isDigit()) return false
        return i + 4 >= s.length || !s[i + 4].isDigit()
    }
    fun line(s: String) = line(s, true)
    /** the plain form (what the history and copy keep): the thousands commas taken out */
    fun plain(s: String) = line(s, false)
    private fun line(s: String, group: Boolean): String {
        if (s.isEmpty()) return s
        val sb = StringBuilder(); var i = 0
        while (i < s.length) {
            val c = s[i]
            val start = c.isDigit() && (i == 0 || !(s[i - 1].isLetterOrDigit() || s[i - 1] == '.' || s[i - 1] == ',' || s[i - 1] == '_'))
            if (!start) { sb.append(c); i++; continue }
            val digits = StringBuilder()
            while (i < s.length) {
                if (s[i].isDigit()) { digits.append(s[i]); i++; continue }
                if (thousandsComma(s, i)) { i++; continue }
                break
            }
            sb.append(if (group) Num.group(digits.toString()) else digits)
            if (i < s.length && s[i] == '.') { sb.append('.'); i++; while (i < s.length && s[i].isDigit()) { sb.append(s[i]); i++ } }
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                var j = i + 1; if (j < s.length && (s[j] == '+' || s[j] == '-')) j++
                if (j < s.length && s[j].isDigit()) { while (j < s.length && s[j].isDigit()) j++; sb.append(s, i, j); i = j }
            }
        }
        return sb.toString()
    }
    /** the caret after the same number of non-comma characters */
    fun caret(before: String, caret: Int, after: String): Int {
        var k = 0; for (i in 0 until minOf(caret, before.length)) if (before[i] != ',') k++
        var n = 0; var p = 0
        while (p < after.length && n < k) { if (after[p] != ',') n++; p++ }
        return p
    }
}
