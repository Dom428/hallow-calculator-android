// Hallow Calculator for Android 1.1 - the Graph tab (docs/ENGINE.md section 10): y = f(x) for up to four lines through the same engine as
// the calculator, drag to move, pinch or + / - to zoom, Reset; a tap finds the root of the line nearest it, or the nearest crossing of two
// lines, with the shared rule - so the phone finds the same point as the PC.
package com.hallow.calculator.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hallow.calculator.core.Plot

@Composable fun lineColor(i: Int): Color = when (i % 4) { 0 -> P.accent; 1 -> P.lilac; 2 -> P.blue; else -> P.good }

@Composable
fun GraphScreen(m: Model) = Page {
    @Suppress("UNUSED_VARIABLE") val t = m.tick
    val ctx = m.ctx()
    val exprs = m.graphLines.map { Plot.clean(it) }
    val colors = exprs.indices.map { lineColor(it) }
    val grid = P.line.copy(alpha = 0.45f); val axis = P.muted; val label = P.muted; val ring = P.text; val bg = P.panel
    val measurer = rememberTextMeasurer()
    val found = m.graphFound
    Box(Modifier.fillMaxWidth().height(330.dp).clip(RoundedCornerShape(12.dp)).background(bg)
        .semantics { contentDescription = "Graph of " + exprs.filter { it.isNotBlank() }.joinToString(", ") { "y = $it" } + ". Drag to move, pinch to zoom, tap to find a " + if (m.graphTap == "crossings") "crossing" else "root" }) {
        Canvas(Modifier.fillMaxWidth().height(330.dp)
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val w = size.width.toDouble(); val h = size.height.toDouble(); val span = m.graphHi - m.graphLo; val per = span / w
                    m.graphPan(-pan.x * per, pan.y * per)
                    if (zoom != 1f) {
                        val cx = m.graphLo + centroid.x * per; val cy = m.graphYMid + (h / 2 - centroid.y) * per
                        m.graphZoom(1.0 / zoom, cx, cy)
                    }
                    m.graphFound = null
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val w = size.width.toDouble(); val h = size.height.toDouble(); val per = (m.graphHi - m.graphLo) / w
                    m.graphFind(m.graphLo + p.x * per, m.graphYMid + (h / 2 - p.y) * per)
                }
            }) {
            val w = size.width.toDouble(); val h = size.height.toDouble()
            val lo = m.graphLo; val hi = m.graphHi; val span = hi - lo; val per = span / w
            val ySpan = span * h / w; val yLo = m.graphYMid - ySpan / 2; val yHi = m.graphYMid + ySpan / 2
            fun sx(x: Double) = ((x - lo) / per).toFloat()
            fun sy(y: Double) = (h / 2 - (y - m.graphYMid) / per).toFloat()
            val step = Plot.gridStep(span)
            val style = TextStyle(color = label, fontSize = 10.sp, fontFamily = FontFamily.SansSerif)
            // grid and the axes
            var gx = Math.ceil(lo / step) * step
            while (gx <= hi) { drawLine(grid, Offset(sx(gx), 0f), Offset(sx(gx), h.toFloat()), 1f); gx += step }
            var gy = Math.ceil(yLo / step) * step
            while (gy <= yHi) { drawLine(grid, Offset(0f, sy(gy)), Offset(w.toFloat(), sy(gy)), 1f); gy += step }
            val ax = sx(0.0).coerceIn(0f, w.toFloat()); val ay = sy(0.0).coerceIn(0f, h.toFloat())
            drawLine(axis, Offset(0f, ay), Offset(w.toFloat(), ay), 2f); drawLine(axis, Offset(ax, 0f), Offset(ax, h.toFloat()), 2f)
            gx = Math.ceil(lo / step) * step
            while (gx <= hi) {
                if (Math.abs(gx) > step * 1e-6) { val r = measurer.measure(Plot.tick(gx, step), style); if (sx(gx) + 4f + r.size.width <= w.toFloat()) drawText(r, topLeft = Offset(sx(gx) + 4f, (ay + 4f).coerceAtMost(h.toFloat() - r.size.height - 2f))) }
                gx += step
            }
            gy = Math.ceil(yLo / step) * step
            while (gy <= yHi) {
                if (Math.abs(gy) > step * 1e-6) { val r = measurer.measure(Plot.tick(gy, step), style); val top = sy(gy) - r.size.height / 2f; if (top >= 0f && top + r.size.height <= h.toFloat()) drawText(r, topLeft = Offset((ax + 6f).coerceAtMost(w.toFloat() - r.size.width - 2f), sy(gy) - r.size.height / 2f)) }
                gy += step
            }
            // the lines: a value per two pixels, a gap where the line is an error or jumps more than the visible height
            val stroke = Stroke(width = 4f)
            for ((i, e) in exprs.withIndex()) {
                if (e.isBlank()) continue
                val path = Path(); var open = false; var lastY: Double? = null
                var px = 0.0
                while (px <= w) {
                    val y = Plot.y(ctx, e, lo + px * per)
                    if (y == null || (lastY != null && Math.abs(y - lastY) > ySpan)) { open = false }
                    if (y != null) {
                        val yy = sy(y.coerceIn(yLo - ySpan * 4, yHi + ySpan * 4))
                        if (!open) { path.moveTo(px.toFloat(), yy); open = true } else path.lineTo(px.toFloat(), yy)
                    }
                    lastY = y; px += 2.0
                }
                drawPath(path, colors[i], style = stroke)
            }
            // the point found
            val fx = found?.x; val fy = found?.y
            if (fx != null && fy != null) {
                drawCircle(bg, 11f, Offset(sx(fx), sy(fy))); drawCircle(ring, 11f, Offset(sx(fx), sy(fy)), style = Stroke(4f))
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Pill("Roots", m.graphTap == "roots") { m.setGraphTapMode("roots") }
        Pill("Crossings", m.graphTap == "crossings") { m.setGraphTapMode("crossings") }
        Spacer(Modifier.weight(1f))
        IconAction("plus", "Zoom in", { m.graphZoom(0.5) })
        IconAction("minus", "Zoom out", { m.graphZoom(2.0) })
        IconAction("crosshairs", "Reset the view", { m.graphReset() })
    }
    Text(found?.text ?: if (m.graphTap == "crossings") "Tap near where two lines cross" else "Tap near where a line crosses y = 0",
        color = if (found != null) P.text else P.muted, fontSize = if (found != null) 20.sp else 13.sp, fontWeight = if (found != null) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.padding(horizontal = 4.dp))
    Section("Lines", top = 4, icon = "chart-line")
    Card {
        for ((i, line) in m.graphLines.withIndex()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(colors[i]))
                Spacer(Modifier.width(10.dp))
                Field(line, { m.setGraphLine(i, it) }, "y =", Modifier.weight(1f))
                IconAction("xmark", "Remove line ${i + 1}", { m.removeGraphLine(i) }, tint = P.muted, size = 40)
            }
            Plot.problem(ctx, exprs[i])?.let { MutedText(it, color = P.bad, modifier = Modifier.padding(start = 22.dp, bottom = 2.dp)) }
            Spacer(Modifier.height(4.dp))
        }
        if (m.graphLines.size < Plot.MAX_LINES) Ghost("Add a line", { m.addGraphLine() }, icon = "plus")
        MutedText("Type what y is, like x^2 - 2, 2sin(x), 1/x or rent * x (names you keep work too). x is the variable here, never \"times\". Angles follow DEG / RAD.", size = 11, modifier = Modifier.padding(top = 4.dp))
    }
}
