// Hallow Calculator for Android - the frame around every screen: the name at the top with History and Settings, the screen, a toast,
// and the bottom navigation (Calculator, Convert, Gamer, Date, Graph). Every screen is a plain composable over the Model, so the screenshot
// tests draw them with made-up data.
package com.hallow.calculator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val NAV = listOf(Triple("calc", "Calculator", "calculator"), Triple("convert", "Convert", "right-left"), Triple("gamer", "Gamer", "gamepad"),
    Triple("date", "Date", "calendar-days"), Triple("graph", "Graph", "chart-line"))

@Composable fun Root(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize().background(P.bg)) { content() }

/** [compact]: landscape - a slimmer top bar and the tabs as a thin row */
@Composable
fun Shell(tab: String, onTab: (String) -> Unit, onHistory: () -> Unit, onSettings: () -> Unit, toast: String? = null, title: String? = null, onBack: (() -> Unit)? = null,
          compact: Boolean = false, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(P.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = if (onBack != null) 6.dp else 20.dp, end = 8.dp, top = if (compact) 0.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) { IconAction("arrow-left", "Back", onBack, tint = P.text); Spacer(Modifier.width(4.dp)) }
            if (title != null) Title(title, Modifier.weight(1f).padding(vertical = 8.dp), size = 20)
            else Row(Modifier.weight(1f).padding(vertical = if (compact) 6.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("HALLOW", color = P.accentText, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(" CALCULATOR", color = P.text, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onBack == null) {
                if (compact) for ((id, label, icon) in NAV) IconAction(icon, label, { onTab(id) }, tint = if (id == tab) P.accentText else P.muted)
                IconAction("clock-rotate-left", "History", onHistory)
                IconAction("gear", "Settings", onSettings)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            content()
            if (toast != null) Box(Modifier.align(Alignment.BottomCenter).padding(16.dp).clip(RoundedCornerShape(10.dp)).background(if (P.dark) P.panelHi else P.text).padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(toast, color = if (P.dark) P.text else P.bg, fontSize = 14.sp)
            }
        }
        val labelSize = with(LocalDensity.current) { (11f * minOf(fontScale, 1.15f) / fontScale).sp }
        if (onBack == null && !compact) Row(Modifier.fillMaxWidth().background(P.panel).navigationBarsPadding().padding(horizontal = 2.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceAround) {
            for ((id, label, icon) in NAV) {
                val on = id == tab
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = label) { onTab(id) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) P.accent.copy(alpha = 0.16f) else P.panel).padding(horizontal = 12.dp, vertical = 5.dp)) { FaIcon(icon, if (on) P.accentText else P.muted, 18.dp) }
                    Spacer(Modifier.height(3.dp))
                    Text(label, color = if (on) P.text else P.muted, fontSize = labelSize, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** a scrolling page with the Hallow margins */
@Composable fun Page(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }

@Composable fun Off(text: String, icon: String = "circle-info") = Card { Row(verticalAlignment = Alignment.CenterVertically) { FaIcon(icon, P.muted, 16.dp); Spacer(Modifier.width(12.dp)); MutedText(text, size = 13, modifier = Modifier.weight(1f)) } }
