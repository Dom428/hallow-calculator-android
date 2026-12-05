// Hallow Calculator for Android 1.1 tests - named values, the history's pins and search, digit grouping, unsigned programmer mode, workdays
// and age, graphs and currency from rates you type (with the Model the screens use). Made-up data in memory; nothing touches the network.
package com.hallow.calculator.core

import com.hallow.calculator.RatesFetch
import com.hallow.calculator.ui.Model
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class V11Test {
    private var clock = 1_764_900_000_000L
    private fun model(s: Settings = Settings(MemoryKv())) = Model(s, emptyList(), { clock++ }, { LocalDate.of(2026, 12, 5) })
    private fun enter(m: Model, line: String): String? { m.line = line; m.equals(); return m.error?.let { "error: $it" } ?: m.result }
    private fun err(f: () -> Any?): String? = try { f(); null } catch (e: CalcError) { e.message }

    // ---------------------------------------------------------------- named values
    @Test fun namesAreKeptWhenEnteredOnly() {
        val m = model()
        m.line = "rent = 1450"
        assertEquals("the preview shows the value", "1450", m.preview)
        assertTrue("a preview doesn't keep it", m.vars.isEmpty())
        m.equals()
        assertEquals("1450", m.result)
        assertEquals("17400", enter(m, "RENT * 12"))
        assertEquals("rent = 1450", m.history[1].expr)
        assertEquals("1595", enter(m, "Rent + 10%"))
    }

    @Test fun namesRules() {
        val m = model()
        assertEquals("3", enter(m, "rent_b = 3"))
        assertEquals("error: Unexpected '='", enter(m, "rent_b2 = 3"))
        assertEquals("error: 'sin' is a built-in name - pick another", enter(m, "sin = 2"))
        assertEquals("error: 'ans' is a built-in name - pick another", enter(m, "ans = 2"))
        assertEquals("error: 'e' is a built-in name - pick another", enter(m, "e = 5"))
        assertEquals("error: Unexpected '='", enter(m, "a = 1 = 2"))
        assertEquals("error: A name can be at most 24 letters", enter(m, "abcdefghijklmnopqrstuvwxyz = 1"))
        assertEquals("1h 30m", enter(m, "t = 1h 30m"))
        assertEquals("5400", Num.show(m.vars.getValue("t")))
        assertEquals("error: Only a number can be kept in a name", enter(m, "r = 1920x1080 at 50%"))
        assertEquals("error: Unknown name 'nope'", enter(m, "nope + 1"))
        assertEquals("6", enter(m, "2x3"))   // outside a graph x is still "times"
    }

    @Test fun atMostAHundredNames() {
        val vars = HashMap<String, Value>()
        for (i in 0 until Names.MAX) vars["n" + ('a' + i % 26) + "z".repeat(i / 26)] = Num.exact(BigDecimal(i))
        assertEquals(100, vars.size)
        assertEquals("You can keep up to 100 names - forget one first", err { Engine.eval("another = 1", Ctx(vars = vars)) })
        assertEquals("1", Engine.eval("na = 1", Ctx(vars = vars))!!.text)   // an existing name can still change
    }

    @Test fun namesAreSavedWithTheHistory() {
        val kv = MemoryKv(); val s = Settings(kv)
        val m = model(s); enter(m, "rent = 1450"); enter(m, "tax = 0.2")
        val again = model(Settings(kv))
        assertEquals(2, again.vars.size)
        assertEquals("1740", enter(again, "rent*(1+tax)"))
        again.forgetName("tax")
        assertEquals(setOf("rent"), model(Settings(kv)).vars.keys)
        s.keepHistory = false
        assertNull("keep a history off removes the names", kv.str("names"))
        assertTrue(model(Settings(kv)).vars.isEmpty())
        assertEquals("a built-in name isn't read back", setOf("ok"), Names.decode(Names.encode(mapOf("pi" to Num.exact(BigDecimal.ONE), "ok" to Num.exact(BigDecimal.TEN)))).keys)
    }

    // ---------------------------------------------------------------- pins and search
    @Test fun pinsAndSearch() {
        val s = Settings(MemoryKv()); val m = model(s)
        enter(m, "1234567+1"); enter(m, "12% of 84"); enter(m, "5 km in miles")
        m.togglePin(m.history.first { it.expr == "1234567+1" })
        assertEquals("1234567+1", History.ordered(m.history)[0].expr)
        assertTrue(model(s).history.first { it.expr == "1234567+1" }.pinned)
        assertEquals(1, History.search(m.history, "KM").size)
        assertEquals(1, History.search(m.history, "1,234,568").size)
        assertEquals(1, History.search(m.history, " 1234568 ").size)
        assertEquals(3, History.search(m.history, "").size)
        assertEquals(0, History.search(m.history, "nothing").size)
        for (i in 0 until 250) enter(m, "$i+1")
        assertEquals("the 200 counts unpinned lines; the pin stays", 201, m.history.size)
        assertTrue(m.history.any { it.expr == "1234567+1" && it.pinned })
        m.clearHistory()
        assertEquals("clearing keeps the pinned line", 1, m.history.size)
        m.undoClear()
        assertEquals(201, m.history.size)
        assertEquals("249+1", m.history[0].expr)
        m.togglePin(m.history.first { it.pinned })
        assertEquals("unpinning puts it back under the 200", 200, m.history.size)
    }

    @Test fun historyFromVersion10StillReads() {
        val kv = MemoryKv(); kv.put("history", "1+1\u001F2\u001F100\n2+2\u001F4\u001F99")
        val h = Settings(kv).history()
        assertEquals(2, h.size); assertFalse(h[0].pinned)
        val e = History.Entry("a", "b", 5, true, 7)
        assertEquals(listOf(e), History.decode(History.encode(listOf(e))))
    }

    @Test fun atMostFiftyPins() {
        val m = model()
        for (i in 0 until 52) enter(m, "$i*2")
        for (e in m.history.take(51)) m.togglePin(m.history.first { it.expr == e.expr })
        assertEquals(50, m.history.count { it.pinned })
        assertEquals("You can pin up to 50 lines - unpin one first", m.toast)
    }

    // ---------------------------------------------------------------- grouping
    @Test fun groupingInTheBox() {
        val m = model()
        assertEquals("1234567", m.shown("1234567"))
        m.setGrouping(true)
        assertEquals("1,234,567.5+2", m.shown("1234567.5+2"))
        assertEquals("1234568", enter(m, "1,234,567+1"))
        assertEquals("the history keeps the plain line", "1234567+1", m.history[0].expr)
        assertEquals("1,234,568", m.shown(m.result!!))
        assertEquals("1234567+1", Grouping.plain("1,234,567+1"))
        // the caret stays after the same digit: "12345|" -> "12,345|", "1|2345" -> "1|2,345"
        assertEquals(6, Grouping.caret("12345", 5, "12,345"))
        assertEquals(1, Grouping.caret("12345", 1, "12,345"))
        assertEquals(3, Grouping.caret("12,345", 4, "12345"))
        assertTrue(Settings(MemoryKv()).groupDigits.not())
    }

    // ---------------------------------------------------------------- programmer
    @Test fun unsignedProgrammer() {
        val m = model(); m.chooseMode("programmer"); m.setBits(8)
        m.progLine = "0 - 1"; m.progKey("=")
        assertEquals("-1", Programmer.format(m.progValue!!, 10, 8))
        m.setUnsigned(true)
        assertEquals("the bits stay, read unsigned", "255", Programmer.format(m.progNow!!, 10, 8, true))
        assertEquals("FF", Programmer.format(m.progNow!!, 16, 8, true))
        m.setUnsigned(false)
        assertEquals("-1", Programmer.format(m.progNow!!, 10, 8))
        assertEquals("Number too big", err { Programmer.eval("9223372036854775809") })
        assertEquals("Number too big", err { Programmer.eval("0x1FFFFFFFFFFFFFFFF", 10, 64, true) })
        assertEquals("FFFF FFFF FFFF FFFF", Programmer.format(Programmer.eval("0xFFFFFFFFFFFFFFFF", 10, 64, false), 16, 64))
        assertEquals("128", Programmer.format(Programmer.eval("1 << 7", 10, 8, true), 10, 8, true))
        assertEquals("1", Programmer.format(Programmer.eval("255 >> 7", 10, 8, true), 10, 8, true))
        assertEquals("Can't divide by zero", err { Programmer.eval("5 / 0", 10, 8, true) })
        assertTrue(model().progUnsigned.not())
    }

    // ---------------------------------------------------------------- dates
    @Test fun workdaysAndAge() {
        val d = LocalDate.of(2024, 12, 27)
        assertEquals(LocalDate.of(2024, 12, 27), Dates11.addWorkdays(d, false, 0))
        assertEquals(LocalDate.of(2024, 12, 20), Dates11.addWorkdays(d, true, 5))
        assertEquals("Workdays has to be a whole number from 0 to 100000", err { Dates11.addWorkdays(d, false, 100001) })
        assertEquals("That date is out of range", err { Dates11.addWorkdays(LocalDate.of(9999, 12, 30), false, 5) })
        val a = Dates11.age(LocalDate.of(2000, 2, 29), LocalDate.of(2024, 2, 29))
        assertTrue(a.birthdayToday); assertEquals("24 years; birthday today", Dates11.ageText(a))
        assertEquals("0 days; birthday today", Dates11.ageText(Dates11.age(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 5))))
        val m = model(); m.ageBirth = "1990-05-15"
        assertEquals(13353L, m.age().getOrThrow().diff.totalDays)
        m.wdDate = "2024-12-27"; m.wdCount = "3"
        assertEquals(LocalDate.of(2025, 1, 1), m.workdays().getOrThrow())
        m.wdCount = "x"; assertTrue(m.workdays().isFailure)
        m.ageBirth = ""; assertEquals("Type a birth date, like 1990-05-15", m.age().exceptionOrNull()?.message)
    }

    // ---------------------------------------------------------------- graphs
    @Test fun graphOnTheModel() {
        val s = Settings(MemoryKv()); val m = model(s)
        assertEquals(listOf("x^2 - 2", "x/2 + 1"), m.graphLines)
        m.setGraphTapMode("roots"); m.graphFind(1.0, 0.0)
        assertEquals("x = 1.414213562", m.graphFound!!.text)
        m.setGraphTapMode("crossings"); m.graphFind(2.0, 2.0)
        assertEquals("x = 2, y = 2", m.graphFound!!.text)
        assertEquals("crossings", model(s).graphTap)
        m.addGraphLine(); m.setGraphLine(2, "y = 4sin(30x)"); m.addGraphLine(); m.addGraphLine()
        assertEquals("at most four lines", 4, m.graphLines.size)
        assertEquals(listOf("x^2 - 2", "x/2 + 1", "4sin(30x)"), m.graphExprs())
        assertEquals("y = 4sin(30x)", model(s).graphLines[2])
        m.graphZoom(0.5); assertEquals(-5.0, m.graphLo, 1e-9); assertEquals(5.0, m.graphHi, 1e-9)
        m.graphPan(1.0, 2.0); assertEquals(-4.0, m.graphLo, 1e-9); assertEquals(2.0, m.graphYMid, 1e-9)
        m.graphReset(); assertEquals(-10.0, m.graphLo, 1e-9); assertNull(m.graphFound)
        // kept names work in a graph line; a bad line says why
        enter(m, "k = 3")
        assertEquals("x = 3", Plot.root(m.ctx(), "x - k", -10.0, 10.0, 2.0).text)
        assertEquals("Unknown name 'nope'", Plot.problem(m.ctx(), "nope * x"))
        assertNull(Plot.problem(m.ctx(), "sqrt(x)"))
        assertEquals("No root here", Plot.root(m.ctx(), "", -10.0, 10.0, 0.0).text)
        assertEquals("2", Plot.tick(2.0, 1.0)); assertEquals(2.0, Plot.gridStep(20.0), 1e-12)
    }

    // ---------------------------------------------------------------- currency you type
    @Test fun ratesYouType() {
        assertEquals("Line 2 isn't a rate - type it like USD 1.08", Rates.parseTyped("EUR", "USD 1.08\nhello", "2026-12-05").second)
        assertEquals("Line 1 isn't a rate - type it like USD 1.08", Rates.parseTyped("EUR", "USD 0", "2026-12-05").second)
        assertEquals("The base has to be a 3-letter code, like EUR", Rates.parseTyped("EU", "USD 1", "2026-12-05").second)
        assertEquals("Type at least one rate, like USD 1.08", Rates.parseTyped("EUR", "# nothing\n\n", "2026-12-05").second)
        val r = Rates.parseTyped("eur", "USD 1.08\r\nGBP: 0.85\nJPY = 160\nCHF\t.95\n# a note", "2026-12-05").first!!
        assertEquals(listOf("CHF", "EUR", "GBP", "JPY", "USD"), r.codes)
        assertEquals("108.00 USD", Engine.eval("100 EUR in USD", Ctx(rates = r))!!.text)

        val kv = MemoryKv(); val s = Settings(kv)
        assertEquals("a new start types its rates", "mine", s.ratesSource)
        s.currency = true
        val m = model(s)
        assertEquals("error: No exchange rates yet - type them in Convert > Currency", enter(m, "100 usd in eur"))
        assertFalse("rates you type never fetch", RatesFetch.ifDue(s, force = true))
        assertNull(s.ratesTried)
        m.myText = "USD 1.08\nbad line"; assertEquals("Line 2 isn't a rate - type it like USD 1.08", m.saveMyRates())
        assertNull(s.myRates())
        m.myText = "USD 1.08\nGBP 0.85"; assertNull(m.saveMyRates())
        assertEquals("92.59 EUR", enter(m, "100 usd in eur"))
        assertEquals("Your rates (1 EUR), saved 2026-12-05", m.ratesLine())
        assertEquals("Ready - currency rates you typed", HubStatus.of(s, 0).line)
        m.setCat(Rates.CAT); assertEquals(listOf("EUR", "GBP", "USD"), m.units(Rates.CAT).map { it.sym })
        assertEquals("108.00 USD", m.unitOf("USD")!!.let { m.convValue = "100"; m.convFrom = "EUR"; m.converted(it) })

        // someone who had currency on in 1.0 keeps the ECB
        val old = MemoryKv(); old.put("currency", 1L)
        assertEquals("ecb", Settings(old).ratesSource)
        assertTrue(Settings(old).ratesDue(0))
        assertNotNull(Settings(MemoryKv()).let { it.currency = true; HubStatus.of(it, 0).line })
        assertEquals("Ready - no currency rates typed yet", Settings(MemoryKv()).let { it.currency = true; HubStatus.of(it, 0).line })
    }
}
