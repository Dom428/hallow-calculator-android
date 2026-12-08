// Hallow Calculator for Android - the History page (every line and its answer, newest first, at most 200; a tap puts the line back, the
// copy icon copies the answer; Clear asks first and can be undone right after) and Settings (angles, haptics, history, currency - off by
// default - and what the app does and doesn't do).
package com.hallow.calculator.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallow.calculator.core.History
import com.hallow.calculator.core.Num

@Composable
fun HistoryScreen(m: Model, askClear: Boolean = false) = Page {
    val clip = LocalClipboardManager.current
    var ask by remember { mutableStateOf(askClear) }
    if (m.undo != null) Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MutedText("History cleared", size = 13, modifier = Modifier.weight(1f))
            SoftButton("Undo", { m.undoClear() }, icon = "rotate")
        }
    }
    if (m.history.isEmpty()) {
        if (m.undo == null) Off(if (m.s.keepHistory) "Nothing yet - every line you work out appears here." else "History is off in Settings.", "clock-rotate-left")
        NamesCard(m)
        return@Page
    }
    // 1.1: search (line or answer, any case; 1234 also finds 1,234) and pins (on top, kept when the history is cleared)
    Field(m.historyQuery, { m.historyQuery = it }, "Search the history")
    val shown = History.search(m.history, m.historyQuery)
    if (shown.isEmpty()) MutedText("Nothing matches \"${m.historyQuery.trim()}\"", size = 13, modifier = Modifier.padding(horizontal = 4.dp))
    else Card {
        for (e in shown) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Use this line") { m.pick(e) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction("thumbtack", if (e.pinned) "Unpin" else "Pin to the top", { m.togglePin(e) }, tint = if (e.pinned) P.accentText else P.muted.copy(alpha = 0.6f), size = 40)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(e.expr, color = P.muted, fontSize = 14.sp, textAlign = TextAlign.End, maxLines = 2)
                Text("= " + Num.group(e.result), color = P.text, fontSize = 18.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, maxLines = 2)
            }
            Spacer(Modifier.width(4.dp))
            IconAction("copy", "Copy the answer", { clip.setText(AnnotatedString(e.result)); m.toast = "Copied" }, tint = P.muted)
        }
    }
    NamesCard(m)
    Ghost("Clear history", { ask = true }, icon = "trash-can", color = P.bad)
    if (ask) AlertDialog(onDismissRequest = { ask = false }, containerColor = P.panel,
        title = { Text("Clear the history?", color = P.text) },
        text = { val pins = m.history.count { it.pinned }; val loose = m.history.size - pins
            Text((if (loose == 1) "The 1 line" else "All $loose lines") + " on the tape go" + (if (pins > 0) " (the pinned ones stay)" else "") + ". You can undo it right after.", color = P.soft) },
        confirmButton = { Ghost("Clear", { ask = false; m.clearHistory() }, color = P.bad) },
        dismissButton = { Ghost("Cancel", { ask = false }) })
}

/** the kept names ("rent = 1450"): each with its value, forget one with its x */
@Composable
fun NamesCard(m: Model) {
    if (m.vars.isEmpty()) return
    Section("Names", top = 4, icon = "hashtag")
    Card {
        for ((n, v) in m.vars.toSortedMap()) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$n = " + Num.group(Num.show(v)), color = P.text, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1)
            IconAction("xmark", "Forget $n", { m.forgetName(n) }, tint = P.muted, size = 40)
        }
        MutedText("Type name = a number (rent = 1450), then use it: rent * 12", size = 11)
    }
}

@Composable
fun SettingsScreen(m: Model, version: String, onCurrency: (Boolean) -> Unit, onRefresh: () -> Unit) = Page {
    @Suppress("UNUSED_VARIABLE") val t = m.tick
    Section("Calculator", top = 4)
    Card {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Lead("rotate"); Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) { Body("Angles"); MutedText("For sin, cos, tan and their inverses") }
            Pill("DEG", m.degrees) { m.setDeg(true) }; Pill("RAD", !m.degrees) { m.setDeg(false) }
        }
        SwitchRow("Haptics", "A light tap on every key", m.s.haptics, icon = "mobile-screen") { m.s.haptics = it; m.tick++ }
        SwitchRow("Keep a history", "The last 200 lines (and pinned ones) and the names you keep, on this phone only", m.s.keepHistory, icon = "clock-rotate-left") { m.s.keepHistory = it; if (!it) m.history = emptyList(); m.tick++ }
        SwitchRow("Group digits in the box", "1234567 shows as 1,234,567 while you type; the history and copy keep it plain", m.groupDigits, icon = "hashtag") { m.setGrouping(it) }
    }
    Section("Currency")
    Card {
        SwitchRow("Currency conversion", "Off by default. When on, it uses the rates you type in Convert > Currency (nothing is downloaded), or the European Central Bank's daily rates if you pick them below.",
            m.s.currency, icon = "coins") { onCurrency(it) }
        if (m.s.currency) {
            Row(Modifier.padding(start = 46.dp, top = 2.dp)) {
                Pill("Rates I type", m.s.ratesSource == "mine") { m.setRatesSource("mine") }
                Pill("ECB download", m.s.ratesSource == "ecb") { m.setRatesSource("ecb"); onRefresh() }
            }
            MutedText(if (m.s.ratesSource == "mine") "You type the rates; they stay on this phone and nothing is downloaded."
                else "The ECB's public reference rates, at most once a day (no account, no key); the last rates work offline.", size = 11, modifier = Modifier.padding(start = 50.dp, top = 4.dp))
        }
        m.ratesLine()?.let { MutedText(it, modifier = Modifier.padding(start = 50.dp, bottom = 4.dp, top = 2.dp)) }
        if (m.s.currency && m.s.ratesSource == "ecb") Ghost("Update the rates now", onRefresh, icon = "rotate", modifier = Modifier.padding(start = 38.dp))
    }
    UpdateSettings()   // 1.2
    Section("About")
    Card {
        ListRow("calculator", "Hallow Calculator $version", "The same calculation rules as Hallow Calculator on your PC")
        ListRow("shield-halved", "Private", "No account, no ads, no analytics. Nothing leaves the phone - the only network use is the ECB's currency rates, and only if you pick them.")
        ListRow("circle-info", "Shows its status in Hallow Hub", "Just \"Ready\" - never a calculation")
        MutedText("Icons: Font Awesome Free 7.3.1 by Fonticons, Inc. (CC BY 4.0)", size = 11, modifier = Modifier.padding(top = 6.dp))
    }
}
