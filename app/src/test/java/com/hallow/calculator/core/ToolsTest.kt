// Units, the game table, durations, dates, programmer mode, rates, the keypad, the history tape, the widget words and the Hub status.
package com.hallow.calculator.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneOffset

class UnitsTest {
    @Test fun tableLoads() {
        assertEquals(listOf("length", "mass", "temperature", "volume", "speed", "data", "time"), Units.table.cats)
        assertTrue(Units.table.units.size >= 55)
    }
    @Test fun caseRules() {
        assertEquals("Mbit", Units.find("Mb")!!.sym); assertEquals("MB", Units.find("MB")!!.sym); assertEquals("MB", Units.find("mb")!!.sym)
        assertEquals("bit", Units.find("b")!!.sym); assertEquals("B", Units.find("B")!!.sym); assertEquals("kbit", Units.find("Kb")!!.sym)
        assertEquals("kB", Units.find("KB")!!.sym); assertEquals("fl oz", Units.find("fl   oz")!!.sym); assertNull(Units.find("parsec"))
    }
    @Test fun temperatures() {
        fun c(v: String, a: String, b: String) = Units.show(Units.convert(BigDecimal(v), Units.find(a)!!, Units.find(b)!!), Units.find(b)!!)
        assertEquals("-40 °F", c("-40", "C", "F")); assertEquals("0 °C", c("32", "F", "C")); assertEquals("-273.15 °C", c("0", "K", "C"))
    }
    @Test fun mismatch() {
        val e = assertThrows(CalcError::class.java) { Units.convert(BigDecimal.ONE, Units.find("km")!!, Units.find("kg")!!) }
        assertEquals("Can't convert km to kg - length vs mass", e.message)
    }
}

class GamerTest {
    private val games = Gamer.parseGames(Units.resource("games.tsv"))
    @Test fun table() {
        assertEquals(0, BigDecimal("0.022").compareTo(games.first { it.id == "cs2" }.yaw))
        for (id in listOf("thefinals", "fortnite", "deltaforce")) assertNull(id, games.first { it.id == id }.yaw)
        assertEquals("approximate", games.first { it.id == "valorant" }.status)
    }
    @Test fun formulas() {
        assertEquals("1.1", Gamer.sensText(Gamer.newDpi(BigDecimal("2.2"), BigDecimal(400), BigDecimal(800))))
        assertEquals("0.6", Gamer.sensText(Gamer.sensFor(Gamer.cm360(BigDecimal("0.6"), BigDecimal("0.022"), BigDecimal(800)), BigDecimal("0.022"), BigDecimal(800))))
        assertEquals("16.667", Gamer.msText(Gamer.frameMs(BigDecimal(60))))
        assertEquals("43:18 (about 21:9)", Gamer.aspect(3440, 1440).text())
        assertEquals("8:5 (about 16:10)", Gamer.aspect(1920, 1200).text()); assertEquals("16:9", Gamer.aspect(3840, 2160).text())
        assertEquals("1:1", Gamer.aspect(1000, 1000).text())
        assertEquals(1920L to 1080L, Gamer.scale(2560, 1440, BigDecimal(75)))
        assertEquals("56.25", Num.fixed(Gamer.pixelPercent(BigDecimal(75)), 2))
        assertEquals("5.4", Gamer.gbText(Gamer.sizeFor(BigDecimal(6000), BigDecimal(2))))
        val e = assertThrows(CalcError::class.java) { Gamer.cm360(BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ONE) }
        assertEquals("Sensitivity has to be above 0", e.message)
    }
    @Test fun widgetWords() {
        val t = WidgetText.sens(SensFav("cs2", "1", "800", "valorant", "800"), games)
        assertEquals("Counter-Strike 2 1 at 800 DPI", t.title); assertEquals("Valorant 0.3143", t.result); assertEquals("51.95 cm/360", t.sub)
        assertEquals("No favourite yet", WidgetText.sens(null, games).result)
        assertEquals("Open to fix it", WidgetText.sens(SensFav("fortnite", "1", "800", "cs2", "800"), games).result)
        assertEquals("Call of Duty", WidgetText.short("Call of Duty (MW 2019 and later, legacy sensitivity)"))
    }
}

