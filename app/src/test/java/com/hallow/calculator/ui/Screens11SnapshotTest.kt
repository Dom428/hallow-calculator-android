// Screenshots of what 1.1 adds (Paparazzi, no device): named values and digit grouping on the calculator, the history's pins, search and
// names, unsigned programmer mode, workdays and age, the Graph tab and currency from rates you type - dark and light, on a 1080x2400 phone
// and a small 720x1280 one, and both again with the text at 1.3x. Made-up data only.
package com.hallow.calculator.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

object Samples11 {
    /** the sample model, with "rent = 1450" and "rent * 12" worked out and the first line pinned */
    fun model(currency: Boolean = false): Model {
        val m = Samples.model()
        m.line = "rent = 1450"; m.equals(); m.line = "rent * 12"; m.equals()
        m.togglePin(m.history.first { it.expr == "12% of 84" })
        m.line = ""; m.result = null; m.done = false
        if (currency) m.s.currency = true
        return m
    }
}

@RunWith(Parameterized::class)
class Screens11SnapshotTest(private val device: String, private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}-{1}")
        fun params() = listOf("phone", "small", "phone13", "small13").flatMap { d -> listOf(arrayOf<Any>(d, true), arrayOf<Any>(d, false)) }
    }
    private val config = (if (device.startsWith("phone")) DeviceConfig.PIXEL_5.copy(screenWidth = 1080, screenHeight = 2400, xdpi = 480, ydpi = 480, density = Density.XXHIGH)
        else DeviceConfig.NEXUS_5.copy(screenWidth = 720, screenHeight = 1280, xdpi = 320, ydpi = 320, density = Density.XHIGH)).let { if (device.endsWith("13")) it.copy(fontScale = 1.3f) else it }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = config, showSystemUi = false, maxPercentDifference = 0.0)

    private fun shot(name: String, m: Model, content: @Composable () -> Unit) = paparazzi.snapshot(name) {
        HallowTheme(dark) { Root { Shell(m.tab, {}, {}, {}, m.toast) { content() } } }
    }
    private fun page(name: String, title: String, content: @Composable () -> Unit) = paparazzi.snapshot(name) {
        HallowTheme(dark) { Root { Shell("calc", {}, {}, {}, title = title, onBack = {}) { content() } } }
    }

    @Test fun calcNames() { val m = Samples11.model(); m.line = "rent * 12 + 10%"; shot("calc-names", m) { CalcScreen(m, false) } }
    @Test fun calcGrouped() { val m = Samples11.model(); m.setGrouping(true); m.line = "1234567.5*12000"; m.equals(); shot("calc-grouped", m) { CalcScreen(m, false) } }
    @Test fun calcGroupedTyping() { val m = Samples11.model(); m.setGrouping(true); m.typing = true; m.line = "2500000 in GB"; shot("calc-grouped-typing", m) { CalcScreen(m, false) } }
    @Test fun historyPins() { val m = Samples11.model(); page("history-pins", "History") { HistoryScreen(m) } }
    @Test fun historySearch() { val m = Samples11.model(); m.historyQuery = "84"; page("history-search", "History") { HistoryScreen(m) } }
    @Test fun programmerUnsigned() { val m = Samples11.model(); m.chooseMode("programmer"); m.setBits(8); m.setUnsigned(true); m.progLine = "0 - 1"; m.progKey("="); shot("calc-programmer-unsigned", m) { CalcScreen(m, false) } }
    @Test fun dateWorkdays() { val m = Samples11.model(); m.tab = "date"; m.dateMode = "workdays"; m.wdDate = "2026-12-03"; shot("date-workdays", m) { DateScreen(m) } }
    @Test fun dateAge() { val m = Samples11.model(); m.tab = "date"; m.dateMode = "age"; m.ageBirth = "1990-05-15"; shot("date-age", m) { DateScreen(m) } }
    @Test fun dateAgeError() { val m = Samples11.model(); m.tab = "date"; m.dateMode = "age"; m.ageBirth = "2030-01-01"; shot("date-age-error", m) { DateScreen(m) } }
    @Test fun graph() { val m = Samples11.model(); m.tab = "graph"; m.setGraphTapMode("crossings"); m.graphFind(2.0, 2.0); shot("graph", m) { GraphScreen(m) } }
    @Test fun graphRoot() {
        val m = Samples11.model(); m.tab = "graph"; m.addGraphLine(); m.setGraphLine(2, "4sin(30x)"); m.setGraphTapMode("roots"); m.graphFind(-1.5, 0.0)
        shot("graph-root", m) { GraphScreen(m) }
    }
    @Test fun graphError() { val m = Samples11.model(); m.tab = "graph"; m.setGraphLine(1, "nope * x"); m.graphZoom(0.5); shot("graph-error", m) { GraphScreen(m) } }
    @Test fun currencyMineEmpty() { val m = Samples11.model(currency = true); m.tab = "convert"; m.setCat("currency"); shot("convert-currency-mine-empty", m) { ConvertScreen(m) {} } }
    @Test fun currencyMine() {
        val m = Samples11.model(currency = true); m.tab = "convert"; m.myText = "USD 1.08\nGBP 0.85\nJPY 160\nCHF 0.95"; m.saveMyRates(); m.toast = null
        m.setCat("currency"); m.convValue = "100"; shot("convert-currency-mine", m) { ConvertScreen(m) {} }
    }
    @Test fun currencyMineError() {
        val m = Samples11.model(currency = true); m.tab = "convert"; m.myText = "USD 1.08\nhello"; m.saveMyRates()
        m.setCat("currency"); shot("convert-currency-mine-error", m) { ConvertScreen(m) {} }
    }
    @Test fun settingsMine() { val m = Samples11.model(currency = true); m.setGrouping(true); page("settings-mine", "Settings") { SettingsScreen(m, "1.1", {}, {}) } }
}

