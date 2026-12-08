// Hallow Calculator for Android - the one activity: the five tabs (Calculator, Convert, Gamer, Date, Graph), History and Settings. Turning the
// phone keeps everything (configChanges) and shows the scientific keys side by side. Currency rates are fetched only when currency is on
// and the ECB is the rates source (1.1: rates you type are the default - nothing is downloaded), at most once a day, while the app is open.
package com.hallow.calculator

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import com.hallow.calculator.core.Gamer
import com.hallow.calculator.core.Units
import com.hallow.calculator.ui.CalcScreen
import com.hallow.calculator.ui.ConvertScreen
import com.hallow.calculator.ui.DateScreen
import com.hallow.calculator.ui.GamerScreen
import com.hallow.calculator.ui.GraphScreen
import com.hallow.calculator.ui.HallowTheme
import com.hallow.calculator.ui.HistoryScreen
import com.hallow.calculator.ui.Model
import com.hallow.calculator.ui.P
import com.hallow.calculator.ui.hubLook
import com.hallow.hubupdate.HubUpdatePrompt
import com.hallow.calculator.ui.Root
import com.hallow.calculator.ui.SettingsScreen
import com.hallow.calculator.ui.Shell
import kotlinx.coroutines.delay
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    private val model by lazy { Model(Stores.settings(this), Gamer.parseGames(Units.resource("games.tsv"))) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intent?.getStringExtra("tab")?.let { model.tab = it }
        setContent {
            val m = model
            val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            HallowTheme(isSystemInDarkTheme()) {
                Root {
                    BackHandler(m.page != null || m.tab != "calc") { if (m.page != null) m.page = null else m.tab = "calc" }
                    LaunchedEffect(m.toast) { if (m.toast != null) { delay(1800); m.toast = null } }
                    when (m.page) {
                        "history" -> Shell(m.tab, {}, {}, {}, m.toast, title = "History", onBack = { m.page = null }) { HistoryScreen(m) }
                        "settings" -> Shell(m.tab, {}, {}, {}, m.toast, title = "Settings", onBack = { m.page = null }) {
                            SettingsScreen(m, BuildConfig.VERSION_NAME, { on -> setCurrency(on) }, { refreshRates(true) })
                        }
                        else -> Shell(m.tab, { m.tab = it }, { m.page = "history" }, { m.page = "settings" }, m.toast, compact = landscape && m.tab == "calc") {
                            when (m.tab) {
                                "convert" -> ConvertScreen(m) { m.page = "settings" }
                                "gamer" -> GamerScreen(m) { SensFavWidget.refresh(this@MainActivity); m.toast = "Saved for the widget" }
                                "date" -> DateScreen(m)
                                "graph" -> GraphScreen(m)
                                else -> CalcScreen(m, landscape)
                            }
                        }
                    }
                    // 1.2: "Hallow Calculator 1.3 is ready" from Hallow Hub - on the five tabs only, never over History or Settings
                    HubUpdatePrompt("Hallow Calculator", hubLook(P), allowed = m.page == null)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra("tab")?.let { model.tab = it; model.page = null }
    }

    override fun onResume() { super.onResume(); refreshRates(false) }

    private fun setCurrency(on: Boolean) {
        val s = model.s
        if (on) { s.currency = true; if (s.ratesSource == "ecb") refreshRates(true) } else s.currencyOff()
        model.tick++
    }

    private fun refreshRates(force: Boolean) {
        val s = model.s
        if (!s.currency || s.ratesSource != "ecb") return
        thread(name = "rates") {
            val changed = RatesFetch.ifDue(s, force = force)
            runOnUiThread { model.tick++; if (force) model.toast = if (changed) "Rates updated" else (s.ratesError ?: "Rates are up to date") }
        }
    }
}
