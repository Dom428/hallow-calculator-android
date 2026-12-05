// Hallow Calculator for Android - what the screens show and what their keys do, as Compose state over the app's settings. Plain Kotlin
// (no Android calls), so the screenshot tests build it with made-up settings in memory and draw every screen without a phone.
package com.hallow.calculator.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hallow.calculator.core.CalcError
import com.hallow.calculator.core.Ctx
import com.hallow.calculator.core.Dates
import com.hallow.calculator.core.Dates11
import com.hallow.calculator.core.Plot
import com.hallow.calculator.core.Engine
import com.hallow.calculator.core.Game
import com.hallow.calculator.core.Gamer
import com.hallow.calculator.core.Grouping
import com.hallow.calculator.core.History
import com.hallow.calculator.core.Keypad
import com.hallow.calculator.core.Num
import com.hallow.calculator.core.Programmer
import com.hallow.calculator.core.Rates
import com.hallow.calculator.core.SensFav
import com.hallow.calculator.core.Settings
import com.hallow.calculator.core.Unit
import com.hallow.calculator.core.Units
import java.math.BigDecimal
import java.time.LocalDate

class Model(val s: Settings, val games: List<Game>, val now: () -> Long = { System.currentTimeMillis() }, val today: () -> LocalDate = { LocalDate.now() }) {
    var tab by mutableStateOf("calc")
    var page by mutableStateOf<String?>(null)          // "history" / "settings" over the tabs
    var toast by mutableStateOf<String?>(null)
    var tick by mutableStateOf(0)                      // settings changed: redraw what reads them

    // ---------------------------------------------------------------- calculator
    var mode by mutableStateOf(s.mode)                 // basic / scientific / programmer
    var line by mutableStateOf("")
    var done by mutableStateOf(false)                  // the line was just evaluated: a digit starts afresh
    var result by mutableStateOf<String?>(null)        // after "="
    var error by mutableStateOf<String?>(null)
    var typing by mutableStateOf(false)                // the keyboard is up (natural-ish typing)
    var degrees by mutableStateOf(s.degrees)
    var mem by mutableStateOf(s.mem)
    var history by mutableStateOf(s.history())
    var undo by mutableStateOf<List<History.Entry>?>(null)   // what Clear just took, until the next change

    // 1.1: the kept names ("rent = 1450"), digit grouping in the box, the history's search
    var vars by mutableStateOf(s.names)
    var groupDigits by mutableStateOf(s.groupDigits)
    var historyQuery by mutableStateOf("")

    fun ctx() = Ctx(ans = s.ans, mem = mem, degrees = degrees, rates = s.rates(), vars = vars,
        noRates = if (s.currency && s.ratesSource == "mine") Rates.NONE_TYPED else Rates.OFF)

    /** the line as the box shows it (digits grouped when that's on) */
    fun shown(text: String) = if (groupDigits) Grouping.line(text) else text

    /** the answer under the line while typing (nothing for a plain number or an error) */
    val preview: String
        get() {
            if (done || line.isBlank()) return ""
            if (mode == "programmer") return ""
            if (line.trim().let { t -> t.all { it.isDigit() || it == '.' } }) return ""
            return try { Engine.eval(line, ctx())?.text ?: "" } catch (e: CalcError) { "" } catch (e: Exception) { "" }
        }

    fun chooseMode(m: String) { mode = m; s.mode = m; line = ""; result = null; error = null; done = false }
    fun setDeg(d: Boolean) { degrees = d; s.degrees = d; tick++ }

    private fun ansText(): String = s.ans.stripTrailingZeros().toPlainString().let { if (it == "0E-0") "0" else it }

    fun key(k: String) {
        error = null
        if (mode == "programmer") { progKey(k); return }
        when (k) {
            "=" -> equals()
            "MC" -> { mem = BigDecimal.ZERO; s.mem = mem }
            "MS" -> current()?.let { mem = it; s.mem = it }
            "M+" -> current()?.let { mem = mem.add(it, Num.MC); s.mem = mem }
            "M−" -> current()?.let { mem = mem.subtract(it, Num.MC); s.mem = mem }
            "MR" -> { val m = Num.format(mem, Num.EXACT_DIGITS); line = if (done) m else line + m; done = false; result = null }
            "ans" -> { line = if (done) "ans" else line + "ans"; done = false; result = null }
            else -> {
                // after "=": an operator carries on from the answer, anything else starts a new line (⌫ edits the line)
                val carry = k in Keypad.OPS || k in setOf("%", "!", "x²", "1/x")
                val base = if (!done || k == "⌫") line else if (carry) ansText() else ""
                line = Keypad.press(Keypad.State(base), k).line; done = false; result = null
            }
        }
    }