/** the long 1.1 pages below the fold */
@RunWith(Parameterized::class)
class Tall11SnapshotTest(private val device: String, private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}-{1}")
        fun params() = listOf("phone", "small13").flatMap { d -> listOf(arrayOf<Any>(d, true), arrayOf<Any>(d, false)) }
    }
    private val config = if (device == "phone") DeviceConfig.PIXEL_5.copy(screenWidth = 1080, screenHeight = 2400, xdpi = 480, ydpi = 480, density = Density.XXHIGH)
        else DeviceConfig.NEXUS_5.copy(screenWidth = 720, screenHeight = 1280, xdpi = 320, ydpi = 320, density = Density.XHIGH, fontScale = 1.3f)
    @get:Rule val paparazzi = Paparazzi(deviceConfig = config, showSystemUi = false, maxPercentDifference = 0.0)
    private val step = if (device == "phone") 640 else 400

    private fun tall(name: String, tab: String, parts: Int, content: @Composable () -> Unit) {
        for (part in 2..parts + 1) paparazzi.snapshot("$name-$part") { HallowTheme(dark) { Root { Shell(tab, {}, {}, {}) {
            Box(Modifier.fillMaxSizeCompat().wrapTop().offsetUp(step * (part - 1))) { content() }
        } } } }
    }
    @Test fun graph() { val m = Samples11.model(); m.addGraphLine(); m.setGraphLine(2, "4sin(30x)"); tall("more-graph", "graph", if (device == "phone") 1 else 2) { GraphScreen(m) } }
    @Test fun currencyMine() {
        val m = Samples11.model(currency = true); m.myText = "USD 1.08\nGBP 0.85\nJPY 160\nCHF 0.95"; m.saveMyRates(); m.toast = null; m.setCat("currency")
        tall("more-currency-mine", "convert", if (device == "phone") 1 else 2) { ConvertScreen(m) {} }
    }
    @Test fun history() { val m = Samples11.model(); tall("more-history", "calc", 1) { HistoryScreen(m) } }
}
