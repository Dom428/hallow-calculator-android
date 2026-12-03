// Hallow Calculator for Android - the tool tabs: the unit converter (currency only when it's turned on), the gamer tools (sensitivity
// by game, DPI and cm/360; FPS and frame time; aspect ratio and resolution scale; stream bitrate to GB an hour) and date mode (between two
// dates; add or subtract). The answers follow the shared engine rules' rounding.
package com.hallow.calculator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallow.calculator.core.Dates
import com.hallow.calculator.core.Gamer
import com.hallow.calculator.core.Rates
import com.hallow.calculator.core.Units
import java.math.BigDecimal

/** a picker: the current choice in a soft button, the options in a menu. [options]: id, label, muted detail, enabled */
@Composable
fun Choice(label: String, value: String, options: List<Opt>, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(P.panelHi).clickable(onClickLabel = label) { open = true }.padding(horizontal = 12.dp, vertical = 7.dp)) {
            Text(label.uppercase(), color = P.muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(options.firstOrNull { it.id == value }?.label ?: value, color = P.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                FaIcon("chevron-down", P.muted, 12.dp)
            }
        }
        DropdownMenu(open, { open = false }) {
            for (o in options) DropdownMenuItem(enabled = o.enabled, onClick = { open = false; onPick(o.id) }, text = {
                Column { Text(o.label, color = if (o.enabled) P.text else P.muted, fontSize = 15.sp); if (o.detail != null) Text(o.detail, color = P.muted, fontSize = 12.sp) }
            })
        }
    }
}

data class Opt(val id: String, val label: String, val detail: String? = null, val enabled: Boolean = true)

@Composable fun NumField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, text: Boolean = false) =
    Field(value, onChange, label, modifier, keyboard = if (text) KeyboardType.Text else KeyboardType.Decimal)

/** a result row: label on the left, the value on the right */
@Composable fun Out(label: String, value: String, big: Boolean = false, accent: Boolean = false) =
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        MutedText(label, size = 13, modifier = Modifier.weight(1f), maxLines = 2)
        Spacer(Modifier.width(10.dp))
        Text(value, color = if (accent) P.accentText else P.text, fontSize = if (big) 24.sp else 15.sp, fontWeight = if (big) FontWeight.SemiBold else FontWeight.Medium, maxLines = 2)
    }

// ---------------------------------------------------------------- convert
@Composable
fun ConvertScreen(m: Model, onSettings: () -> Unit) = Page {
    @Suppress("UNUSED_VARIABLE") val t = m.tick
    val cats = Units.table.cats + Rates.CAT
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        for (c in cats) Pill(Units.catLabel(c), m.convCat == c) { m.setCat(c) }
    }
    if (m.convCat == Rates.CAT && m.rates() == null) {
        Off(if (m.s.currency) "No rates yet - they're fetched from the European Central Bank once a day while the app is open." else Rates.OFF, "coins")
        if (!m.s.currency) Ghost("Open Settings", onSettings, icon = "gear")
        return@Page
    }
    val units = m.units(m.convCat)
    val opts = units.map { Opt(it.sym, it.sym, it.name) }
    Card {
        NumField(m.convValue, { m.convValue = it }, "Value", text = true)
        Spacer(Modifier.padding(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Choice("From", m.convFrom, opts, { m.convFrom = it }, Modifier.weight(1f))
            IconAction("right-left", "Swap", { m.swap() })
            Choice("To", m.convTo, opts, { m.convTo = it }, Modifier.weight(1f))
        }
        Spacer(Modifier.padding(6.dp))
        m.unitOf(m.convTo)?.let { to -> Text(m.converted(to), color = P.text, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, maxLines = 2) }
        if (m.convCat == Rates.CAT) m.ratesLine()?.let { MutedText(it) }
    }
    Section("Every unit", top = 4)
    Card { for (u in units) Out(u.name, m.converted(u)) }
}