    /** the value M+ / M− / MS use: the line's answer, or the last result */
    private fun current(): BigDecimal? = try { if (line.isBlank()) s.ans else Engine.eval(line, ctx())?.value ?: s.ans } catch (e: CalcError) { error = e.message; null }

    fun equals() {
        error = null
        if (line.isBlank()) return
        try {
            val a = Engine.eval(line, ctx()) ?: return
            result = a.text; done = true
            a.value?.let { s.ans = it }
            if (a.assign != null && a.kept != null) { vars = vars + (a.assign to a.kept); s.names = vars }
            s.addHistory(History.Entry(Grouping.plain(line.trim()), a.text, now())); history = s.history(); undo = null
        } catch (e: CalcError) { error = e.message; result = null }
    }

    fun back() { if (mode == "programmer") { progLine = Keypad.back(progLine); return }; line = Keypad.back(line); done = false; result = null; error = null }
    fun typed(t: String) { line = t; done = false; result = null; error = null }

    fun pick(e: History.Entry) { line = e.expr; done = false; result = null; error = null; page = null; tab = "calc"; if (mode == "programmer") chooseMode("basic").also { line = e.expr } }
    /** clearing keeps the pinned lines */
    fun clearHistory() { undo = history.filter { !it.pinned }; s.clearHistory(); history = s.history() }
    fun undoClear() { val u = undo ?: return; s.setHistory((history + u).sortedByDescending { it.at }); history = s.history(); undo = null }
    /** pinned lines are listed first and stay when the history is cleared (at most 50) */
    fun togglePin(e: History.Entry) {
        val pin = !e.pinned
        if (pin && history.count { it.pinned } >= History.MAX_PINS) { toast = "You can pin up to ${History.MAX_PINS} lines - unpin one first"; return }
        s.setHistory(history.map { if (it == e) it.copy(pinned = pin, pinnedAt = if (pin) now() else 0L) else it }); history = s.history(); undo = null
    }
    fun forgetName(n: String) { vars = vars - n; s.names = vars }
    fun setGrouping(on: Boolean) { groupDigits = on; s.groupDigits = on; tick++ }

    // ---------------------------------------------------------------- programmer
    var progLine by mutableStateOf("")
    var progBase by mutableStateOf(s.progBase)
    var progBits by mutableStateOf(s.progBits)
    var progUnsigned by mutableStateOf(s.progUnsigned)
    var progValue by mutableStateOf<Long?>(null)
    var progError by mutableStateOf<String?>(null)
    var bitsHidden by mutableStateOf(false)            // a roomy screen shows the bits until hidden
    var bitsShown by mutableStateOf(false)             // a short one hides them until shown

    /** the line's value now (or the last "=") */
    val progNow: Long?
        get() = if (progLine.isBlank()) progValue else try { Programmer.eval(progLine, progBase, progBits, progUnsigned) } catch (e: Exception) { progValue }

    fun progKey(k: String) {
        progError = null
        when (k) {
            "=" -> {
                if (progLine.isBlank()) return
                try {
                    val v = Programmer.eval(progLine, progBase, progBits, progUnsigned); progValue = v
                    val text = "${Programmer.format(v, progBase, progBits, progUnsigned)} ${Programmer.baseName(progBase)}"
                    s.addHistory(History.Entry(progLine.trim(), text, now())); history = s.history()
                    progLine = Programmer.format(v, progBase, progBits, progUnsigned).replace(" ", "")
                } catch (e: CalcError) { progError = e.message }
            }
            "AC" -> { progLine = ""; progValue = null }
            "⌫" -> progLine = Keypad.back(progLine).trimEnd()
            "and", "or", "xor", "nand", "nor", "mod" -> progLine = progLine.trimEnd() + " $k "
            "not" -> progLine += "not "
            "<<", ">>", ">>>" -> progLine = progLine.trimEnd() + " $k "
            else -> progLine += k
        }
    }

    fun setBase(b: Int) {
        val v = progNow
        progBase = b; s.progBase = b
        if (v != null) progLine = Programmer.format(v, b, progBits, progUnsigned).replace(" ", "")
    }
    /** signed / unsigned: the same bits, read the other way */
    fun setUnsigned(u: Boolean) {
        val v = progNow
        progUnsigned = u; s.progUnsigned = u
        if (v != null) { val w = Programmer.wrap(v, progBits, u); progValue = w; progLine = Programmer.format(w, progBase, progBits, u).replace(" ", "") }
    }
    fun setBits(b: Int) {
        val v = progNow
        progBits = b; s.progBits = b
        if (v != null) { val w = Programmer.wrap(v, b, progUnsigned); progValue = w; progLine = Programmer.format(w, progBase, b, progUnsigned).replace(" ", "") }
    }
    fun flip(bit: Int) {
        val v = Programmer.flip(progNow ?: 0L, bit, progBits, progUnsigned)
        progValue = v; progLine = Programmer.format(v, progBase, progBits, progUnsigned).replace(" ", "")
    }

