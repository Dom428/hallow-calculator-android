// The home-screen widgets (the mini calculator and the sens favourite, in their states) and the Quick Settings tile's icon, drawn from
// their real layouts on a made-up wallpaper; dark and light.
package com.hallow.calculator.ui

import android.graphics.Color
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.NightMode
import com.hallow.calculator.R
import com.hallow.calculator.core.SensFav
import com.hallow.calculator.core.WidgetText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class WidgetSnapshotTest(private val dark: Boolean) {
    companion object { @JvmStatic @Parameterized.Parameters(name = "{0}") fun params() = listOf(arrayOf<Any>(true), arrayOf<Any>(false)) }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1080, screenHeight = 2400, xdpi = 480, ydpi = 480, density = Density.XXHIGH,
        nightMode = if (dark) NightMode.NIGHT else NightMode.NOTNIGHT), showSystemUi = false, maxPercentDifference = 0.0)

    private fun px(dp: Int) = Math.round(dp * paparazzi.context.resources.displayMetrics.density)
    private fun board(fill: (LinearLayout) -> kotlin.Unit): View {
        val ctx = paparazzi.context
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(if (dark) 0xFF1D2B3A.toInt() else 0xFFB9CBDD.toInt()); setPadding(px(16), px(16), px(16), px(16)) }
        fill(col)
        return FrameLayout(ctx).apply { addView(col, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)) }
    }
    private fun calc(col: LinearLayout, line: String, result: String, w: Int, h: Int) {
        val v = LayoutInflater.from(paparazzi.context).inflate(R.layout.widget_calc, col, false)
        val (l, r) = WidgetText.calc(line, result)
        v.findViewById<TextView>(R.id.w_line).text = l; v.findViewById<TextView>(R.id.w_result).apply { text = r; textSize = WidgetText.resultSize(r) }
        col.addView(v, LinearLayout.LayoutParams(px(w), px(h)).apply { bottomMargin = px(16) })
    }
    private fun sens(col: LinearLayout, t: WidgetText.Sens, w: Int) {
        val v = LayoutInflater.from(paparazzi.context).inflate(R.layout.widget_sens, col, false)
        v.findViewById<TextView>(R.id.s_title).text = t.title; v.findViewById<TextView>(R.id.s_result).text = t.result; v.findViewById<TextView>(R.id.s_sub).text = t.sub
        col.addView(v, LinearLayout.LayoutParams(px(w), px(76)).apply { bottomMargin = px(14) })
    }

    @Test fun miniCalculator() = paparazzi.snapshot(board { col ->
        val row = LinearLayout(paparazzi.context).apply { orientation = LinearLayout.HORIZONTAL }
        col.addView(row)
        val a = LinearLayout(paparazzi.context).apply { orientation = LinearLayout.VERTICAL }; row.addView(a); calc(a, "12×3+4=", "40", 220, 320)
        val b = LinearLayout(paparazzi.context).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12), 0, 0, 0) }; row.addView(b); calc(b, "", "", 140, 230); calc(b, "1÷0=", "Can't divide by zero", 140, 230)
        calc(col, "123456789×987654321=", "121932631112635269", 320, 300)
    }, "widget-mini-calculator")

    @Test fun sensFavourite() = paparazzi.snapshot(board { col ->
        val g = Samples.games
        sens(col, WidgetText.sens(SensFav("cs2", "1", "800", "valorant", "800"), g), 300)
        sens(col, WidgetText.sens(SensFav("valorant", "0.35", "800", "overwatch2", "1600"), g), 300)
        sens(col, WidgetText.sens(SensFav("cod", "6.5", "800", "apex", "800"), g), 180)
        sens(col, WidgetText.sens(null, g), 300)
        sens(col, WidgetText.sens(SensFav("fortnite", "1", "800", "cs2", "800"), g), 300)
        // the Quick Settings tile's icon, as the system tints it
        val tile = LinearLayout(paparazzi.context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(if (dark) 0xFF2E2639.toInt() else 0xFFEEEAF5.toInt()); setPadding(px(16), px(12), px(16), px(12)) }
        tile.addView(ImageView(paparazzi.context).apply { setImageResource(R.drawable.ic_stat_calculator); setColorFilter(if (dark) Color.WHITE else Color.BLACK) }, LinearLayout.LayoutParams(px(24), px(24)))
        tile.addView(TextView(paparazzi.context).apply { text = paparazzi.context.getString(R.string.tile_label); setTextColor(if (dark) Color.WHITE else Color.BLACK); textSize = 15f; setPadding(px(12), 0, 0, 0) })
        col.addView(tile, LinearLayout.LayoutParams(px(220), px(56)))
    }, "widget-sens-and-tile")
}
