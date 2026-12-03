// The engine beyond the shared list: ans and mem, DEG / RAD, approximate vs exact, errors, conversions, durations and resolution forms.
package com.hallow.calculator.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class EngineTest {
    private fun e(s: String, ctx: Ctx = Ctx()) = try { Engine.eval(s, ctx)?.text } catch (x: CalcError) { "error: " + x.message }

    @Test fun emptyIsNoResult() { assertNull(Engine.eval("   ")); assertNull(Engine.eval("")) }
    @Test fun ansAndMem() {
        val c = Ctx(ans = BigDecimal("12.5"), mem = BigDecimal(4))
        assertEquals("25", e("ans*2", c)); assertEquals("16.5", e("ans + mem", c)); assertEquals("8", e("2mem", c))
    }
    @Test fun radians() {
        val r = Ctx(degrees = false)
        assertEquals("0", e("sin(pi)", r)); assertEquals("1", e("cos(0)", r)); assertEquals("1.5707963267949", e("asin(1)", r))
    }
    @Test fun exactAndApproximate() {
        assertEquals("0.66666666666666666667", e("2/3"))          // exact: 20 digits
        assertEquals("1.4142135623731", e("sqrt(2)"))              // approximate: 15
        assertEquals("1.26765060022823e+30", e("2^100"))
        assertEquals("6.28318530717959", e("tau"))
        assertEquals("1e-10", e("1/10000000000"))
        assertEquals("0", e("5-5"))
        assertEquals("2.05", e("round(2.45)+0.05"))
        assertEquals("-3", e("round(-2.5)"))
    }
    @Test fun moreErrors() {
        assertEquals("error: sin needs brackets, like sin(30)", e("sin 30"))
        assertEquals("error: Unexpected ','", e("1,23"))
        assertEquals("error: Unexpected '2'", e("1 2"))
        assertEquals("error: 'of' needs a percent before it, like 12% of 84", e("12 of 84"))
        assertEquals("error: That power isn't a real number", e("(-8)^0.5"))
        assertEquals("error: log needs a number above 0", e("ln(0)"))
        assertEquals("error: asin / acos need a number from -1 to 1", e("acos(2)"))
        assertEquals("error: Unexpected ')'", e("2*)"))
    }
    @Test fun naturalForms() {
        assertEquals("2 * 50% of 10", "10", e("2 * 50% of 10"))
        assertEquals("11.08", e("12% of 84 + 1"))
        assertEquals("12", e("3x4"))
        assertEquals("6", e("(2)x(3)"))
        assertEquals("2.5 m", e("250 cm to m"))
        assertEquals("120 s", e("2m in s"))                      // a duration first: m is minutes there
        assertEquals("1d 1h", e("25h"))
        assertEquals("-30m", e("30m - 1h"))
        assertEquals("0s", e("1h - 60m"))
        assertEquals("1.5s", e("1500ms"))
        assertEquals("error: Unknown unit 'parsecs'", e("5 km in parsecs"))
        assertEquals("error: Unknown unit 'xyz'", e("5 xyz in km"))
        assertEquals("0.25 m", e("(1+4) * 5 cm in m"))
        assertEquals("1440 × 810", e("1920x1080 at 75%"))
    }
    @Test fun currencyOffAndOn() {
        assertEquals("error: Currency is off - turn it on in Settings", e("100 usd in eur"))
        val c = Ctx(rates = Rates("2026-12-02", mapOf("USD" to BigDecimal("1.08"), "GBP" to BigDecimal("0.85"))))
        assertEquals("92.59 EUR", e("100 usd in eur", c))
        assertEquals("error: Can't convert km to EUR - length vs currency", e("5 km in eur", c))
    }
    @Test fun ansFromAnswers() {
        assertEquals(0, BigDecimal(12000).compareTo(Engine.eval("3h 20m in min")!!.value)); assertEquals("200 min", Engine.eval("3h 20m in min")!!.text)
        assertNull(Engine.eval("1920x1080 at 150%")!!.value)
        assertEquals(0, BigDecimal("3.106855961").compareTo(Engine.eval("5 km in miles")!!.value))
    }
    @Test fun fastEnough() {
        val t = System.nanoTime(); repeat(2000) { Engine.eval("sin(30)+2^10*(3+4)/7 mod 5") }
        assertTrue((System.nanoTime() - t) / 1_000_000 < 3000)
    }
}