    // ---------------------------------------------------------------- unit converter
    var convCat by mutableStateOf("length")
    var convValue by mutableStateOf("1")
    var convFrom by mutableStateOf("km")
    var convTo by mutableStateOf("mi")

    fun rates(): Rates? = s.rates()
    fun units(cat: String): List<Unit> = if (cat == Rates.CAT) rates()?.let { r -> r.codes.mapNotNull { r.unit(it) } } ?: emptyList() else Units.table.of(cat)
    fun unitOf(sym: String): Unit? = units(convCat).firstOrNull { it.sym == sym }

    fun setCat(c: String) {
        convCat = c
        val us = units(c)
        val defaults = mapOf("length" to ("km" to "mi"), "mass" to ("kg" to "lb"), "temperature" to ("°C" to "°F"), "volume" to ("L" to "gal"), "speed" to ("km/h" to "mph"),
            "data" to ("GB" to "GiB"), "time" to ("h" to "min"), Rates.CAT to ("EUR" to "USD"))
        val (a, b) = defaults[c] ?: (us.firstOrNull()?.sym to us.getOrNull(1)?.sym)
        convFrom = a ?: ""; convTo = b ?: ""
    }
    fun swap() { val f = convFrom; convFrom = convTo; convTo = f }

    /** the value in [to], as the converter shows it (10 significant digits; currency 2 decimals), or the error */
    fun converted(to: Unit): String = try {
        val from = unitOf(convFrom) ?: throw CalcError("Pick a unit")
        val v = Engine.value(convValue, ctx())?.n ?: throw CalcError("Type a number")
        Units.show(Units.convert(v, from, to), to)
    } catch (e: CalcError) { e.message ?: "" } catch (e: Exception) { "" }

    // ---------------------------------------------------------------- gamer tools
    var gameA by mutableStateOf("cs2"); var sensA by mutableStateOf("1"); var dpiA by mutableStateOf("800"); var yawA by mutableStateOf("")
    var gameB by mutableStateOf("valorant"); var dpiB by mutableStateOf("800"); var yawB by mutableStateOf("")
    var fps by mutableStateOf("144"); var ms by mutableStateOf("6.944")
    var resW by mutableStateOf("2560"); var resH by mutableStateOf("1440"); var resScale by mutableStateOf("75")
    var kbps by mutableStateOf("6000"); var hours by mutableStateOf("2")

    init {
        s.sensForm?.let { f -> gameA = f.gameA; sensA = f.sensA; dpiA = f.dpiA; gameB = f.gameB; dpiB = f.dpiB; yawA = f.yawA; yawB = f.yawB }
    }

    fun game(id: String) = games.firstOrNull { it.id == id }
    fun gameName(id: String) = if (id == "custom") "Custom yaw" else game(id)?.name ?: id
    private fun yawOf(id: String, custom: String): BigDecimal =
        if (id == "custom") custom.toBigDecimalOrNull() ?: throw CalcError("Type the custom yaw") else game(id)?.yaw ?: throw CalcError("${gameName(id)}'s yaw is not known yet - use Custom yaw")
    private fun dec(s: String, what: String): BigDecimal = s.trim().toBigDecimalOrNull() ?: throw CalcError("Type the $what")

    fun sens(): Result<Gamer.SensResult> = runCatching { Gamer.sens(dec(sensA, "sensitivity"), yawOf(gameA, yawA), dec(dpiA, "DPI"), yawOf(gameB, yawB), dec(dpiB, "DPI")) }
    fun sensForm() = SensFav(gameA, sensA.trim(), dpiA.trim(), gameB, dpiB.trim(), yawA.trim(), yawB.trim())
    fun saveSensForm() { s.sensForm = sensForm() }
    fun swapGames() { val g = gameA; gameA = gameB; gameB = g; val y = yawA; yawA = yawB; yawB = y; sens().getOrNull()?.let { sensA = Gamer.sensText(it.sensB) }; val d = dpiA; dpiA = dpiB; dpiB = d }

    // ---------------------------------------------------------------- dates
    var dateMode by mutableStateOf("between")
    var dateA by mutableStateOf(""); var dateB by mutableStateOf("")
    var addDate by mutableStateOf(""); var addMinus by mutableStateOf(false)
    var addYears by mutableStateOf(""); var addMonths by mutableStateOf("1"); var addWeeks by mutableStateOf(""); var addDays by mutableStateOf("")

