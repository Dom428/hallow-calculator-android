// Hallow Calculator for Android - the expression engine, written to the shared engine rules (docs/ENGINE.md sections 2 and 4) and
// mirroring the PC Hallow Calculator's Engine.cs / Natural.cs, so the same line gives the same answer on the PC and on the phone.
//
// Natural-ish input is tried first, in this order (the first that matches wins):
//   1. durations        "3h 20m + 45m" = 4h 5m, "1h 30m * 2" = 3h, "90m" = 1h 30m, "3h 20m in min" = 200 min   (here m = minutes)
//   2. unit conversion  "<expression> <unit> in|to|as <unit>"  - 5 km in miles = 3.106855961 mi (10 significant digits), 100 usd in eur
//   3. resolution scale "1920x1080 at 150%" = 2880 × 1620
// then the plain expression. Precedence, lowest first:
//   + -   <   * / mod and implicit multiplication (2pi, 3(4), (1+1)(2+2), 2sqrt(9))   <   "b% of a"   <   unary - +   <   ^ (right to left;
//   -2^2 = -4)   <   postfix ! and % (3!^2 = 36, 2^3! = 64)   <   function calls (a name needs brackets; √ and ∛ take the next number or bracket)
// Percent: a + b% = a + a*b/100, a - b% = a - a*b/100 (b% the direct right side), a * b% = a*b/100, a / b% = a/(b/100), b% of a = b/100*a,
// b% alone = b/100, and brackets drop the mark: 84 + (15%) = 84.15. Missing closing brackets at the end are added. Errors use the rules' words.
package com.hallow.calculator.core

import java.math.BigDecimal
import java.math.RoundingMode

/** what a calculation needs from outside: the last result, the memory, DEG or RAD, and the currency rates (null = currency off).
 *  1.1: the kept names ([vars], lower case - "rent = 1450"), the graph's x ([x]: in a graph line x is the variable, never "times") and the
 *  words to say when there are no rates ([noRates]: currency off, or no rates typed yet) */
data class Ctx(val ans: BigDecimal = BigDecimal.ZERO, val mem: BigDecimal = BigDecimal.ZERO, val degrees: Boolean = true, val rates: Rates? = null,
               val vars: Map<String, Value> = emptyMap(), val x: Value? = null, val noRates: String = Rates.OFF)

/** a result: the words shown, and the number "ans" becomes (null: a resolution - ans stays as it was). [assign]: 1.1 - "rent = 1450" keeps
 *  the value under that name when the line is entered (a preview never does); [kept] is the value to keep */
data class Answer(val text: String, val value: BigDecimal?, val approx: Boolean = false, val assign: String? = null, val kept: Value? = null)

object Engine {
    val FUNCS = listOf("sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh", "ln", "log", "log2", "sqrt", "cbrt", "abs", "exp", "floor", "ceil", "round")

    // ---------------------------------------------------------------- tokens
    private enum class K { NUM, OP, NAME, LP, RP, END }
    private class Tok(val k: K, val text: String, val v: Value? = null)

    private fun three(s: String, p: Int): Boolean {
        if (p + 3 > s.length) return false
        for (k in 0 until 3) if (!s[p + k].isDigit()) return false
        return p + 3 == s.length || !s[p + 3].isDigit()
    }

    // the last line's tokens (a graph evaluates the same line at every pixel column)
    private class Lexed(val src: String, val xVar: Boolean, val toks: List<Tok>)
    @Volatile private var lexed: Lexed? = null
    private fun lexCached(s: String, xVar: Boolean): List<Tok> {
        lexed?.let { if (it.src == s && it.xVar == xVar) return it.toks }
        return lex(s, xVar).also { lexed = Lexed(s, xVar, it) }
    }