class DatesProgrammerTest {
    @Test fun dates() {
        val b = Dates.between(LocalDate.of(2024, 3, 31), LocalDate.of(2024, 1, 31))
        assertTrue(b.swapped); assertEquals("2 months", b.words()); assertEquals(60, b.totalDays)
        assertEquals("1 month", Dates.between(LocalDate.of(2024, 1, 31), LocalDate.of(2024, 2, 29)).words())
        assertEquals("Same day", Dates.between(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 1)).words())
        assertEquals(LocalDate.of(2025, 3, 15), Dates.add(LocalDate.of(2024, 1, 1), 1, 2, 2, 0))
        assertEquals("That date is out of range", assertThrows(CalcError::class.java) { Dates.add(LocalDate.of(9999, 12, 1), 0, 1, 0, 0) }.message)
        assertEquals("That isn't a date - type it like 2024-01-31", assertThrows(CalcError::class.java) { Dates.parse("2024-02-30") }.message)
        assertEquals(LocalDate.of(2024, 1, 5), Dates.parse("2024/1/5"))
    }
    @Test fun programmer() {
        assertEquals(255L, Programmer.eval("FF", 16)); assertEquals(10L, Programmer.eval("0b1010", 16))
        assertEquals("1010", Programmer.format(10, 2, 8)); assertEquals("FF", Programmer.format(-1, 16, 8)); assertEquals("377", Programmer.format(-1, 8, 8)); assertEquals("1 777 777", Programmer.format(0x7FFFF, 8, 64)); assertEquals(1L, Programmer.eval("7 % 3"))
        assertEquals("1", Programmer.format(Programmer.eval("1 << 64"), 10, 64))       // count modulo the word size
        assertEquals(-6L, Programmer.eval("5 nand 5")); assertEquals(-1L, Programmer.eval("not 0"))
        assertEquals(-6L, Programmer.eval("5 nor 0"))
        assertEquals("Can't divide by zero", assertThrows(CalcError::class.java) { Programmer.eval("1 / 0") }.message)
        assertEquals("Too many closing brackets", assertThrows(CalcError::class.java) { Programmer.eval("(1+2))") }.message)
        assertEquals(1L, Programmer.flip(0, 0, 8)); assertEquals(-128L, Programmer.flip(0, 7, 8))
        assertEquals(0x7FL, Programmer.wrap(0x17F, 8))
    }
}

class RatesTest {
    private val xml = """<?xml version="1.0" encoding="UTF-8"?><gesmes:Envelope xmlns:gesmes="http://www.gesmes.org/xml/2002-08-01"><Cube><Cube time='2026-12-02'>
        <Cube currency='USD' rate='1.0812'/><Cube currency='JPY' rate='161.23'/><Cube currency='GBP' rate='0.8512'/></Cube></Cube></gesmes:Envelope>"""
    @Test fun parse() {
        val r = Rates.parse(xml)!!
        assertEquals("2026-12-02", r.date); assertEquals(listOf("EUR", "GBP", "JPY", "USD"), r.codes)
        assertNull(Rates.parse("<html>captive portal</html>")); assertNull(Rates.parse("<Cube time='2026-12-02'></Cube>")); assertNull(Rates.parse(null))
    }
    @Test fun settingsKeepRatesAndFetchOncePerDay() {
        val s = Settings(MemoryKv())
        assertFalse(s.currency); assertNull(s.rates()); assertFalse(s.ratesDue(0))
        s.currency = true; assertFalse("rates you type never fetch", s.ratesDue(0)); s.ratesSource = "ecb"; assertTrue(s.ratesDue(0))
        val noon = LocalDate.of(2026, 12, 2).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        s.ratesTried = noon; s.ratesXml = xml
        assertFalse(s.ratesDue(noon + 3600_000, ZoneOffset.UTC)); assertTrue(s.ratesDue(noon + 13 * 3600_000L, ZoneOffset.UTC))
        assertEquals("2026-12-02", s.rates()!!.date)
        s.currencyOff(); assertNull(s.rates()); assertNull(s.ratesXml)
    }
}

