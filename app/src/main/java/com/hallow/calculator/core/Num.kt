// Hallow Calculator for Android - numbers, as the shared engine rules say (docs/ENGINE.md section 1, a copy of the PC Hallow Calculator's)
// and as the PC's Engine.cs does them:
//  - decimal arithmetic (BigDecimal, 34 significant digits - at least the 28 the rules ask for), so 0.1 + 0.2 is exactly 0.3;
//  - a value is EXACT or APPROXIMATE (a function needed a double, or one of the constants pi / e / tau); approximate values keep doing
//    decimal maths, they're only shown to 15 digits. Past the PC's decimal range (about 7.9e28) or below 1e-27 a value is a double;
//  - a double comes back as a decimal rounded to 15 significant digits (sin(30) = 0.5) when it fits in the decimal range;
//  - shown: exact results to 20 significant digits (half away from zero), approximate ones to 15; trailing zeros dropped;
//    scientific (1.26765060022823e+30) from 1e21 up and below 1e-9; never "-0".
package com.hallow.calculator.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** a calculation that can't be done, with the exact words of the shared rules */
class CalcError(message: String) : Exception(message)

/** a number: a decimal [n] (exact, or approximate when [approx]), or - when [f] isn't null - a double outside the decimal range */
data class Value(val n: BigDecimal, val approx: Boolean = false, val f: Double? = null) {
    val inDec get() = f == null
    val d: Double get() = f ?: n.toDouble()
    val sign: Int get() = if (f != null) Math.signum(f).toInt() else n.signum()
    val isZero get() = sign == 0
    val isWhole get() = if (f != null) !f.isInfinite() && f == Math.floor(f) else Num.isWhole(n)
}

object Num {
    val MC: MathContext = MathContext.DECIMAL128
    /** the PC's System.Decimal range */
    val DEC_MAX = BigDecimal("79228162514264337593543950335")
    private val DEC_MIN = BigDecimal("1E-28")
    const val EXACT_DIGITS = 20
    const val APPROX_DIGITS = 15
    val HUNDRED = BigDecimal(100)
    /** the constants to 28 digits, as the PC (approximate values) */
    val PI = BigDecimal("3.1415926535897932384626433833")
    val E = BigDecimal("2.7182818284590452353602874714")
    private val SCI_HIGH = BigDecimal("1E21")
    private val SCI_LOW = BigDecimal("1E-9")

    fun exact(n: BigDecimal) = Value(n, false)

    /** a double -> a value: a 15-digit decimal when 1e-27 <= |f| < 7.9e28, else it stays a double */
    fun fromDouble(f: Double): Value {
        if (f.isNaN()) throw CalcError("That isn't a real number")
        if (f.isInfinite()) throw CalcError("Number too big")
        val a = Math.abs(f)
        if (a == 0.0) return Value(BigDecimal.ZERO, true)
        if (a < 7.9e28 && a >= 1e-27) return Value(BigDecimal(f).round(MathContext(APPROX_DIGITS, RoundingMode.HALF_EVEN)), true)
        return Value(BigDecimal.ZERO, true, f)
    }

    fun isWhole(x: BigDecimal) = x.signum() == 0 || x.stripTrailingZeros().scale() <= 0

    /** a decimal result when it stays in the decimal range (a non-zero result that underflows past 1e-28 counts as out), else the double */
    private inline fun op(a: Value, b: Value, dec: (BigDecimal, BigDecimal) -> BigDecimal, dbl: (Double, Double) -> Double): Value {
        if (a.inDec && b.inDec) {
            val r = dec(a.n, b.n)
            if (r.abs() <= DEC_MAX && (r.signum() == 0 || r.abs() >= DEC_MIN)) return Value(r, a.approx || b.approx)
        }
        return fromDouble(dbl(a.d, b.d))
    }

    fun add(a: Value, b: Value) = op(a, b, { x, y -> x.add(y, MC) }, { x, y -> x + y })
    fun sub(a: Value, b: Value) = op(a, b, { x, y -> x.subtract(y, MC) }, { x, y -> x - y })
    fun mul(a: Value, b: Value) = op(a, b, { x, y -> x.multiply(y, MC) }, { x, y -> x * y })
    fun div(a: Value, b: Value): Value {
        if (b.isZero) throw CalcError("Can't divide by zero")
        return op(a, b, { x, y -> x.divide(y, MC) }, { x, y -> x / y })
    }
    /** the sign of the left side, like C#'s % (-7 mod 3 = -1) */
    fun mod(a: Value, b: Value): Value {
        if (b.isZero) throw CalcError("Can't divide by zero")
        return if (a.inDec && b.inDec) Value(a.n.remainder(b.n, MC), a.approx || b.approx) else fromDouble(a.d % b.d)
    }
    fun neg(a: Value) = if (a.inDec) Value(a.n.negate(), a.approx) else fromDouble(-a.f!!)
    fun pct(a: Value) = div(a, exact(HUNDRED))

    fun pow(a: Value, b: Value): Value {
        if (b.inDec && isWhole(b.n) && b.n.abs() <= BigDecimal(1000) && a.inDec) {
            if (a.n.signum() == 0) {
                if (b.n.signum() == 0) return exact(BigDecimal.ONE)
                if (b.n.signum() < 0) throw CalcError("Can't divide by zero")
                return Value(BigDecimal.ZERO, a.approx)
            }
            val n = b.n.toInt()
            // a quick size check so 10^1000 never builds a huge number: past the decimal range the double does it
            val mag = Math.abs(n) * Math.log10(a.n.abs().toDouble())
            if (mag < 29.5) {
                var r = a.n.pow(Math.abs(n), MC)
                if (n < 0) r = BigDecimal.ONE.divide(r, MC)
                if (r.signum() != 0 && r.abs() <= DEC_MAX && r.abs() >= DEC_MIN) return Value(r, a.approx || b.approx)
            }
        }
        val ad = a.d; val bd = b.d
        if (ad < 0 && bd != Math.floor(bd)) throw CalcError("That power isn't a real number")
        if (ad == 0.0 && bd < 0) throw CalcError("Can't divide by zero")
        return fromDouble(Math.pow(ad, bd))
    }