    private fun lex(s: String, xVar: Boolean = false): List<Tok> {
        val l = ArrayList<Tok>(); var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c.isWhitespace()) { i++; continue }
            val start = i
            if (c.isDigit() || (c == '.' && i + 1 < s.length && s[i + 1].isDigit())) {
                val sb = StringBuilder()
                while (i < s.length) {
                    if (s[i].isDigit()) { sb.append(s[i]); i++; continue }
                    // a thousands comma: digits before it, exactly three digits after it
                    if (s[i] == ',' && sb.isNotEmpty() && three(s, i + 1)) { i++; continue }
                    break
                }
                if (i < s.length && s[i] == '.') { sb.append('.'); i++; while (i < s.length && s[i].isDigit()) { sb.append(s[i]); i++ } }
                if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                    var j = i + 1; if (j < s.length && (s[j] == '+' || s[j] == '-')) j++
                    if (j < s.length && s[j].isDigit()) {
                        sb.append('e'); sb.append(s, i + 1, j); i = j
                        while (i < s.length && s[i].isDigit()) { sb.append(s[i]); i++ }
                    }
                }
                val text = sb.toString()
                val num = (if (text.startsWith(".")) "0$text" else text).replace(".e", ".0e").let { if (it.endsWith(".")) it + "0" else it }
                val bd = try { BigDecimal(num) } catch (e: NumberFormatException) { throw CalcError("Number too big") }
                val v = if (bd.abs() <= Num.DEC_MAX && (bd.signum() == 0 || bd.abs() >= BigDecimal("1E-28"))) Num.exact(bd) else Num.fromDouble(bd.toDouble())
                l += Tok(K.NUM, text, v)
                continue
            }
            if (c == 'π' || c == 'τ') { l += Tok(K.NAME, if (c == 'π') "pi" else "tau"); i++; continue }
            if (c.isLetter()) {
                while (i < s.length && (s[i].isLetter() || s[i] == '_') && s[i] != 'π' && s[i] != 'τ') i++
                var w = s.substring(start, i).lowercase()
                if (w == "log" && i < s.length && s[i] == '2' && (i + 1 >= s.length || !s[i + 1].isDigit())) { w = "log2"; i++ }
                l += when { w == "x" && !xVar -> Tok(K.OP, "*"); w == "mod" || w == "of" -> Tok(K.OP, w); else -> Tok(K.NAME, w) }
                continue
            }
            val op = when (c) {
                '+' -> "+"; '-', '−', '–' -> "-"
                '*' -> if (i + 1 < s.length && s[i + 1] == '*') { i++; "^" } else "*"
                '×', '·' -> "*"; '/', '÷' -> "/"; '^' -> "^"; '!' -> "!"; '%' -> "%"; '√' -> "√"; '∛' -> "∛"
                '(' -> { l += Tok(K.LP, "("); i++; continue }
                ')' -> { l += Tok(K.RP, ")"); i++; continue }
                else -> throw CalcError("Unexpected '$c'")
            }
            l += Tok(K.OP, op); i++
        }
        l += Tok(K.END, "")
        return l
    }

    // ---------------------------------------------------------------- parser (evaluates as it goes, like the PC)
    /** a value and whether it's still a marked percent ("15%" before it's attached to anything) */
    private class V(val n: Value, val pct: Boolean)

    private class Parser(val toks: List<Tok>, val ctx: Ctx) {
        var pos = 0
        val peek get() = toks[pos]
        fun isOp(op: String) = peek.k == K.OP && peek.text == op
        fun resolve(v: V): Value = if (v.pct) Num.pct(v.n) else v.n

        fun evaluate(): Value {
            if (peek.k == K.END) throw CalcError("Missing a number at the end")
            val v = expr()
            if (peek.k == K.RP) throw CalcError("Too many closing brackets")
            if (peek.k != K.END) throw CalcError("Unexpected '${peek.text}'")
            return resolve(v)
        }

        fun expr(): V {
            var left = term()
            while (isOp("+") || isOp("-")) {
                val op = peek.text; pos++
                val right = term()
                val l = resolve(left)
                val r = if (right.pct) { val part = Num.pct(Num.mul(l, right.n)); if (op == "+") Num.add(l, part) else Num.sub(l, part) }
                    else if (op == "+") Num.add(l, right.n) else Num.sub(l, right.n)
                left = V(r, false)
            }
            return left
        }

        fun implicitNext(): Boolean {
            val t = peek
            if (t.k == K.LP || t.k == K.NAME) return true
            if (t.k == K.OP && (t.text == "√" || t.text == "∛")) return true
            if (t.k == K.NUM && pos > 0 && toks[pos - 1].k == K.RP) return true
            return false
        }

        fun term(): V {
            var left = of()
            while (true) {
                val op = if (isOp("*") || isOp("/") || isOp("mod")) { val o = peek.text; pos++; o } else if (implicitNext()) "*" else break
                val right = resolve(of()); val l = resolve(left)
                left = V(when (op) { "*" -> Num.mul(l, right); "/" -> Num.div(l, right); else -> Num.mod(l, right) }, false)
            }
            return left
        }

        fun of(): V {
            val v = unary()
            if (isOp("of")) {
                if (!v.pct) throw CalcError("'of' needs a percent before it, like 12% of 84")
                pos++
                val w = resolve(unary())
                return V(Num.pct(Num.mul(v.n, w)), false)
            }
            return v
        }

        fun unary(): V {
            if (isOp("-")) { pos++; val v = unary(); return V(Num.neg(v.n), v.pct) }
            if (isOp("+")) { pos++; return unary() }
            return power()
        }

        fun power(): V {
            val b = postfix()
            if (isOp("^")) { pos++; val e = unary(); return V(Num.pow(resolve(b), resolve(e)), false) }
            return b
        }

        fun postfix(): V {
            var v = primary()
            while (true) {
                v = when { isOp("!") -> { pos++; V(Num.factorial(resolve(v)), false) }; isOp("%") -> { pos++; V(resolve(v), true) }; else -> return v }
            }
        }

        fun primary(): V {
            val t = peek
            when (t.k) {
                K.END -> throw CalcError("Missing a number at the end")
                K.NUM -> { pos++; return V(t.v!!, false) }
                K.LP -> {
                    pos++
                    if (peek.k == K.END) throw CalcError("Missing a number at the end")
                    val v = expr()
                    if (peek.k == K.RP) pos++ else if (peek.k != K.END) throw CalcError("Unexpected '${peek.text}'")
                    return V(resolve(v), false)
                }
                K.RP -> throw CalcError(if (pos == 0) "Too many closing brackets" else "Unexpected ')'")
                K.NAME -> {
                    pos++
                    when (t.text) {
                        "pi" -> return V(Value(Num.PI, true), false)
                        "tau" -> return V(Value(Num.PI.multiply(BigDecimal(2)), true), false)
                        "e" -> return V(Value(Num.E, true), false)
                        "ans" -> return V(Num.exact(ctx.ans), false)
                        "mem" -> return V(Num.exact(ctx.mem), false)
                    }
                    if (ctx.x != null && t.text == "x") return V(ctx.x, false)
                    if (t.text !in FUNCS) ctx.vars[t.text]?.let { return V(it, false) }
                    if (t.text !in FUNCS) throw CalcError("Unknown name '${t.text}'")
                    if (peek.k != K.LP) throw CalcError("${t.text} needs brackets, like ${t.text}(${if (t.text.startsWith("a")) "1" else "30"})")
                    pos++
                    if (peek.k == K.END) throw CalcError("Missing a number at the end")
                    val arg = resolve(expr())
                    if (peek.k == K.RP) pos++ else if (peek.k != K.END) throw CalcError("Unexpected '${peek.text}'")
                    return V(apply(t.text, arg), false)
                }
                K.OP -> {
                    if (t.text == "√" || t.text == "∛") { pos++; val x = resolve(primary()); return V(apply(if (t.text == "√") "sqrt" else "cbrt", x), false) }
                    throw CalcError("Unexpected '${t.text}'")
                }
            }
        }

        fun apply(f: String, x: Value): Value = when (f) {
            "sin", "cos", "tan" -> Num.trig(f, x, ctx.degrees)
            "asin", "acos", "atan" -> Num.atrig(f, x, ctx.degrees)
            "sinh" -> Num.fromDouble(Math.sinh(x.d)); "cosh" -> Num.fromDouble(Math.cosh(x.d)); "tanh" -> Num.fromDouble(Math.tanh(x.d))
            "ln", "log", "log2" -> Num.log(f, x)
            "sqrt" -> Num.root(x, false)
            "cbrt" -> Num.root(x, true)
            "abs" -> if (x.inDec) Value(x.n.abs(), x.approx) else Num.fromDouble(Math.abs(x.f!!))
            "exp" -> Num.fromDouble(Math.exp(x.d))
            "floor" -> if (x.inDec) Value(x.n.setScale(0, RoundingMode.FLOOR), x.approx) else Num.fromDouble(Math.floor(x.f!!))
            "ceil" -> if (x.inDec) Value(x.n.setScale(0, RoundingMode.CEILING), x.approx) else Num.fromDouble(Math.ceil(x.f!!))
            "round" -> if (x.inDec) Value(x.n.setScale(0, RoundingMode.HALF_UP), x.approx) else Num.fromDouble(Math.signum(x.f!!) * Math.floor(Math.abs(x.f) + 0.5))
            else -> throw CalcError("Unknown name '$f'")
        }
    }

    /** a plain expression -> its value; null when the line is empty */
    fun value(input: String, ctx: Ctx = Ctx()): Value? {
        if (input.isBlank()) return null
        return Parser(lexCached(input, ctx.x != null), ctx).evaluate()
    }

    /** a line -> its answer (null: an empty line, not an error); throws CalcError with the words to show */
    fun eval(input: String, ctx: Ctx = Ctx()): Answer? {
        val s = input.trim()
        if (s.isEmpty()) return null
        Names.splitAssign(s)?.let { (name, rhs) ->   // 1.1: named values (docs/ENGINE.md section 9)
            Names.check(name, ctx.vars)
            if (rhs.isEmpty()) throw CalcError("Missing a number at the end")
            val inner = eval(rhs, ctx) ?: throw CalcError("Missing a number at the end")
            val v = inner.value ?: throw CalcError("Only a number can be kept in a name")
            val kept = if (v.abs() > Num.DEC_MAX) Num.fromDouble(v.toDouble()) else Value(v, inner.approx)
            return inner.copy(assign = name.lowercase(), kept = kept)
        }
        Durations.eval(s)?.let { return it }
        convert(s, ctx)?.let { return it }
        resolution(s, ctx)?.let { return it }
        val v = value(s, ctx) ?: return null
        return Answer(Num.show(v), if (v.inDec) v.n else BigDecimal(v.f!!), v.approx)
    }

    // ---------------------------------------------------------------- unit conversion
    // 1.1: the words may overlap ("5 ft 11 in in cm" splits before "cm")
    private val split = Regex("""\s(?:in|to|as)(?=\s)""", RegexOption.IGNORE_CASE)

    /** "<lhs> in|to|as <target>": the last one splits */
    fun splitTarget(s: String): Pair<String, String>? {
        val m = split.findAll(s).lastOrNull() ?: return null
        val lhs = s.substring(0, m.range.first).trim(); val target = s.substring(m.range.last + 1).trim()
        return if (lhs.isNotEmpty() && target.isNotEmpty()) lhs to target else null
    }

    private fun isCurrency(word: String, rates: Rates?): Boolean {
        val w = word.trim()
        return Rates.isCode(w) || (rates != null && w.length == 3 && rates.has(w.uppercase()))
    }

    /** "5 km in miles" -> 3.106855961 mi; null when the line isn't "<expression> <unit> in|to|as <unit>" */
    fun convert(s: String, ctx: Ctx): Answer? {
        val (lhs, target) = splitTarget(s) ?: return null
        Compound.convert(lhs, target)?.let { return it }   // 1.1: "5 ft 11 in in cm"
        val to = Units.find(target)
        val toCur = to == null && isCurrency(target, ctx.rates)
        // the unit at the end of the left side: the longest one that leaves an expression in front of it
        for (i in 1 until lhs.length) {
            val suffix = lhs.substring(i).trim(); val prefix = lhs.substring(0, i).trim()
            if (prefix.isEmpty() || suffix.isEmpty()) continue
            if (lhs[i - 1].isLetter() && lhs[i].isLetter()) continue   // not in the middle of a word
            val from = Units.find(suffix)
            val fromCur = from == null && isCurrency(suffix, ctx.rates)
            if (from == null && !fromCur) continue
            val n = try { value(prefix, ctx) } catch (e: CalcError) { continue } ?: continue
            if (!n.inDec) throw CalcError("Number too big")
            if (fromCur || toCur) {
                if (!(fromCur && toCur)) throw CalcError("Can't convert ${from?.sym ?: suffix.uppercase()} to ${to?.sym ?: target.uppercase()} - ${from?.cat ?: "currency"} vs ${to?.cat ?: "currency"}")
                val r = ctx.rates ?: throw CalcError(ctx.noRates)
                val v = r.convert(n.n, suffix.uppercase(), target.trim().uppercase())
                return Answer(Rates.show(v, target.trim()), v.setScale(2, RoundingMode.HALF_UP))
            }
            if (to == null) throw CalcError("Unknown unit '$target'")
            val x = Units.convert(n.n, from!!, to)
            return Answer(Units.show(x, to), x.round(java.math.MathContext(10, RoundingMode.HALF_UP)))
        }
        // "5 parsecs in km": a number and a word that isn't a unit, with a real unit (or currency) as the target
        val m = Regex("""^(.*[\d).])\s*([^\d\s()][^\d()]*)$""").find(lhs)
        if (m != null && (to != null || toCur)) {
            try { value(m.groupValues[1], ctx) } catch (e: CalcError) { return null }
            throw CalcError("Unknown unit '${m.groupValues[2].trim()}'")
        }
        return null
    }

    // ---------------------------------------------------------------- resolution scale
    private val resRe = Regex("""^\s*(\d+)\s*[x×*]\s*(\d+)\s+at\s+(.+?)\s*%\s*$""", RegexOption.IGNORE_CASE)

    fun resolution(s: String, ctx: Ctx = Ctx()): Answer? {
        val m = resRe.matchEntire(s) ?: return null
        val p = value(m.groupValues[3], ctx) ?: throw CalcError("Missing a number at the end")
        if (!p.inDec) throw CalcError("Number too big")
        val (w, h) = Gamer.scale(m.groupValues[1].toLong(), m.groupValues[2].toLong(), p.n)
        return Answer("$w × $h", null)
    }
}
