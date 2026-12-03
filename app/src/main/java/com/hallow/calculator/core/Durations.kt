// Hallow Calculator for Android - durations typed in the calculator (the engine rules, section 4, as the PC's Natural.cs): duration terms
// joined by + and -; terms side by side add up ("3h 20m" = 3 h + 20 min); plain numbers may multiply or divide a duration ("45m * 3",
// "2h / 4", "1h 30m * 2" = 3h - the side-by-side group comes first); brackets work. A term is a number directly followed by d, h, m, min,
// s or ms (m = minutes here). An optional " in|to|as <time unit>" at the end converts ("3h 20m in min" = 200 min). The answer reads
// "1d 2h 5m 30s": the largest unit first, zero parts left out, seconds to 3 decimals at most, "0s" for zero, a leading "-" when negative.
// "ans" becomes the seconds.
package com.hallow.calculator.core

import java.math.BigDecimal
import java.math.RoundingMode

object Durations {
    private val SECONDS = mapOf("ms" to BigDecimal("0.001"), "s" to BigDecimal.ONE, "m" to BigDecimal(60), "min" to BigDecimal(60), "h" to BigDecimal(3600), "d" to BigDecimal(86400))

    private class Tok(val kind: Char, val v: BigDecimal = BigDecimal.ZERO, val op: Char = ' ')   // kind: d(uration) n(umber) o(perator)
    private val tok = Regex("""\G\s*(?:(\d+(?:\.\d*)?|\.\d+)(ms|min|d|h|m|s)(?![A-Za-z])|(\d+(?:\.\d*)?|\.\d+)|([-+*/×÷−()]))""", RegexOption.IGNORE_CASE)

    private fun num(s: String) = BigDecimal(if (s.endsWith(".")) s + "0" else if (s.startsWith(".")) "0$s" else s)

    /** a duration line -> its answer; null when the line isn't one */
    fun eval(line: String): Answer? {
        var body = line; var target: Unit? = null
        Engine.splitTarget(line)?.let { (lhs, t) ->
            val u = Units.find(t)
            if (u == null || u.cat != "time") return null
            body = lhs; target = u
        }
        val toks = ArrayList<Tok>(); var p = 0; var any = false
        while (p < body.length) {
            if (body.substring(p).isBlank()) break
            val m = tok.find(body, p)?.takeIf { it.range.first == p && it.value.isNotEmpty() } ?: return null
            p = m.range.last + 1
            when {
                m.groups[1] != null -> { toks += Tok('d', num(m.groupValues[1]).multiply(SECONDS.getValue(m.groupValues[2].lowercase()))); any = true }
                m.groups[3] != null -> toks += Tok('n', num(m.groupValues[3]))
                else -> toks += Tok('o', op = when (val o = m.groupValues[4][0]) { '×' -> '*'; '÷' -> '/'; '−' -> '-'; else -> o })
            }
        }
        if (!any) return null
        val ps = P(toks)
        val (v, isDur) = ps.expr() ?: return null
        if (ps.i != toks.size || !isDur) return null
        val t = target
        if (t != null) return Answer(Units.show(t.fromBase(v), t), v)
        return Answer(format(v), v)
    }

    private class P(val t: List<Tok>) {
        var i = 0
        fun isOp(c: Char) = i < t.size && t[i].kind == 'o' && t[i].op == c
        fun expr(): Pair<BigDecimal, Boolean>? {
            var (v, dur) = term() ?: return null
            while (isOp('+') || isOp('-')) {
                val plus = isOp('+'); i++
                val (w, wd) = term() ?: return null
                if (wd != dur) return null
                v = if (plus) v.add(w, Num.MC) else v.subtract(w, Num.MC)
            }
            return v to dur
        }
        fun term(): Pair<BigDecimal, Boolean>? {
            var (v, dur) = factor() ?: return null
            while (isOp('*') || isOp('/')) {
                val times = isOp('*'); i++
                val (w, wd) = factor() ?: return null
                if (times) { if (dur && wd) return null; v = v.multiply(w, Num.MC); dur = dur || wd }
                else { if (wd || w.signum() == 0) return null; v = v.divide(w, Num.MC) }
            }
            return v to dur
        }
        fun factor(): Pair<BigDecimal, Boolean>? {
            if (i >= t.size) return null
            if (isOp('-')) { i++; val (v, d) = factor() ?: return null; return v.negate() to d }
            if (isOp('(')) {
                i++; val r = expr() ?: return null
                if (!isOp(')')) return null
                i++; return r
            }
            if (t[i].kind == 'n') { return t[i++].v to false }
            if (t[i].kind == 'd') { var v = BigDecimal.ZERO; while (i < t.size && t[i].kind == 'd') { v = v.add(t[i].v); i++ }; return v to true }
            return null
        }
    }

    /** seconds -> "1d 2h 5m 30s" */
    fun format(secs: BigDecimal): String {
        val neg = secs.signum() < 0
        var s = secs.abs()
        val d = s.divideToIntegralValue(BigDecimal(86400)); s = s.subtract(d.multiply(BigDecimal(86400)))
        val h = s.divideToIntegralValue(BigDecimal(3600)); s = s.subtract(h.multiply(BigDecimal(3600)))
        val m = s.divideToIntegralValue(BigDecimal(60)); s = s.subtract(m.multiply(BigDecimal(60)))
        s = s.setScale(3, RoundingMode.HALF_UP)
        val parts = ArrayList<String>()
        if (d.signum() > 0) parts += d.toBigInteger().toString() + "d"
        if (h.signum() > 0) parts += h.toBigInteger().toString() + "h"
        if (m.signum() > 0) parts += m.toBigInteger().toString() + "m"
        if (s.signum() > 0) parts += s.stripTrailingZeros().toPlainString() + "s"
        if (parts.isEmpty()) return "0s"
        return (if (neg) "-" else "") + parts.joinToString(" ")
    }
}
