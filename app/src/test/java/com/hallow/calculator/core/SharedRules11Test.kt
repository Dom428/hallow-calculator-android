// The shared engine rules' 1.1 test blocks (docs/ENGINE.md "Test cases" - the PC Hallow Calculator 1.2 runs the same ones, by label):
// named values, compound units, digit grouping in the box, programmer signed / unsigned, workdays and age, graphs (roots and crossings) and
// currency from rates you type. Read from the PC's docs\ENGINE.md when it's there (hallow.calculator.pc), else this repo's copy.
package com.hallow.calculator.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SharedRules11Test {
    private val pc = System.getProperty("hallow.calculator.pc")?.let { File(it) }
    private val doc: String by lazy { (pc?.resolve("docs/ENGINE.md")?.takeIf { it.isFile } ?: File("../docs/ENGINE.md")).readText().replace("\r", "") }

    /** the code block after the line that starts with [label] in the "Test cases" part */
    private fun block(label: String): List<String> {
        val tail = doc.substringAfter("## Test cases")
        val at = tail.indexOf("\n" + label); if (at < 0) return emptyList()
        val m = Regex("```\\s*\\n(.*?)```", RegexOption.DOT_MATCHES_ALL).find(tail.substring(at)) ?: return emptyList()
        return m.groupValues[1].lines().filter { it.contains("->") }
    }
    private fun split(line: String): Pair<String, String> { val i = line.lastIndexOf("->"); return line.substring(0, i).trim() to line.substring(i + 2).trim() }

    private fun shared(label: String, count: Int, run: (String) -> String) {
        val lines = block(label)
        assertEquals("ENGINE.md '$label' lines", count, lines.size)
        val fails = ArrayList<String>()
        for (l in lines) {
            val (input, want) = split(l)
            val got = try { run(input) } catch (e: CalcError) { "error: " + e.message }
            if (got != want) fails += "$input: want [$want] got [$got]"
        }
        assertTrue(fails.joinToString("\n"), fails.isEmpty())
    }

    @Test fun namedValues() {
        // run in order; each line is entered, so a kept name stays for the next lines
        val vars = LinkedHashMap<String, Value>()
        shared("Named values", 13) { s ->
            val a = Engine.eval(s, Ctx(vars = vars))!!
            if (a.assign != null) vars[a.assign!!] = a.kept!!
            a.text
        }
    }

    @Test fun compoundUnits() = shared("Compound units:", 8) { Engine.eval(it, Ctx())!!.text }

    @Test fun grouping() = shared("Digit grouping in the box", 8) { Grouping.line(it) }

    @Test fun programmer() = shared("Programmer, signed and unsigned", 14) { s ->
        val m = Regex("""^(.*?)\s*\((\d+)-bit( unsigned)?\)$""").matchEntire(s)!!
        val bits = m.groupValues[2].toInt(); val u = m.groupValues[3].isNotEmpty()
        val v = Programmer.eval(m.groupValues[1], 10, bits, u)
        "DEC ${Programmer.format(v, 10, bits, u)}, HEX ${Programmer.format(v, 16, bits, u)}"
    }

    @Test fun dates() = shared("Dates (1.2)", 9) { s ->
        Regex("""^(\S+) ([+-]) (\d+) workdays?$""").matchEntire(s)?.let { w ->
            Dates.show(Dates11.addWorkdays(Dates.parse(w.groupValues[1]), w.groupValues[2] == "-", w.groupValues[3].toLong()))
        } ?: Regex("""^age (\S+) on (\S+)$""").matchEntire(s)!!.let { a -> Dates11.ageText(Dates11.age(Dates.parse(a.groupValues[1]), Dates.parse(a.groupValues[2]))) }
    }

    @Test fun graphs() = shared("Graphs", 9) { s ->
        val m = Regex("""^(.*), (root|crossing) near (\S+), view (\S+)\.\.(\S+?)( \(RAD\))?$""").matchEntire(s)!!
        val ctx = Ctx(degrees = m.groupValues[6].isEmpty())
        val lines = m.groupValues[1].split(" & ").map { Plot.clean(it) }
        val x0 = m.groupValues[3].toDouble(); val lo = m.groupValues[4].toDouble(); val hi = m.groupValues[5].toDouble()
        (if (m.groupValues[2] == "root") Plot.root(ctx, lines[0], lo, hi, x0) else Plot.crossing(ctx, lines, lo, hi, x0)).text
    }

    @Test fun typedRates() {
        val head = Regex("""Currency with rates you type \(base (\w+); the lines (.*?)\):""").find(doc)!!
        val text = Regex("`([^`]*)`").findAll(head.groupValues[2]).joinToString("\n") { it.groupValues[1] }
        val (rates, err) = Rates.parseTyped(head.groupValues[1], text, "2026-12-05")
        assertNotNull(err ?: "", rates); assertEquals("USD", rates!!.base)
        shared("Currency with rates you type", 3) { Engine.eval(it, Ctx(rates = rates))!!.text }
    }
}
