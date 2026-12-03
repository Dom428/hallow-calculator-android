// Hallow Calculator for Android - what the screens show and what their keys do, as Compose state over the app's settings. Plain Kotlin
// (no Android calls), so the screenshot tests build it with made-up settings in memory and draw every screen without a phone.
package com.hallow.calculator.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hallow.calculator.core.CalcError
import com.hallow.calculator.core.Ctx
import com.hallow.calculator.core.Dates
import com.hallow.calculator.core.Engine
import com.hallow.calculator.core.Game
import com.hallow.calculator.core.Gamer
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

    fun ctx() = Ctx(ans = s.ans, mem = mem, degrees = degrees, rates = s.rates())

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
        if (line.isBlank()) return
        try {
            val a = Engine.eval(line, ctx()) ?: return
            result = a.text; done = true
            a.value?.let { s.ans = it }
            s.addHistory(History.Entry(line.trim(), a.text, now())); history = s.history(); undo = null
        } catch (e: CalcError) { error = e.message; result = null }
    }

    fun back() { if (mode == "programmer") { progLine = Keypad.back(progLine); return }; line = Keypad.back(line); done = false; result = null; error = null }
    fun typed(t: String) { line = t; done = false; result = null; error = null }

    fun pick(e: History.Entry) { line = e.expr; done = false; result = null; error = null; page = null; tab = "calc"; if (mode == "programmer") chooseMode("basic").also { line = e.expr } }
    fun clearHistory() { undo = history; s.clearHistory(); history = emptyList() }
    fun undoClear() { val u = undo ?: return; for (e in u.reversed()) s.addHistory(e); history = s.history(); undo = null }

    // ---------------------------------------------------------------- programmer
    var progLine by mutableStateOf("")
    var progBase by mutableStateOf(s.progBase)
    var progBits by mutableStateOf(s.progBits)
    var progValue by mutableStateOf<Long?>(null)
    var progError by mutableStateOf<String?>(null)
    var bitsHidden by mutableStateOf(false)            // a roomy screen shows the bits until hidden
    var bitsShown by mutableStateOf(false)             // a short one hides them until shown

    /** the line's value now (or the last "=") */
    val progNow: Long?
        get() = if (progLine.isBlank()) progValue else try { Programmer.eval(progLine, progBase, progBits) } catch (e: Exception) { progValue }

    fun progKey(k: String) {
        progError = null
        when (k) {
            "=" -> {
                if (progLine.isBlank()) return
                try {
                    val v = Programmer.eval(progLine, progBase, progBits); progValue = v
                    val text = "${Programmer.format(v, progBase, progBits)} ${Programmer.baseName(progBase)}"
                    s.addHistory(History.Entry(progLine.trim(), text, now())); history = s.history()
                    progLine = Programmer.format(v, progBase, progBits).replace(" ", "")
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
        if (v != null) progLine = Programmer.format(v, b, progBits).replace(" ", "")
    }
    fun setBits(b: Int) {
        val v = progNow
        progBits = b; s.progBits = b
        if (v != null) { val w = Programmer.wrap(v, b); progValue = w; progLine = Programmer.format(w, progBase, b).replace(" ", "") }
    }
    fun flip(bit: Int) {
        val v = Programmer.flip(progNow ?: 0L, bit, progBits)
        progValue = v; progLine = Programmer.format(v, progBase, progBits).replace(" ", "")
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

    fun between(): Result<Dates.Between> = runCatching { Dates.between(Dates.parse(dateA.ifBlank { today().toString() }), Dates.parse(dateB.ifBlank { today().toString() })) }
    fun added(): Result<LocalDate> = runCatching {
        fun n(x: String) = if (x.isBlank()) 0L else x.trim().toLongOrNull() ?: throw CalcError("Whole numbers only")
        Dates.add(Dates.parse(addDate.ifBlank { today().toString() }), n(addYears), n(addMonths), n(addWeeks), n(addDays), addMinus)
    }

    // ---------------------------------------------------------------- settings
    fun ratesLine(): String? {
        if (!s.currency) return null
        val r = s.rates()
        val base = if (r == null) "No rates yet" else "Rates from the ECB, ${r.date}"
        return s.ratesError?.let { "$base - $it" } ?: base
    }
}
