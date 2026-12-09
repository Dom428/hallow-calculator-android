// 1.3: how long the calculator's own work takes on the JVM with everything full: the whole ECB rates table on, 200 history lines plus
// 50 pinned, 30 kept names. One key press redraws the box and works out the answer under the line (preview); "=" adds a history line;
// the History page searches the tape. The numbers go to the test's output (and build/speed.txt) to compare versions; the only hard
// limit is a generous one so a slow machine never fails it. Made-up sums and rates only.
package com.hallow.calculator.core

import com.hallow.calculator.ui.Model
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

class SpeedTest {
    private val codes = listOf("USD", "JPY", "BGN", "CZK", "DKK", "GBP", "HUF", "PLN", "RON", "SEK", "CHF", "ISK", "NOK", "TRY", "AUD", "BRL", "CAD",
        "CNY", "HKD", "IDR", "ILS", "INR", "KRW", "MXN", "MYR", "NZD", "PHP", "SGD", "THB", "ZAR")
    private val xml = "<gesmes:Envelope><Cube><Cube time='2026-12-02'>" + codes.withIndex().joinToString("") { (i, c) -> "<Cube currency='$c' rate='${1.05 + i * 0.731}'/>" } + "</Cube></Cube></gesmes:Envelope>"
    private fun ms(times: Int, f: () -> kotlin.Unit): Double { val t0 = System.nanoTime(); repeat(times) { f() }; return (System.nanoTime() - t0) / 1e6 / times }

    private fun model(): Model {
        val s = Settings(MemoryKv())
        s.currency = true; s.ratesSource = "ecb"; s.ratesXml = xml; s.ratesFetched = 1; s.ratesTried = 1
        for (i in 0 until 250) s.addHistory(History.Entry("$i*12+7", "${i * 12 + 7}", 1_000L + i))
        s.names = (0 until 30).associate { "name$it" to Value(BigDecimal(it * 3 + 1)) }
        var t = 10_000L
        return Model(s, emptyList(), { t++ }, { LocalDate.of(2026, 12, 9) })
    }

    @Test fun keysAndHistory() {
        val m = model()
        fun press(): kotlin.Unit { m.line = "100 usd in eur + name7"; m.preview; m.line = "1920*1080/(16+9)"; m.preview }
        val first = ms(1) { press(); kotlin.Unit }
        repeat(200) { press() }
        val again = ms(300) { press(); kotlin.Unit }
        repeat(50) { History.search(m.history, "12").size }
        val search = ms(200) { History.search(m.history, "12").size; kotlin.Unit }
        val eq = ms(50) { m.line = "2+2"; m.equals(); kotlin.Unit }
        val line = "full calculator: first key %.2f ms, later keys %.3f ms each; history search %.3f ms; = %.3f ms".format(first, again, search, eq)
        println("SPEED $line")
        File("build").mkdirs(); File("build/speed.txt").appendText(line + "\n")
        assertTrue(line, again < 5_000)
    }
}

class RatesKeptTest {
    @Test fun aNewFileIsReadAgain() {
        val s = Settings(MemoryKv()); s.currency = true; s.ratesSource = "ecb"
        s.ratesXml = "<Cube><Cube time='2026-12-02'><Cube currency='USD' rate='1.08'/></Cube></Cube>"
        val a = s.rates()!!
        org.junit.Assert.assertSame(a, s.rates())                       // the same file: kept
        s.ratesXml = "<Cube><Cube time='2026-12-03'><Cube currency='USD' rate='1.10'/></Cube></Cube>"
        org.junit.Assert.assertEquals("2026-12-03", s.rates()!!.date)    // a new file: read again
        s.ratesXml = "<html>captive portal</html>"
        org.junit.Assert.assertNull(s.rates())                          // an unusable one: no rates, never the old ones
        s.ratesSource = "mine"; s.myRatesText = ""
        org.junit.Assert.assertNull(s.rates())
    }
}
