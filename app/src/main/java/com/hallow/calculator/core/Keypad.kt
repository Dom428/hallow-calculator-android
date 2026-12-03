// Hallow Calculator for Android - what each key does to the line on the display (the app's keypad and the home-screen mini calculator).
// The line keeps the display's own signs (× ÷ −); the engine reads them. Backspace takes a whole function name ("sin(") at once.
// After "=" the answer is the new line: a digit starts afresh, an operator carries on from the answer.
package com.hallow.calculator.core

object Keypad {
    val OPS = setOf("+", "−", "×", "÷", "^")
    val FUNCS = listOf("asin(", "acos(", "atan(", "√(", "sin(", "cos(", "tan(", "log(", "ln(", "abs(")

    data class State(val line: String = "", val done: Boolean = false)

    /** [key] pressed on [s]; [answer] is the last result as plain digits (after "=") */
    fun press(s: State, key: String): State {
        val line = s.line
        return when (key) {
            "AC" -> State()
            "⌫" -> State(back(line))
            "±" -> State(negateLast(line))
            "x²" -> State(append(line, "^2"))
            "1/x" -> State(if (line.isEmpty()) "1÷" else "1÷($line)")
            "√" -> State(start(s, "√("))
            in OPS -> {
                // a second operator replaces the first (5 + × 3 -> 5 × 3); a minus after an operator is a sign
                val l = line
                when {
                    l.isEmpty() -> State(if (key == "−") "−" else "")
                    key != "−" && l.last().toString() in OPS -> State(l.dropLast(1) + key)
                    else -> State(l + key)
                }
            }
            "%", "!", ")" -> State(if (line.isEmpty()) "" else line + key)
            "." -> {
                val tail = line.takeLastWhile { it.isDigit() || it == '.' }
                State(if (s.done) "0." else if (tail.contains('.')) line else if (tail.isEmpty()) "${line}0." else "$line.")
            }
            else -> {
                val k = when (key) { "sin", "cos", "tan", "asin", "acos", "atan", "ln", "log", "abs" -> "$key("; "π" -> "π"; else -> key }
                State(start(s, k))
            }
        }
    }

    /** digits, constants and functions start a new line after "=" */
    private fun start(s: State, k: String) = if (s.done) k else s.line + k
    private fun append(line: String, k: String) = if (line.isEmpty()) "" else line + k

    fun back(line: String): String {
        for (f in FUNCS) if (line.endsWith(f)) return line.dropLast(f.length)
        if (line.endsWith("ans")) return line.dropLast(3)
        return line.dropLast(1)
    }

    /** ± : the last number gets (or loses) a minus */
    fun negateLast(line: String): String {
        if (line.isEmpty()) return "−"
        var i = line.length
        while (i > 0 && (line[i - 1].isDigit() || line[i - 1] == '.')) i--
        if (i == line.length) return line + "−"
        return if (i > 0 && line[i - 1] == '−' && (i == 1 || line[i - 2].toString() in OPS || line[i - 2] == '(')) line.removeRange(i - 1, i)
            else line.substring(0, i) + "−" + line.substring(i)
    }

    /** open parentheses still waiting for a ")" (the display shows them faintly) */
    fun open(line: String): Int = maxOf(0, line.count { it == '(' } - line.count { it == ')' })
}