// ---------------------------------------------------------------- gamer
@Composable
fun GamerScreen(m: Model, onSaved: () -> Unit) = Page {
    val gameOpts = m.games.map { g -> Opt(g.id, g.name, when { g.yaw == null -> "not known yet - use Custom yaw"; g.status == "approximate" -> "approximate · ${g.scale}"; else -> g.scale }, g.yaw != null) } +
        Opt("custom", "Custom yaw", "degrees per count at sensitivity 1")
    Section("Sensitivity", top = 4, icon = "computer-mouse")
    Card {
        Choice("From game", m.gameA, gameOpts, { m.gameA = it; m.saveSensForm() })
        if (m.game(m.gameA)?.status == "approximate") MutedText("Approximate yaw (community-measured)", size = 11)
        if (m.gameA == "custom") NumField(m.yawA, { m.yawA = it; m.saveSensForm() }, "Yaw (from)", Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField(m.sensA, { m.sensA = it; m.saveSensForm() }, "Sensitivity", Modifier.weight(1f))
            NumField(m.dpiA, { m.dpiA = it; m.saveSensForm() }, "DPI", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.Center) { IconAction("arrows-up-down", "Swap games", { m.swapGames(); m.saveSensForm() }) }
        Choice("To game", m.gameB, gameOpts, { m.gameB = it; m.saveSensForm() })
        if (m.game(m.gameB)?.status == "approximate") MutedText("Approximate yaw (community-measured)", size = 11)
        if (m.gameB == "custom") NumField(m.yawB, { m.yawB = it; m.saveSensForm() }, "Yaw (to)", Modifier.padding(top = 6.dp))
        NumField(m.dpiB, { m.dpiB = it; m.saveSensForm() }, "DPI (to)", Modifier.padding(top = 6.dp))
        Spacer(Modifier.padding(4.dp))
        val r = m.sens()
        r.onSuccess { s ->
            Out("${m.gameName(m.gameB)} sensitivity", Gamer.sensText(s.sensB), big = true, accent = true)
            Out("cm per 360°", Gamer.distText(s.cm360))
            Out("inches per 360°", Gamer.distText(s.in360))
            Out("eDPI", "${Gamer.distText(s.edpiA)} → ${Gamer.distText(s.edpiB)}")
        }.onFailure { MutedText(it.message ?: "", color = P.bad) }
        Ghost("Show on the home-screen widget", { m.s.sensFav = m.sensForm(); onSaved() }, icon = "star")
    }

    Section("FPS and frame time", icon = "stopwatch")
    Card {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField(m.fps, { m.fps = it }, "FPS", Modifier.weight(1f))
            NumField(m.ms, { m.ms = it }, "ms per frame", Modifier.weight(1f))
        }
        m.fps.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }?.let { Out("${m.fps.trim()} fps", Gamer.msText(Gamer.frameMs(it)) + " ms") }
        m.ms.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }?.let { Out("${m.ms.trim()} ms", Gamer.fpsText(Gamer.fps(it)) + " fps") }
        Section("Refresh-rate budget", top = 8)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (hz in Gamer.REFRESH) Column(Modifier.clip(RoundedCornerShape(8.dp)).background(P.panelHi).padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$hz Hz", color = P.muted, fontSize = 11.sp, maxLines = 1)
                Text(Gamer.msText(Gamer.frameMs(BigDecimal(hz))) + " ms", color = P.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }

    Section("Aspect ratio and resolution", icon = "display")
    Card {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField(m.resW, { m.resW = it }, "Width", Modifier.weight(1f))
            NumField(m.resH, { m.resH = it }, "Height", Modifier.weight(1f))
            NumField(m.resScale, { m.resScale = it }, "Scale %", Modifier.weight(1f))
        }
        val w = m.resW.trim().toLongOrNull(); val h = m.resH.trim().toLongOrNull()
        if (w != null && h != null && w > 0 && h > 0) {
            val a = Gamer.aspect(w, h)
            Out("Aspect ratio", a.text(), big = true)
            Out("Width ÷ height", com.hallow.calculator.core.Num.fixed(a.decimal, 4))
            Out("Pixels", com.hallow.calculator.core.Num.group(Gamer.pixels(w, h).toString()))
            m.resScale.trim().toBigDecimalOrNull()?.takeIf { it.signum() > 0 }?.let { p ->
                val (sw, sh) = Gamer.scale(w, h, p)
                Out("At ${m.resScale.trim()}% render scale", "$sw × $sh")
                Out("Share of the pixels", com.hallow.calculator.core.Num.fixed(Gamer.pixelPercent(p), 2) + "%")
            }
        } else MutedText("Type a width and a height")
    }

    Section("Stream and recording size", icon = "video")
    Card {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField(m.kbps, { m.kbps = it }, "Bitrate (kbps)", Modifier.weight(1f))
            NumField(m.hours, { m.hours = it }, "Hours", Modifier.weight(1f))
        }
        m.kbps.trim().toBigDecimalOrNull()?.takeIf { it.signum() > 0 }?.let { k ->
            val b = Gamer.bitrate(k)
            Out("GB per hour", Gamer.gbText(b.gbPerHour), big = true)
            Out("GiB per hour", Gamer.gbText(b.gibPerHour))
            Out("MB per minute", Gamer.gbText(b.mbPerMinute))
            m.hours.trim().toBigDecimalOrNull()?.takeIf { it.signum() > 0 }?.let { h -> Out("${m.hours.trim()} h", Gamer.gbText(Gamer.sizeFor(k, h)) + " GB") }
        }
    }
}