    fun factorial(x: Value): Value {
        if (!x.isWhole || x.sign < 0 || x.d > 170) throw CalcError("Factorial needs a whole number from 0 to 170")
        val k = x.d.toInt()
        if (k <= 27) { var r = BigDecimal.ONE; for (i in 2..k) r = r.multiply(BigDecimal(i)); return Value(r, x.approx) }
        var f = 1.0; for (i in 2..k) f *= i
        return fromDouble(f)
    }

    /** sqrt / cbrt: exact when the 15-digit root squared (cubed) gives back the exact input */
    fun root(x: Value, cube: Boolean): Value {
        if (!cube && x.sign < 0) throw CalcError("Square root of a negative number")
        val v = x.d
        val r = fromDouble(if (cube) Math.signum(v) * Math.pow(Math.abs(v), 1.0 / 3) else Math.sqrt(v))
        if (x.inDec && !x.approx && r.inDec && r.n.pow(if (cube) 3 else 2).compareTo(x.n) == 0) return exact(r.n)
        return r
    }

    /** ln / log / log2 - all say "log needs a number above 0", as the PC */
    fun log(fn: String, x: Value): Value {
        if (x.sign <= 0) throw CalcError("log needs a number above 0")
        val v = x.d
        return fromDouble(when (fn) { "ln" -> Math.log(v); "log" -> Math.log10(v); else -> Math.log(v) / Math.log(2.0) })
    }

    /** sin / cos / tan; in degrees, multiples of 90 are exact and tan(90) is an error. |result| under 1e-15 is 0 */
    fun trig(f: String, x: Value, degrees: Boolean): Value {
        val rad: Double
        if (degrees) {
            if (x.inDec) {
                var r = x.n.remainder(BigDecimal(360)); if (r.signum() < 0) r = r.add(BigDecimal(360))
                if (r.remainder(BigDecimal(90)).signum() == 0) {
                    val q = r.divide(BigDecimal(90)).toInt()
                    return exact(when (f) {
                        "sin" -> BigDecimal(intArrayOf(0, 1, 0, -1)[q])
                        "cos" -> BigDecimal(intArrayOf(1, 0, -1, 0)[q])
                        else -> if (q % 2 == 1) throw CalcError("tan isn't defined there") else BigDecimal.ZERO
                    })
                }
                rad = r.toDouble() * Math.PI / 180
            } else rad = (x.f!! % 360) * Math.PI / 180
        } else rad = x.d
        var v = when (f) { "sin" -> Math.sin(rad); "cos" -> Math.cos(rad); else -> Math.tan(rad) }
        if (Math.abs(v) < 1e-15) v = 0.0
        return fromDouble(v)
    }

    fun atrig(f: String, x: Value, degrees: Boolean): Value {
        val v = x.d
        if (f != "atan" && (v < -1 || v > 1)) throw CalcError("asin / acos need a number from -1 to 1")
        val r = when (f) { "asin" -> Math.asin(v); "acos" -> Math.acos(v); else -> Math.atan(v) }
        return fromDouble(if (degrees) r * 180 / Math.PI else r)
    }

    /** a value as the result box shows it */
    fun show(v: Value): String {
        if (!v.inDec) return sci(BigDecimal(v.f!!))
        return format(v.n, if (v.approx) APPROX_DIGITS else EXACT_DIGITS)
    }

    /** [digits] significant digits half away from zero, no trailing zeros, scientific from 1e21 and under 1e-9 (mantissa up to 15 digits) */
    fun format(x: BigDecimal, digits: Int): String {
        if (x.signum() == 0) return "0"
        val r = x.round(MathContext(digits, RoundingMode.HALF_UP))
        if (r.signum() == 0) return "0"
        val a = r.abs()
        if (a >= SCI_HIGH || a < SCI_LOW) return sci(r)
        return r.stripTrailingZeros().toPlainString()
    }

    /** "2.65252859812191e+32": a mantissa of up to 15 significant digits */
    private fun sci(x: BigDecimal): String {
        val r = x.round(MathContext(APPROX_DIGITS, RoundingMode.HALF_EVEN)).stripTrailingZeros()
        val exp = r.precision() - r.scale() - 1
        val mant = r.movePointLeft(exp).stripTrailingZeros()
        return mant.toPlainString() + "e" + (if (exp >= 0) "+" else "-") + Math.abs(exp)
    }

    /** "1234567.5" -> "1,234,567.5" (history and the widget may group digits for reading; the result box never does) */
    fun group(plain: String): String {
        if (plain.contains('e')) return plain
        val neg = plain.startsWith("-"); val s = if (neg) plain.substring(1) else plain
        val dot = s.indexOf('.'); val whole = if (dot < 0) s else s.substring(0, dot); val frac = if (dot < 0) "" else s.substring(dot)
        if (whole.isEmpty() || !whole.all { it.isDigit() }) return plain
        val sb = StringBuilder()
        for ((i, c) in whole.withIndex()) { if (i > 0 && (whole.length - i) % 3 == 0) sb.append(','); sb.append(c) }
        return (if (neg) "-" else "") + sb + frac
    }

    /** a tool's answer rounded to [dp] decimal places (half away from zero), trailing zeros dropped */
    fun fixed(x: BigDecimal, dp: Int): String {
        val r = x.setScale(dp, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (r.signum() == 0) "0" else r.toPlainString()
    }
}
