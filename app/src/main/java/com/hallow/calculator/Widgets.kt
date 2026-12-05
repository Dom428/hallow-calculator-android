// Hallow Calculator for Android - the two home-screen widgets:
//  - the mini calculator: 20 keys, each this app's own explicit broadcast; the line and the answer are kept in the app's settings and the
//    widget is redrawn after each key. "=" adds the line to the history (when history is on).
//  - the sens favourite: the conversion saved in Gamer > Sensitivity; a tap opens the Gamer tools. Redrawn when a favourite is saved.
// Neither ever polls (updatePeriodMillis = 0) or uses the network.
package com.hallow.calculator

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.hallow.calculator.core.CalcError
import com.hallow.calculator.core.Ctx
import com.hallow.calculator.core.Engine
import com.hallow.calculator.core.Gamer
import com.hallow.calculator.core.History
import com.hallow.calculator.core.Keypad
import com.hallow.calculator.core.Units
import com.hallow.calculator.core.WidgetText

object MiniCalc {
    /** key view id -> the key */
    val KEYS = listOf(R.id.k_ac to "AC", R.id.k_open to "(", R.id.k_close to ")", R.id.k_div to "÷", R.id.k_7 to "7", R.id.k_8 to "8", R.id.k_9 to "9",
        R.id.k_mul to "×", R.id.k_4 to "4", R.id.k_5 to "5", R.id.k_6 to "6", R.id.k_sub to "−", R.id.k_1 to "1", R.id.k_2 to "2", R.id.k_3 to "3",
        R.id.k_add to "+", R.id.k_back to "⌫", R.id.k_0 to "0", R.id.k_dot to ".", R.id.k_eq to "=")
    const val ACTION = "com.hallow.calculator.WIDGET_KEY"

    /** a key on the widget's saved state -> the new line and answer */
    fun press(ctx: Context, key: String) {
        val s = Stores.settings(ctx)
        val done = s.widgetResult.isNotEmpty() && s.widgetLine.endsWith("=")
        val c = Ctx(ans = s.ans, mem = s.mem, degrees = s.degrees, vars = s.names)
        if (key == "=") {
            val line = s.widgetLine.removeSuffix("=")
            if (line.isEmpty()) return
            try {
                val a = Engine.eval(line, c) ?: return
                s.widgetLine = "$line="; s.widgetResult = a.text
                a.value?.let { s.ans = it }
                s.addHistory(History.Entry(line, a.text, System.currentTimeMillis()))
            } catch (e: CalcError) { s.widgetResult = e.message ?: "Error" }
            return
        }
        val start = if (done) Keypad.State(s.ans.toPlainString().let { if (it.contains('.')) it.trimEnd('0').trimEnd('.') else it }, true) else Keypad.State(s.widgetLine, false)
        val st = Keypad.press(start, key)
        s.widgetLine = st.line
        s.widgetResult = try { Engine.eval(st.line, c)?.text ?: "" } catch (e: CalcError) { "" }
    }

    fun draw(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val s = Stores.settings(ctx)
        val v = RemoteViews(ctx.packageName, R.layout.widget_calc)
        val (line, result) = WidgetText.calc(s.widgetLine, s.widgetResult)
        v.setTextViewText(R.id.w_line, line); v.setTextViewText(R.id.w_result, result)
        v.setTextViewTextSize(R.id.w_result, android.util.TypedValue.COMPLEX_UNIT_SP, WidgetText.resultSize(result))
        for ((i, pair) in KEYS.withIndex()) {
            val intent = Intent(ctx, MiniCalcWidget::class.java).setAction(ACTION).setData(Uri.parse("hallowcalc://key/$i")).putExtra("key", pair.second)
            v.setOnClickPendingIntent(pair.first, PendingIntent.getBroadcast(ctx, 100 + i, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
        mgr.updateAppWidget(ids, v)
    }

    fun refresh(ctx: Context) {
        val mgr = try { AppWidgetManager.getInstance(ctx) } catch (_: Exception) { null } ?: return
        val ids = try { mgr.getAppWidgetIds(ComponentName(ctx, MiniCalcWidget::class.java)) } catch (_: Exception) { null } ?: return
        draw(ctx, mgr, ids)
    }
}

class MiniCalcWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = MiniCalc.draw(ctx, mgr, ids)
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == MiniCalc.ACTION) {
            val key = intent.getStringExtra("key") ?: return
            if (key !in MiniCalc.KEYS.map { it.second }) return
            MiniCalc.press(ctx, key); MiniCalc.refresh(ctx)
            return
        }
        super.onReceive(ctx, intent)
    }
}

object SensFavWidget {
    val games by lazy { Gamer.parseGames(Units.resource("games.tsv")) }

    fun draw(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val t = WidgetText.sens(Stores.settings(ctx).sensFav, games)
        val v = RemoteViews(ctx.packageName, R.layout.widget_sens)
        v.setTextViewText(R.id.s_title, t.title); v.setTextViewText(R.id.s_result, t.result); v.setTextViewText(R.id.s_sub, t.sub)
        val open = PendingIntent.getActivity(ctx, 7, Intent(ctx, MainActivity::class.java).putExtra("tab", "gamer").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        v.setOnClickPendingIntent(R.id.s_root, open)
        mgr.updateAppWidget(ids, v)
    }

    fun refresh(ctx: Context) {
        val mgr = try { AppWidgetManager.getInstance(ctx) } catch (_: Exception) { null } ?: return
        val ids = try { mgr.getAppWidgetIds(ComponentName(ctx, SensWidget::class.java)) } catch (_: Exception) { null } ?: return
        draw(ctx, mgr, ids)
    }
}

class SensWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = SensFavWidget.draw(ctx, mgr, ids)
}