// ---------------------------------------------------------------- dates
@Composable
fun DateScreen(m: Model) = Page {
    Row { Pill("Between two dates", m.dateMode == "between") { m.dateMode = "between" }; Pill("Add or subtract", m.dateMode == "add") { m.dateMode = "add" } }
    val today = m.today().toString()
    if (m.dateMode == "between") {
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) { NumField(m.dateA, { m.dateA = it }, "From (YYYY-MM-DD)", Modifier.weight(1f), text = true); Ghost("Today", { m.dateA = today }) }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) { NumField(m.dateB, { m.dateB = it }, "To (YYYY-MM-DD)", Modifier.weight(1f), text = true); Ghost("Today", { m.dateB = today }) }
            if (m.dateA.isBlank() || m.dateB.isBlank()) MutedText("An empty date means today ($today)", size = 11, modifier = Modifier.padding(top = 4.dp))
        }
        m.between().onSuccess { b ->
            Card {
                Text(b.words(), color = P.text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                if (b.swapped) MutedText("The first date is the later one")
                Spacer(Modifier.padding(3.dp))
                Out("Total days", Dates.plural(b.totalDays, "day"))
                Out("Weeks", b.weeksText())
                Out("Weekdays (Monday to Friday)", Dates.plural(b.weekdays, "weekday"))
            }
        }.onFailure { Off(it.message ?: "", "circle-info") }
    } else {
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) { NumField(m.addDate, { m.addDate = it }, "Date (YYYY-MM-DD)", Modifier.weight(1f), text = true); Ghost("Today", { m.addDate = today }) }
            Row(Modifier.padding(vertical = 6.dp)) { Pill("Add", !m.addMinus, icon = "plus") { m.addMinus = false }; Pill("Subtract", m.addMinus, icon = "minus") { m.addMinus = true } }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NumField(m.addYears, { m.addYears = it }, "Years", Modifier.weight(1f)); NumField(m.addMonths, { m.addMonths = it }, "Months", Modifier.weight(1f))
            }
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NumField(m.addWeeks, { m.addWeeks = it }, "Weeks", Modifier.weight(1f)); NumField(m.addDays, { m.addDays = it }, "Days", Modifier.weight(1f))
            }
        }
        m.added().onSuccess { d ->
            Card { Text(d.toString(), color = P.text, fontSize = 28.sp, fontWeight = FontWeight.SemiBold); MutedText(Dates.weekday(d), size = 14); MutedText("Years, then months, then weeks and days; a month end stays at the month's end", size = 11) }
        }.onFailure { Off(it.message ?: "", "circle-info") }
    }
}