    // 1.1: workdays and age
    var wdDate by mutableStateOf(""); var wdCount by mutableStateOf("10"); var wdMinus by mutableStateOf(false)
    var ageBirth by mutableStateOf(""); var ageOn by mutableStateOf("")
    fun workdays(): Result<LocalDate> = runCatching {
        val n = wdCount.trim().toLongOrNull() ?: throw CalcError("Workdays has to be a whole number from 0 to ${Dates11.MAX_WORKDAYS}")
        Dates11.addWorkdays(Dates.parse(wdDate.ifBlank { today().toString() }), wdMinus, n)
    }
    fun age(): Result<Dates11.Age> = runCatching {
        if (ageBirth.isBlank()) throw CalcError("Type a birth date, like 1990-05-15")
        Dates11.age(Dates.parse(ageBirth), Dates.parse(ageOn.ifBlank { today().toString() }))
    }

    fun between(): Result<Dates.Between> = runCatching { Dates.between(Dates.parse(dateA.ifBlank { today().toString() }), Dates.parse(dateB.ifBlank { today().toString() })) }
    fun added(): Result<LocalDate> = runCatching {
        fun n(x: String) = if (x.isBlank()) 0L else x.trim().toLongOrNull() ?: throw CalcError("Whole numbers only")
        Dates.add(Dates.parse(addDate.ifBlank { today().toString() }), n(addYears), n(addMonths), n(addWeeks), n(addDays), addMinus)
    }

    // ---------------------------------------------------------------- graph (1.1)
    var graphLines by mutableStateOf(s.graphLines)
    var graphLo by mutableStateOf(-10.0); var graphHi by mutableStateOf(10.0); var graphYMid by mutableStateOf(0.0)
    var graphTap by mutableStateOf(s.graphTap)
    var graphFound by mutableStateOf<Plot.Found?>(null)
    /** the lines to draw (cleaned, blank ones left out) */
    fun graphExprs(): List<String> = graphLines.map { Plot.clean(it) }.filter { it.isNotBlank() }
    fun setGraphLine(i: Int, text: String) { graphLines = graphLines.toMutableList().also { it[i] = text }; s.graphLines = graphLines; graphFound = null }
    fun addGraphLine() { if (graphLines.size < Plot.MAX_LINES) { graphLines = graphLines + ""; s.graphLines = graphLines } }
    fun removeGraphLine(i: Int) { graphLines = graphLines.toMutableList().also { it.removeAt(i) }; s.graphLines = graphLines; graphFound = null }
    fun setGraphTapMode(t: String) { graphTap = t; s.graphTap = t; graphFound = null }
    fun graphReset() { graphLo = -10.0; graphHi = 10.0; graphYMid = 0.0; graphFound = null }
    /** zoom by [k] (< 1 in) around x [cx] */
    fun graphZoom(k: Double, cx: Double = (graphLo + graphHi) / 2, cy: Double = graphYMid) {
        val span = (graphHi - graphLo) * k
        if (span < 1e-9 || span > 1e9) return
        graphLo = cx - (cx - graphLo) * k; graphHi = graphLo + span; graphYMid = cy + (graphYMid - cy) * k
    }
    fun graphPan(dx: Double, dy: Double) { graphLo += dx; graphHi += dx; graphYMid += dy }
    /** a tap at x0 (and y0, to pick the line): the root of the nearest line, or the nearest crossing */
    fun graphFind(x0: Double, y0: Double) {
        val c = ctx(); val lines = graphExprs()
        graphFound = if (graphTap == "crossings") Plot.crossing(c, lines, graphLo, graphHi, x0)
            else Plot.root(c, Plot.nearestLine(c, lines, x0, y0) ?: "", graphLo, graphHi, x0)
    }

    // ---------------------------------------------------------------- settings
    // 1.1: rates you type (nothing is downloaded)
    var myBase by mutableStateOf(s.myRatesBase)
    var myText by mutableStateOf(s.myRatesText)
    var myError by mutableStateOf<String?>(null)
    /** null when saved, else what's wrong (the old rates stay) */
    fun saveMyRates(): String? {
        val (r, err) = Rates.parseTyped(myBase, myText, today().toString())
        myError = err
        if (r == null) return err
        s.myRatesBase = r.base; s.myRatesText = myText; s.myRatesSaved = today().toString(); myBase = r.base
        if (convCat == Rates.CAT && s.ratesSource == "mine" && (!r.has(convFrom) || !r.has(convTo))) { convFrom = r.base; convTo = r.codes.first { it != r.base } }
        toast = "Saved ${r.perEuro.size - 1} rate${if (r.perEuro.size == 2) "" else "s"} (1 ${r.base}). Nothing was downloaded."
        tick++
        return null
    }
    fun setRatesSource(src: String) { s.ratesSource = src; tick++ }

    fun ratesLine(): String? {
        if (!s.currency) return null
        val r = s.rates()
        if (s.ratesSource == "mine") return if (r == null) "No rates yet - type them in Convert > Currency" else "Your rates (1 ${r.base}), saved ${r.date}"
        val base = if (r == null) "No rates yet" else "Rates from the ECB, ${r.date}"
        return s.ratesError?.let { "$base - $it" } ?: base
    }
}