class KeypadHistoryTest {
    private fun keys(vararg k: String): String { var s = Keypad.State(); for (x in k) s = Keypad.press(s, x); return s.line }
    @Test fun keypad() {
        assertEquals("12+3", keys("1", "2", "+", "3"))
        assertEquals("5×3", keys("5", "+", "×", "3"))
        assertEquals("5×−3", keys("5", "×", "−", "3"))
        assertEquals("0.5", keys(".", "5")); assertEquals("1.5", keys("1", ".", ".", "5"))
        assertEquals("", keys("sin", "⌫"))
        assertEquals("√(9", keys("√", "9"))
        assertEquals("−12", keys("1", "2", "±")); assertEquals("12", keys("1", "2", "±", "±"))
        assertEquals(2, Keypad.open("((1+2"))
        assertEquals("3", Engine.eval(keys("√", "9"))!!.text)
        assertEquals("1÷(4)", keys("4", "1/x"))
    }
    @Test fun history() {
        val s = Settings(MemoryKv())
        repeat(205) { s.addHistory(History.Entry("1+$it", "${it + 1}", it.toLong())) }
        assertEquals(200, s.history().size); assertEquals("1+204", s.history()[0].expr)
        s.addHistory(History.Entry("1+204", "205", 9)); assertEquals(200, s.history().size)
        s.addHistory(History.Entry("a\nb\u001Fc", "x", 1)); assertEquals("a b c", s.history()[0].expr)
        s.keepHistory = false; assertTrue(s.history().isEmpty()); s.addHistory(History.Entry("1", "1", 1)); assertTrue(s.history().isEmpty())
    }
    @Test fun memoryAndAns() {
        val s = Settings(MemoryKv()); s.mem = BigDecimal("2.5"); s.ans = BigDecimal("7")
        assertEquals("9.5", Engine.eval("mem + ans", Ctx(ans = s.ans, mem = s.mem))!!.text)
    }
}

class HubStatusTest {
    private val now = 1764633600000L
    @Test fun columnsAndContract() {
        assertEquals(listOf("state", "line", "updated_at", "contract"), HubStatus.COLUMNS.toList())
        val v = HubStatus.of(Settings(MemoryKv()), now).values()
        assertEquals(4, v.size); assertTrue(v[2] is Long); assertEquals(1, v[3])
    }
    @Test fun ready() {
        val s = Settings(MemoryKv())
        s.addHistory(History.Entry("1234*5678", "7006652", now))
        assertEquals("ok: Ready", HubStatus.of(s, now).toString())
        s.currency = true; s.ratesSource = "ecb"; assertEquals("ok: Ready - currency rates not fetched yet", HubStatus.of(s, now).toString())
        s.ratesXml = "<Cube time='2026-12-02'><Cube currency='USD' rate='1.08'/></Cube>"; s.ratesFetched = now - 5
        assertEquals("ok: Ready - currency rates from 2 Dec", HubStatus.of(s, now).toString()); assertEquals(now - 5, HubStatus.of(s, now).updatedAt)
        for (l in listOf(HubStatus.of(s, now).line, HubStatus.of(Settings(MemoryKv()), now).line)) {
            assertTrue(l.length <= HubStatus.MAX_LINE); assertFalse(l.contains("1234")); assertFalse(l.contains("7006652"))
        }
    }
    @Test(expected = IllegalArgumentException::class) fun onlyTheContractsStates() { HubStatus.Row("broken", "x", now) }
}

/** the app's copies of the shared files stay identical to the PC's (when C:\Users\<you>\HallowCalculator is there) */
class SharedFilesSyncTest {
    private val pc = System.getProperty("hallow.calculator.pc")?.let { File(it) }
    private fun same(pcPath: String, ours: File) {
        val f = pc?.resolve(pcPath)
        if (f == null || !f.isFile) { println("SKIPPED: no PC copy of $pcPath"); return }
        assertTrue("$ours differs from the PC's $pcPath - copy it over", f.readBytes().contentEquals(ours.readBytes()))
    }
    @Test fun units() = same("data/units.tsv", File("src/main/resources/data/units.tsv"))
    @Test fun games() = same("data/games.tsv", File("src/main/resources/data/games.tsv"))
    @Test fun engineRules() = same("docs/ENGINE.md", File("../docs/ENGINE.md"))
}
