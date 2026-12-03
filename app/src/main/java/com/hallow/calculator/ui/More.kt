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
    if (m.history.isEmpty()) { if (m.undo == null) Off(if (m.s.keepHistory) "Nothing yet - every line you work out appears here." else "History is off in Settings.", "clock-rotate-left"); return@Page }
    Card {
        for (e in m.history) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Use this line") { m.pick(e) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(e.expr, color = P.muted, fontSize = 14.sp, textAlign = TextAlign.End, maxLines = 2)
                Text("= " + Num.group(e.result), color = P.text, fontSize = 18.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, maxLines = 2)
            }
            Spacer(Modifier.width(4.dp))
            IconAction("copy", "Copy the answer", { clip.setText(AnnotatedString(e.result)); m.toast = "Copied" }, tint = P.muted)
        }
    }
    Ghost("Clear history", { ask = true }, icon = "trash-can", color = P.bad)
    if (ask) AlertDialog(onDismissRequest = { ask = false }, containerColor = P.panel,
        title = { Text("Clear the history?", color = P.text) },
        text = { Text("All ${m.history.size} lines go. You can undo it right after.", color = P.soft) },
        confirmButton = { Ghost("Clear", { ask = false; m.clearHistory() }, color = P.bad) },
        dismissButton = { Ghost("Cancel", { ask = false }) })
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
        SwitchRow("Keep a history", "The last 200 lines, on this phone only", m.s.keepHistory, icon = "clock-rotate-left") { m.s.keepHistory = it; if (!it) m.history = emptyList(); m.tick++ }
    }
    Section("Currency")
    Card {
        SwitchRow("Currency conversion", "Off by default. When on, the European Central Bank's daily rates are fetched (no account, no key) - at most once a day, and the last rates work offline.",
            m.s.currency, icon = "coins") { onCurrency(it) }
        m.ratesLine()?.let { MutedText(it, modifier = Modifier.padding(start = 50.dp, bottom = 4.dp)) }
        if (m.s.currency) Ghost("Update the rates now", onRefresh, icon = "rotate", modifier = Modifier.padding(start = 38.dp))
    }
    Section("About")
    Card {
        ListRow("calculator", "Hallow Calculator $version", "The same calculation rules as Hallow Calculator on your PC")
        ListRow("shield-halved", "Private", "No account, no ads, no analytics. Nothing leaves the phone - the only network use is the currency rates, once you turn them on.")
        ListRow("circle-info", "Shows its status in Hallow Hub", "Just \"Ready\" - never a calculation")
        MutedText("Icons: Font Awesome Free 7.3.1 by Fonticons, Inc. (CC BY 4.0)", size = 11, modifier = Modifier.padding(top = 6.dp))
    }
}
