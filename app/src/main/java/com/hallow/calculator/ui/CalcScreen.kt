// Hallow Calculator for Android - the calculator: the history tape, the display (swipe it sideways to delete, tap the keyboard to type
// "12% of 84" or "5 km in miles", hold the answer to copy it), the memory row and big touch keys. Basic, Scientific or Programmer;
// turned sideways it's always the scientific layout, keys beside each other.
package com.hallow.calculator.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallow.calculator.core.Num
import com.hallow.calculator.core.Programmer

private val BASIC = listOf(listOf("AC", "(", ")", "÷"), listOf("7", "8", "9", "×"), listOf("4", "5", "6", "−"), listOf("1", "2", "3", "+"), listOf("%", "0", ".", "="))
private val SCI = listOf(listOf("sin", "cos", "tan", "ln", "log"), listOf("asin", "acos", "atan", "√", "x²"), listOf("π", "e", "^", "!", "1/x"))
private val SCI_WIDE = listOf(listOf("sin", "cos", "tan", "π", "e"), listOf("asin", "acos", "atan", "ln", "log"), listOf("√", "x²", "^", "!", "1/x"), listOf("±", "ans", "mod", "(", ")"))
private val BASIC_WIDE = listOf(listOf("7", "8", "9", "÷", "AC"), listOf("4", "5", "6", "×", "⌫"), listOf("1", "2", "3", "−", "%"), listOf("0", ".", "±", "+", "="))
private val PROG = listOf(listOf("A", "B", "C", "D", "E", "F"), listOf("and", "or", "xor", "not", "<<", ">>"), listOf("7", "8", "9", "(", ")", "÷"),
    listOf("4", "5", "6", "mod", "⌫", "×"), listOf("1", "2", "3", "AC", ">>>", "−"), listOf("0", "nand", "nor", "~", "+", "="))
private val MEMORY = listOf("MC", "MR", "M+", "M−", "MS")

@Composable fun rememberTap(m: Model): () -> Unit {
    val view = LocalView.current
    return { if (m.s.haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
}

@Composable
fun CalcScreen(m: Model, landscape: Boolean) {
    val tap = rememberTap(m)
    val press: (String) -> Unit = { k -> tap(); if (k == "⌫") m.back() else m.key(k) }
    if (landscape) {
        Row(Modifier.fillMaxSize().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Display(m, compact = true, tap = tap)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Pill(if (m.degrees) "DEG" else "RAD", true) { tap(); m.setDeg(!m.degrees) }
                    Spacer(Modifier.width(4.dp))
                    MemoryRow(m, press, Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Keys(SCI_WIDE, press, Modifier.weight(1f), small = true)
            }
            Keys(BASIC_WIDE, press, Modifier.weight(1f).fillMaxHeight(), small = true)
        }
        return
    }
    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            for ((id, label) in listOf("basic" to "Basic", "scientific" to "Scientific", "programmer" to "Programmer")) Pill(label, m.mode == id) { tap(); m.chooseMode(id) }
            if (m.mode == "scientific") { Spacer(Modifier.width(8.dp)); Pill(if (m.degrees) "DEG" else "RAD", false, icon = "rotate") { tap(); m.setDeg(!m.degrees) } }
        }
        if (m.mode == "programmer") { Programmer(m, press, tap); return@Column }
        Tape(m, Modifier.weight(if (m.mode == "scientific") 0.4f else 1f))
        Display(m, compact = false, tap = tap)
        Spacer(Modifier.height(4.dp))
        MemoryRow(m, press, Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp))
        if (m.mode == "scientific") { Keys(SCI, press, Modifier.fillMaxWidth().weight(1.3f), small = true); Spacer(Modifier.height(5.dp)) }
        Keys(BASIC, press, Modifier.fillMaxWidth().weight(if (m.mode == "scientific") 2.6f else 3.2f))
    }
}

/** the last few lines, oldest at the top, newest right above the display; a tap puts a line back */
@Composable fun Tape(m: Model, modifier: Modifier) = BoxWithConstraints(modifier.fillMaxWidth().clipToBounds(), contentAlignment = Alignment.BottomEnd) {
    // only whole lines: as many as fit
    val rowH = 14f * LocalDensity.current.fontScale * 1.35f + 6f
    val fit = (maxHeight.value / rowH).toInt().coerceIn(0, 4)
    Column(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Bottom, unbounded = true).padding(horizontal = 8.dp), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.End) {
        for (e in m.history.take(fit).reversed()) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { m.pick(e) }.padding(vertical = 3.dp, horizontal = 4.dp), horizontalArrangement = Arrangement.End) {
                Text(e.expr, color = P.muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text("  =  " + Num.group(e.result), color = P.soft, fontSize = 14.sp, maxLines = 1)
            }
        }
    }
}

