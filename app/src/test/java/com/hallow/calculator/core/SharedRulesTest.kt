// The shared engine rules' test cases (docs/ENGINE.md "Test cases" - the same list the PC Hallow Calculator's tests run), read from the
// PC's own docs\ENGINE.md when C:\Users\<you>\HallowCalculator is there (hallow.calculator.pc), else from this repo's copy. Every block:
// the 68 expressions, the gamer tools, programmer, dates and currency (with the rules' test rates).
package com.hallow.calculator.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

class SharedRulesTest {
    private val pc = System.getProperty("hallow.calculator.pc")?.let { File(it) }
    private val doc: String by lazy {
        val f = pc?.resolve("docs/ENGINE.md")?.takeIf { it.isFile } ?: File("../docs/ENGINE.md")
        f.readText()
    }
    /** the code blocks after "## Test cases", in order: expressions, gamer, programmer, dates, currency */
    private val blocks: List<List<String>> by lazy {
        val tail = doc.substringAfter("## Test cases")
        Regex("```\\s*\\n(.*?)```", RegexOption.DOT_MATCHES_ALL).findAll(tail).map { b -> b.groupValues[1].lines().filter { it.isNotBlank() } }.toList()
    }
    private fun split(line: String): Pair<String, String> { val i = line.lastIndexOf("->"); return line.substring(0, i).trim() to line.substring(i + 2).trim() }
    private val games by lazy { Gamer.parseGames(Units.resource("games.tsv")) }
    private fun yaw(name: String): BigDecimal = games.first { it.name.equals(name, true) || it.id.equals(name, true) || it.name.startsWith(name, true) }.yaw!!

    @Test fun theSixtyEightExpressions() {
        val lines = blocks[0]
        assertEquals("the rules list 68 expressions", 68, lines.size)
        val fails = ArrayList<String>()
        for (l in lines) {
            val (input, want) = split(l)
            val got = try { Engine.eval(input, Ctx())?.text ?: "(nothing)" } catch (e: CalcError) { "error: " + e.message }
            if (got != want) fails += "$input: want [$want] got [$got]"
        }
        assertTrue(fails.joinToString("\n"), fails.isEmpty())
    }

    @Test fun gamerTools() {
        val lines = blocks[1]; assertEquals(11, lines.size)
        for (l in lines) {
            val i = l.lastIndexOf("->"); val input = l.substring(0, i).trim(); val want = l.substring(i + 2).trim().replace(Regex("""\s+\(2 decimals.*\)$"""), "")
            val got: String = Regex("""^(\S+) sens ([\d.]+), (\d+) DPI$""").matchEntire(input)?.let { m ->
                val y = yaw(m.groupValues[1]); val s = BigDecimal(m.groupValues[2]); val d = BigDecimal(m.groupValues[3])
                "${Gamer.distText(Gamer.cm360(s, y, d))} cm/360, ${Gamer.distText(Gamer.in360(s, y, d))} in/360"
            } ?: Regex("""^(.+?) ([\d.]+) @ (\d+) -> (.+?) @ (\d+)$""").matchEntire(input)?.let { m ->
                Gamer.sensText(Gamer.convert(BigDecimal(m.groupValues[2]), yaw(m.groupValues[1]), BigDecimal(m.groupValues[3]), yaw(m.groupValues[4]), BigDecimal(m.groupValues[5])))
            } ?: Regex("""^(.+?) ([\d.]+) -> (.+)$""").matchEntire(input)?.let { m ->
                Gamer.sensText(Gamer.convert(BigDecimal(m.groupValues[2]), yaw(m.groupValues[1]), BigDecimal(800), yaw(m.groupValues[3]), BigDecimal(800)))
            } ?: Regex("""^([\d.]+) fps$""").matchEntire(input)?.let { Gamer.msText(Gamer.frameMs(BigDecimal(it.groupValues[1]))) + " ms" }
            ?: Regex("""^([\d.]+) ms$""").matchEntire(input)?.let { Gamer.fpsText(Gamer.fps(BigDecimal(it.groupValues[1]))) + " fps" }
            ?: Regex("""^(\d+)x(\d+) aspect$""").matchEntire(input)?.let { Gamer.aspect(it.groupValues[1].toLong(), it.groupValues[2].toLong()).text() }
            ?: Regex("""^(\d+) kbps$""").matchEntire(input)?.let { Gamer.gbText(Gamer.bitrate(BigDecimal(it.groupValues[1])).gbPerHour) + " GB per hour" }
            ?: "(no runner for $input)"
            assertEquals(input, want, got)
        }
    }

    @Test fun programmer() {
        val lines = blocks[2]; assertEquals(9, lines.size)
        for (l in lines) {
            val (input0, want) = split(l)
            val bits = Regex("""\((\d+)-bit\)""").find(input0)?.groupValues?.get(1)?.toInt() ?: 64
            val input = input0.replace(Regex("""\s*\(\d+-bit\)"""), "")
            val v = Programmer.eval(input, 10, bits)
            val dec = Regex("""^(?:DEC )?(-?\d+)""").find(want)!!.groupValues[1]
            assertEquals(input0, dec, Programmer.format(v, 10, bits))
            Regex("""HEX ([0-9A-F ]+?)\)?$""").find(want)?.let { assertEquals(input0, it.groupValues[1].trim(), Programmer.format(v, 16, bits)) }
        }
    }

    @Test fun dates() {
        val lines = blocks[3]; assertEquals(4, lines.size)
        for (l in lines) {
            val (input, want) = split(l)
            Regex("""^(\S+) \.\. (\S+)$""").matchEntire(input)?.let { m ->
                val b = Dates.between(Dates.parse(m.groupValues[1]), Dates.parse(m.groupValues[2]))
                assertEquals(input, want, "${b.words()}; ${Dates.plural(b.totalDays, "day")}; ${b.weeksText()}; ${Dates.plural(b.weekdays, "weekday")}")
                return@let
            } ?: Regex("""^(\S+) ([+-]) (\d+) (day|week|month|year)s?$""").matchEntire(input)!!.let { m ->
                val n = m.groupValues[3].toLong(); val u = m.groupValues[4]
                val d = Dates.add(Dates.parse(m.groupValues[1]), if (u == "year") n else 0, if (u == "month") n else 0, if (u == "week") n else 0, if (u == "day") n else 0, m.groupValues[2] == "-")
                assertEquals(input, want, Dates.show(d))
            }
        }
    }

    @Test fun currency() {
        val lines = blocks[4]; assertEquals(3, lines.size)
        val head = doc.substringAfter("## Test cases").substringAfter("Currency (with the test file:").substringBefore(")")
        val rates = Regex("""([A-Z]{3}) ([\d.]+)""").findAll(head).associate { it.groupValues[1] to BigDecimal(it.groupValues[2]) }
        val ctx = Ctx(rates = Rates(LocalDate.of(2026, 12, 2).toString(), rates))
        for (l in lines) { val (input, want) = split(l); assertEquals(input, want, Engine.eval(input, ctx)!!.text) }
    }
}
