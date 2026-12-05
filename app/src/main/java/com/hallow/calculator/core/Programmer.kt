// Hallow Calculator for Android - programmer mode (the engine rules, section 5): whole numbers, two's complement in a word of 8, 16, 32 or
// 64 bits (default 64), signed; every result wraps to the word (127 + 1 in 8 bits = -128). Typed in HEX, DEC, OCT or BIN (0x.., 0b..,
// 0o.. work in any of them). Operators, lowest first:
//   | or, nor  <  xor  <  & and, nand  <  << >> >>>  <  + -  <  * / mod %  <  unary - ~ not  <  brackets
// Division truncates toward zero ("Can't divide by zero"); >> keeps the sign, >>> doesn't; a shift count is taken modulo the word size.
// The answer is shown in all four bases: HEX / OCT / BIN show the word's bits (no minus sign), DEC the signed value.
// 1.1: unsigned - the same bits read as 0 .. 2^bits - 1: DEC shows that value, / and mod divide unsigned, >> fills with 0. A typed decimal
// number has to fit: signed up to 2^63 (which wraps to the lowest value), unsigned up to 2^64 - 1 ("Number too big").
package com.hallow.calculator.core

import java.math.BigInteger

object Programmer {
    val WORDS = listOf(8, 16, 32, 64)
    val BASES = listOf(16, 10, 8, 2)
    fun baseName(b: Int) = when (b) { 16 -> "HEX"; 10 -> "DEC"; 8 -> "OCT"; else -> "BIN" }

    /** [v] wrapped to a signed word of [bits] (unsigned: just the word's bits) */
    fun wrap(v: Long, bits: Int, unsigned: Boolean = false): Long = if (bits >= 64) v else if (unsigned) v and mask(bits) else { val s = 64 - bits; (v shl s) shr s }
    private val TWO63 = java.math.BigInteger.ONE.shiftLeft(63)
    private fun mask(bits: Int) = if (bits >= 64) -1L else (1L shl bits) - 1

    /** the value in [base]: DEC signed; HEX and BIN in groups of 4 digits, OCT of 3 - the word's bits */
    fun format(v: Long, base: Int, bits: Int, unsigned: Boolean = false): String {
        val w = wrap(v, bits)
        if (base == 10) return if (unsigned) java.lang.Long.toUnsignedString(w and mask(bits)) else w.toString()
        val s = java.lang.Long.toUnsignedString(w and mask(bits), base).uppercase()
        return s.reversed().chunked(if (base == 8) 3 else 4).joinToString(" ").reversed()
    }

    /** bit [i] flipped (the bit grid) */
    fun flip(v: Long, i: Int, bits: Int, unsigned: Boolean = false): Long = wrap(v xor (1L shl i), bits, unsigned)

    private class P(val src: String, val base: Int, val bits: Int, val unsigned: Boolean) {
        var i = 0
        fun ws() { while (i < src.length && src[i].isWhitespace()) i++ }
        fun word(): String? { ws(); var e = i; while (e < src.length && src[e].isLetter()) e++; return if (e > i) src.substring(i, e).lowercase() else null }
        fun eatWord(w: String): Boolean { if (word() == w) { i += w.length; return true }; return false }
        fun eat(s: String): Boolean { ws(); if (src.startsWith(s, i)) { i += s.length; return true }; return false }
        fun w(v: Long) = wrap(v, bits, unsigned)
        val mk = mask(bits)

        fun parse(): Long {
            ws(); if (i >= src.length) throw CalcError("Missing a number at the end")
            val v = or()
            ws()
            if (i < src.length) throw CalcError(if (src[i] == ')') "Too many closing brackets" else "Unexpected '${src[i]}'")
            return v
        }
        fun or(): Long {
            var v = xor()
            while (true) v = when { eat("|") || eatWord("or") -> w(v or xor()); eatWord("nor") -> w((v or xor()).inv()); else -> return v }
        }
        fun xor(): Long { var v = and(); while (eatWord("xor")) v = w(v xor and()); return v }
        fun and(): Long {
            var v = shift()
            while (true) v = when { eat("&") || eatWord("and") -> w(v and shift()); eatWord("nand") -> w((v and shift()).inv()); else -> return v }
        }
        fun shift(): Long {
            var v = add()
            while (true) {
                v = when {
                    eat(">>>") -> { val n = count(add()); if (n == 0) v else w((v and mask(bits)) ushr n) }
                    eat("<<") -> w(v shl count(add()))
                    eat(">>") -> { val n = count(add()); if (unsigned) (if (n == 0) v else w((v and mk) ushr n)) else w(v shr n) }
                    else -> return v
                }
            }
        }
        /** a shift count modulo the word size */
        fun count(n: Long) = if (unsigned) java.lang.Long.remainderUnsigned(n and mk, bits.toLong()).toInt() else Math.floorMod(n, bits.toLong()).toInt()
        fun add(): Long {
            var v = mul()
            while (true) v = when { eat("+") -> w(v + mul()); eat("-") || eat("−") -> w(v - mul()); else -> return v }
        }
        fun mul(): Long {
            var v = unary()
            while (true) {
                v = when {
                    eat("*") || eat("×") -> w(v * unary())
                    eat("/") || eat("÷") -> { val d = unary(); if (d == 0L) throw CalcError("Can't divide by zero"); if (unsigned) w(java.lang.Long.divideUnsigned(v and mk, d and mk)) else w(v / d) }
                    eatWord("mod") || eat("%") -> { val d = unary(); if (d == 0L) throw CalcError("Can't divide by zero"); if (unsigned) w(java.lang.Long.remainderUnsigned(v and mk, d and mk)) else w(v % d) }
                    else -> return v
                }
            }
        }
        fun unary(): Long = when {
            eat("~") || eatWord("not") -> w(unary().inv())
            eat("-") || eat("−") -> w(-unary())
            eat("+") -> unary()
            else -> primary()
        }
        fun primary(): Long {
            ws()
            if (i >= src.length) throw CalcError("Missing a number at the end")
            if (src[i] == '(') { i++; val v = or(); ws(); if (i < src.length && src[i] == ')') i++ else if (i < src.length) throw CalcError("Unexpected '${src[i]}'"); return v }
            var b = base
            if (i + 1 < src.length && src[i] == '0' && src[i + 1].lowercaseChar() in "xbo" && i + 2 < src.length && Character.digit(src[i + 2], 16) >= 0) {
                b = when (src[i + 1].lowercaseChar()) { 'x' -> 16; 'b' -> 2; else -> 8 }; i += 2
            }
            val st = i
            while (i < src.length && (Character.digit(src[i], 16) >= 0 || src[i] == '_')) {
                // a word like "and" right after a decimal number isn't a digit run
                if (b != 16 && src[i].isLetter()) break
                i++
            }
            val digits = src.substring(st, i).replace("_", "")
            if (digits.isEmpty()) {
                val wd = word()
                throw CalcError(if (wd != null) "Unknown name '$wd'" else "Unexpected '${src[i]}'")
            }
            for (c in digits) if (Character.digit(c, b) < 0) throw CalcError("Unexpected '$c'")
            val big = BigInteger(digits, b)
            if (big.bitLength() > 64) throw CalcError("Number too big")
            if (b == 10 && !unsigned && big > TWO63) throw CalcError("Number too big")   // 1.1: a decimal number has to fit the signed word
            return w(big.toLong())
        }
    }

    /** a line typed in [base] in a word of [bits] -> the value */
    fun eval(src: String, base: Int = 10, bits: Int = 64, unsigned: Boolean = false): Long = P(src, base, bits, unsigned).parse()
}