/** the line and its answer: swipe sideways to delete, the keyboard icon to type, hold the answer to copy it */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Display(m: Model, compact: Boolean, tap: () -> Unit) {
    val clip = LocalClipboardManager.current
    val step = with(LocalDensity.current) { 56.dp.toPx() }
    val focus = remember { FocusRequester() }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(P.panel)
        .pointerInput(Unit) {
            var acc = 0f
            detectHorizontalDragGestures(onDragStart = { acc = 0f }) { _, dx ->
                acc += dx
                if (Math.abs(acc) >= step) { acc = 0f; tap(); m.back() }
            }
        }.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction("keyboard", if (m.typing) "Hide the keyboard" else "Type a line", { m.typing = !m.typing }, tint = if (m.typing) P.accentText else P.muted, size = 40)
            if (m.mem.signum() != 0) Text("M", color = P.accentText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 2.dp))
            Spacer(Modifier.weight(1f))
            IconAction("delete-left", "Delete", { tap(); m.back() }, tint = P.muted, size = 40)
        }
        val lineSize = if (compact) 22 else if (m.result != null) 24 else 38
        val lineText = m.line.ifEmpty { if (m.typing) "" else "0" }
        if (m.typing) {
            BasicTextField(m.line, { m.typed(it) }, singleLine = true, cursorBrush = SolidColor(P.accent),
                visualTransformation = if (m.groupDigits) GroupDigits else androidx.compose.ui.text.input.VisualTransformation.None,
                textStyle = TextStyle(color = P.text, fontSize = 26.sp, textAlign = TextAlign.End),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onDone = { m.equals() }),
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp).focusRequester(focus),
                decorationBox = { inner -> Box(contentAlignment = Alignment.CenterEnd) { if (m.line.isEmpty()) Text("12% of 84, 5 km in miles, 3h 20m + 45m", color = P.muted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); inner() } })
        } else Text(m.shown(lineText), color = if (m.result != null) P.muted else P.text, fontSize = autoSize(m.shown(lineText), lineSize).sp, textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp))
        val answer = m.result
        when {
            m.error != null -> Text(m.error!!, color = P.bad, fontSize = 15.sp, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp), maxLines = 2)
            answer != null -> Text(m.shown(answer), color = P.text, fontSize = autoSize(m.shown(answer), if (compact) 30 else 44).sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1,
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp).combinedClickable(onClick = {}, onLongClick = { clip.setText(AnnotatedString(answer)); m.toast = "Copied" }))
            else -> Text(m.shown(m.preview), color = P.muted, fontSize = 20.sp, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().heightIn(min = 26.dp).padding(start = 8.dp, top = 2.dp))
        }
    }
}

/** long lines get smaller so they fit */
fun autoSize(text: String, base: Int): Int = when {
    text.length <= 10 -> base
    text.length <= 14 -> (base * 0.8f).toInt()
    text.length <= 20 -> (base * 0.62f).toInt()
    else -> maxOf(16, (base * 0.5f).toInt())
}

@Composable fun MemoryRow(m: Model, press: (String) -> Unit, modifier: Modifier) =
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween) {
        for (k in MEMORY) Box(Modifier.weight(1f).heightIn(min = 32.dp).clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = k) { press(k) }, contentAlignment = Alignment.Center) {
            Text(k, color = if (k == "MR" && m.mem.signum() != 0) P.accentText else P.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }

/** a grid of keys, filling [modifier]'s height; digits on Panel, operators in the accent, "=" the one accent fill */
@Composable
fun Keys(rows: List<List<String>>, press: (String) -> Unit, modifier: Modifier, small: Boolean = false, enabled: (String) -> Boolean = { true }) =
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (r in rows) Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (k in r) Key(k, press, Modifier.weight(1f).fillMaxHeight(), small, enabled(k))
        }
    }

private val LABELS = mapOf("⌫" to "Delete", "AC" to "Clear", "√" to "Square root", "x²" to "Squared", "1/x" to "One over", "^" to "Power", "!" to "Factorial", "±" to "Change sign")

