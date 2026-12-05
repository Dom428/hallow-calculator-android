// Hallow Calculator for Android 1.1 - graphs (docs/ENGINE.md section 10, as the PC's Graph12.cs): y = f(x) through the same decimal engine
// (in a graph line x is the variable), and the shared rule for roots and crossings - 400 steps over the visible x range, then bisection,
// the candidate nearest the tap - so the phone finds the same point as the PC.
package com.hallow.calculator.core

import java.math.MathContext
import java.math.RoundingMode

object Plot {
    const val MAX_LINES = 4
    const val STEPS = 400
    private val head = Regex("""^\s*(?:y|f\s*\(\s*x\s*\))\s*=\s*""", RegexOption.IGNORE_CASE)

    /** "y = x^2" / "f(x) = x^2" -> "x^2" */
    fun clean(line: String) = head.replace(line, "").trim()

    /** f(x) as a double; null where the line is an error there */
    fun y(ctx: Ctx, expr: String, x: Double): Double? {
        if (expr.isBlank() || x.isNaN() || x.isInfinite()) return null
        return try {
            val v = Engine.value(expr, ctx.copy(x = Num.fromDouble(x)))?.d ?: return null
            if (v.isNaN() || v.isInfinite()) null else v
        } catch (e: CalcError) { null } catch (e: ArithmeticException) { null } catch (e: NumberFormatException) { null }
    }

    /** the first error a line gives at a few points (null: it draws somewhere) */
    fun problem(ctx: Ctx, expr: String): String? {
        if (expr.isBlank()) return null
        var first: String? = null
        for (x in doubleArrayOf(0.5, 1.7, -2.3, 3.1, -0.7)) {
            try { Engine.value(expr, ctx.copy(x = Num.fromDouble(x))); return null }
            catch (e: CalcError) { if (first == null) first = e.message }
            catch (e: ArithmeticException) { if (first == null) first = "Number too big" }
        }
        return first
    }

    class Found(val text: String, val x: Double? = null, val y: Double? = null)

    /** every candidate in [lo, hi], in order */
    fun candidates(h: (Double) -> Double?, lo: Double, hi: Double): List<Double> {
        val l = ArrayList<Double>()
        for (i in 0 until STEPS) {
            val a = lo + (hi - lo) * i / STEPS; val b = lo + (hi - lo) * (i + 1) / STEPS
            val ha = h(a) ?: continue
            val hb = h(b)
            if (ha == 0.0) { l += a; continue }
            if (hb == null || !(ha * hb < 0)) continue
            val hm = h((a + b) / 2) ?: continue
            if (Math.abs(hm) > Math.abs(ha) + Math.abs(hb)) continue
            bisect(h, a, b, ha)?.let { l += it }
        }
        h(hi)?.let { if (it == 0.0) l += hi }
        return l
    }

    private fun bisect(h: (Double) -> Double?, a0: Double, b0: Double, ha0: Double): Double? {
        var a = a0; var b = b0; var ha = ha0; var m = a
        for (k in 0 until 200) {
            m = (a + b) / 2
            if (m == a || m == b) return m
            val hm = h(m) ?: return null
            if (hm == 0.0) return m
            if ((hm < 0) == (ha < 0)) { a = m; ha = hm } else b = m
        }
        return m
    }

    private fun nearest(c: List<Double>, x0: Double): Double? {
        var best: Double? = null
        for (x in c) if (best == null || Math.abs(x - x0) < Math.abs(best - x0)) best = x
        return best
    }

    /** a value as shown: a double brought back to a decimal, 10 significant digits; |v| < (hi - lo) * 1e-9 is 0 */
    fun show(v: Double, lo: Double, hi: Double): String {
        if (Math.abs(v) < (hi - lo) * 1e-9) return "0"
        val n = Num.fromDouble(v)
        return if (n.inDec) Num.format(n.n.round(MathContext(10, RoundingMode.HALF_UP)), Num.EXACT_DIGITS) else Num.show(n)
    }

    fun root(ctx: Ctx, expr: String, lo: Double, hi: Double, x0: Double): Found {
        if (expr.isBlank()) return Found("No root here")
        val x = nearest(candidates({ y(ctx, expr, it) }, lo, hi), x0) ?: return Found("No root here")
        return Found("x = " + show(x, lo, hi), x, 0.0)
    }

    fun crossing(ctx: Ctx, lines: List<String>, lo: Double, hi: Double, x0: Double): Found {
        var best: Double? = null; var bestLine: String? = null
        for (i in lines.indices) for (j in i + 1 until lines.size) {
            val f = lines[i]; val g = lines[j]
            val x = nearest(candidates({ v -> val a = y(ctx, f, v); val b = y(ctx, g, v); if (a != null && b != null) a - b else null }, lo, hi), x0)
            if (x != null && (best == null || Math.abs(x - x0) < Math.abs(best - x0))) { best = x; bestLine = f }
        }
        val bx = best ?: return Found("No crossing here")
        val yv = y(ctx, bestLine!!, bx) ?: 0.0
        return Found("x = " + show(bx, lo, hi) + ", y = " + show(yv, lo, hi), bx, yv)
    }

    /** the line whose value at x0 is closest to y0 (a tap picks the line it's on) */
    fun nearestLine(ctx: Ctx, lines: List<String>, x0: Double, y0: Double): String? {
        var best: String? = null; var d = Double.MAX_VALUE
        for (l in lines) { val y = y(ctx, l, x0); val dd = if (y != null) Math.abs(y - y0) else Double.MAX_VALUE - 1; if (best == null || dd < d) { best = l; d = dd } }
        return best
    }

    /** a nice grid step for a span (1, 2 or 5 times a power of ten, about 8 lines) */
    fun gridStep(span: Double): Double {
        val raw = span / 8; val p = Math.pow(10.0, Math.floor(Math.log10(raw))); val m = raw / p
        return (if (m < 1.5) 1.0 else if (m < 3.5) 2.0 else if (m < 7.5) 5.0 else 10.0) * p
    }

    fun tick(v: Double, step: Double): String {
        if (Math.abs(v) < step * 1e-6) return "0"
        val pattern = if (Math.abs(v) >= 1e6 || Math.abs(v) < 1e-4) "0.##E0" else "0.######"
        return java.text.DecimalFormat(pattern, java.text.DecimalFormatSymbols(java.util.Locale.ROOT)).format(v)
    }
}