@Composable
fun Key(k: String, press: (String) -> Unit, modifier: Modifier, small: Boolean, enabled: Boolean = true) {
    val op = k in setOf("+", "−", "×", "÷", "^", "%")
    val eq = k == "="
    val digit = k.length == 1 && (k[0].isDigit() || k == ".")
    val bg = when { eq -> P.accent; digit -> P.panelHi; else -> P.panel }
    val fg = when { !enabled -> P.line; eq -> P.onAccent; op -> P.accentText; k == "AC" -> P.bad; digit -> P.text; else -> P.soft }
    BoxWithConstraints(modifier.heightIn(min = 34.dp).clip(RoundedCornerShape(14.dp)).background(bg).clickable(enabled = enabled, onClickLabel = LABELS[k] ?: k) { press(k) }, contentAlignment = Alignment.Center) {
        // keys are fixed touch targets: their labels follow the phone's text size up to 1.15x, and always fit the key
        val base = if (small) (if (k.length > 3) 14f else 18f) else (if (digit || op || eq) 28f else 22f)
        val scale = LocalDensity.current.fontScale
        val fit = minOf(base * minOf(scale, 1.15f), maxHeight.value * 0.56f, maxWidth.value / (maxOf(k.length, 2) * 0.62f))
        if (k == "⌫") FaIcon("delete-left", fg, minOf(if (small) 18f else 22f, maxHeight.value * 0.5f).dp, desc = "Delete")
        else Text(k, color = fg, fontSize = (fit / scale).sp, lineHeight = (fit / scale * 1.1f).sp, fontWeight = if (digit) FontWeight.Normal else FontWeight.Medium, maxLines = 1)
    }
}

/** programmer mode: the line, the value in all four bases (tap one to type in it), the word size, the bits (tap to flip) and the keys */
@Composable
fun Programmer(m: Model, press: (String) -> Unit, tap: () -> Unit) {
    val v = m.progNow
    BoxWithConstraints(Modifier.fillMaxSize()) {
    // on a short screen the bits fold away behind a "Bits" pill, so the keys keep their size
    val roomy = maxHeight >= 600.dp
    val showBits = if (roomy) !m.bitsHidden else m.bitsShown
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(P.panel).padding(horizontal = 14.dp, vertical = 10.dp)) {
            // 1.1: signed or unsigned - the same bits, read the other way
            Row(verticalAlignment = Alignment.CenterVertically) {
                for ((label, u) in listOf("Signed" to false, "Unsigned" to true)) {
                    val on = m.progUnsigned == u
                    Text(label, color = if (on) P.text else P.muted, fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) P.panelHi else Color.Transparent)
                            .clickable(onClickLabel = if (u) "Read the bits unsigned" else "Read the bits signed") { tap(); m.setUnsigned(u) }.padding(horizontal = 10.dp, vertical = 4.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(m.progLine.ifEmpty { "0" }, color = P.text, fontSize = autoSize(m.progLine, if (roomy) 30 else 24).sp, textAlign = TextAlign.End, maxLines = 2, modifier = Modifier.weight(1f))
            }
            if (m.progError != null) Text(m.progError!!, color = P.bad, fontSize = 14.sp, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            for (b in Programmer.BASES) {
                val on = b == m.progBase
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (on) P.accent.copy(alpha = 0.14f) else Color.Transparent).clickable { tap(); m.setBase(b) }.padding(horizontal = 8.dp, vertical = if (roomy) 3.dp else 1.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(Programmer.baseName(b), color = if (on) P.accentText else P.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(40.dp))
                    Text(if (v == null) "" else Programmer.format(v, b, m.progBits, m.progUnsigned), color = if (on) P.text else P.soft, fontSize = if (b == 2) 11.sp else 14.sp, fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.End, modifier = Modifier.weight(1f), maxLines = if (b == 2) 2 else 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            for (w in Programmer.WORDS) Pill("$w-bit", m.progBits == w) { tap(); m.setBits(w) }
            Pill("Bits", showBits, icon = "hashtag") { tap(); if (roomy) m.bitsHidden = !m.bitsHidden else m.bitsShown = !m.bitsShown }
        }
        if (showBits) Bits(v ?: 0L, m.progBits) { tap(); m.flip(it) }
        Spacer(Modifier.height(6.dp))
        val digits = "0123456789ABCDEF".take(m.progBase)
        Keys(PROG, press, Modifier.fillMaxWidth().weight(1f), small = true) { k -> !(k.length == 1 && k[0].isLetterOrDigit() && k[0] !in digits) }
    }
}
}

/** the word's bits, 16 a row, highest first; a tap flips one */
@Composable
fun Bits(v: Long, bits: Int, onFlip: (Int) -> Unit) =
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (row in (bits - 1 downTo 0).chunked(16)) Row(Modifier.fillMaxWidth()) {
            for (i in row) {
                val on = (v ushr i) and 1L == 1L
                Box(Modifier.weight(1f).height(20.dp).clickable(onClickLabel = "Bit $i") { onFlip(i) }.padding(horizontal = if (i % 4 == 0) 0.dp else 0.dp), contentAlignment = Alignment.Center) {
                    Text(if (on) "1" else "0", color = if (on) P.accentText else P.muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                }
                if (i % 4 == 0 && i % 16 != 0) Spacer(Modifier.width(5.dp))
            }
        }
    }
