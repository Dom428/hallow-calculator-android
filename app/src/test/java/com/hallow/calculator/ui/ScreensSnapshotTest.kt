// Screenshots of every screen (Paparazzi: Android's own layout renderer on the JVM, no device or emulator) in dark and light, on a
// 1080x2400 phone and a small 720x1280 one, and both again with the text at 1.3x; the calculator sideways too. Made-up data only.
package com.hallow.calculator.ui

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.hallow.calculator.core.Gamer
import com.hallow.calculator.core.History
import com.hallow.calculator.core.MemoryKv
import com.hallow.calculator.core.SensFav
import com.hallow.calculator.core.Settings
import com.hallow.calculator.core.Units
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.math.BigDecimal
import java.time.LocalDate

object Samples {
    const val NOW = 1764720000000L   // made up
    val TODAY: LocalDate = LocalDate.of(2026, 12, 3)
    val games by lazy { Gamer.parseGames(Units.resource("games.tsv")) }
    const val RATES = "<gesmes:Envelope><Cube><Cube time='2026-12-02'><Cube currency='USD' rate='1.0812'/><Cube currency='JPY' rate='161.23'/>" +
        "<Cube currency='GBP' rate='0.8512'/><Cube currency='CHF' rate='0.9377'/><Cube currency='SEK' rate='11.142'/><Cube currency='CAD' rate='1.5121'/></Cube></Cube></gesmes:Envelope>"

    fun model(history: Boolean = true, currency: Boolean = false): Model {
        val s = Settings(MemoryKv())
        if (history) for ((i, e) in listOf("1920*1080" to "2073600", "12% of 84" to "10.08", "3h 20m + 45m" to "4h 5m", "5 km in miles" to "3.106855961 mi", "84 + 15%" to "96.6").withIndex())
            s.addHistory(History.Entry(e.first, e.second, NOW - (10 - i) * 60_000L))
        if (currency) { s.currency = true; s.ratesSource = "ecb"; s.ratesXml = RATES; s.ratesFetched = NOW - 3600_000; s.ratesTried = NOW - 3600_000 }
        return Model(s, games, { NOW }, { TODAY })
    }
}

@RunWith(Parameterized::class)
class ScreensSnapshotTest(private val device: String, private val dark: Boolean) {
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

    @Test fun calcTyping() { val m = Samples.model(); m.line = "1920×1080÷(16+9"; shot("calc-typing", m) { CalcScreen(m, false) } }
    @Test fun calcResult() { val m = Samples.model(); m.mem = BigDecimal(42); for (k in listOf("1", "2", "%")) m.key(k); m.line = "84+15%"; m.equals(); shot("calc-result", m) { CalcScreen(m, false) } }
    @Test fun calcError() { val m = Samples.model(history = false); m.line = "sqrt(−4)"; m.equals(); shot("calc-error", m) { CalcScreen(m, false) } }
    @Test fun calcEmpty() { val m = Samples.model(history = false); shot("calc-empty", m) { CalcScreen(m, false) } }
    @Test fun calcNatural() { val m = Samples.model(); m.typing = true; m.line = "5 km in miles"; shot("calc-natural", m) { CalcScreen(m, false) } }
    @Test fun calcLongResult() { val m = Samples.model(); m.line = "30!"; m.equals(); shot("calc-long", m) { CalcScreen(m, false) } }
    @Test fun scientific() { val m = Samples.model(); m.chooseMode("scientific"); m.line = "sin(30)+√(16)×π"; shot("calc-scientific", m) { CalcScreen(m, false) } }
    @Test fun programmer() { val m = Samples.model(); m.chooseMode("programmer"); m.setBase(16); m.progLine = "FF and 0F << 2"; shot("calc-programmer", m) { CalcScreen(m, false) } }
    @Test fun programmer8() { val m = Samples.model(); m.chooseMode("programmer"); m.setBits(8); m.progLine = "127 + 1"; m.progKey("="); shot("calc-programmer-8bit", m) { CalcScreen(m, false) } }
    @Test fun convert() { val m = Samples.model(); m.tab = "convert"; m.convValue = "5"; shot("convert", m) { ConvertScreen(m) {} } }
    @Test fun convertData() { val m = Samples.model(); m.tab = "convert"; m.setCat("data"); m.convValue = "2"; shot("convert-data", m) { ConvertScreen(m) {} } }
    @Test fun currencyOff() { val m = Samples.model(); m.tab = "convert"; m.setCat("currency"); shot("convert-currency-off", m) { ConvertScreen(m) {} } }
    @Test fun currencyOn() { val m = Samples.model(currency = true); m.tab = "convert"; m.setCat("currency"); m.convValue = "100"; shot("convert-currency-on", m) { ConvertScreen(m) {} } }
    @Test fun gamer() { val m = Samples.model(); m.tab = "gamer"; shot("gamer", m) { GamerScreen(m) {} } }
    @Test fun gamerCustom() { val m = Samples.model(); m.tab = "gamer"; m.gameA = "overwatch2"; m.sensA = "5"; m.gameB = "custom"; m.yawB = "0.0066"; m.dpiB = "1600"; shot("gamer-custom", m) { GamerScreen(m) {} } }
    @Test fun dateBetween() { val m = Samples.model(); m.tab = "date"; m.dateA = "2024-01-01"; m.dateB = "2024-12-31"; shot("date-between", m) { DateScreen(m) } }
    @Test fun dateAdd() { val m = Samples.model(); m.tab = "date"; m.dateMode = "add"; m.addDate = "2024-01-31"; shot("date-add", m) { DateScreen(m) } }
    @Test fun dateError() { val m = Samples.model(); m.tab = "date"; m.dateA = "2024-02-30"; shot("date-error", m) { DateScreen(m) } }
    @Test fun history() { val m = Samples.model(); page("history", "History") { HistoryScreen(m) } }
    @Test fun historyAsk() { val m = Samples.model(); page("history-clear", "History") { HistoryScreen(m, askClear = true) } }
    @Test fun historyUndo() { val m = Samples.model(); m.clearHistory(); page("history-undo", "History") { HistoryScreen(m) } }
    @Test fun settings() { val m = Samples.model(); page("settings", "Settings") { SettingsScreen(m, "1.0", {}, {}) } }
    @Test fun settingsCurrency() { val m = Samples.model(currency = true); m.s.ratesError = "Couldn't reach the ECB - kept the last rates"; page("settings-currency-on", "Settings") { SettingsScreen(m, "1.0", {}, {}) } }
}

/** turned sideways: the calculator is always the scientific layout, keys side by side */
@RunWith(Parameterized::class)
class LandscapeSnapshotTest(private val device: String, private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}-{1}")
        fun params() = listOf("phone", "small13").flatMap { d -> listOf(arrayOf<Any>(d, true), arrayOf<Any>(d, false)) }
    }
    private val config = (if (device == "phone") DeviceConfig.PIXEL_5.copy(screenWidth = 2400, screenHeight = 1080, xdpi = 480, ydpi = 480, density = Density.XXHIGH, orientation = ScreenOrientation.LANDSCAPE)
        else DeviceConfig.NEXUS_5.copy(screenWidth = 1280, screenHeight = 720, xdpi = 320, ydpi = 320, density = Density.XHIGH, orientation = ScreenOrientation.LANDSCAPE, fontScale = 1.3f))
    @get:Rule val paparazzi = Paparazzi(deviceConfig = config, showSystemUi = false, maxPercentDifference = 0.0)

    @Test fun landscape() {
        val m = Samples.model(); m.line = "2×π×sin(45)"
        paparazzi.snapshot("calc-landscape") { HallowTheme(dark) { Root { Shell("calc", {}, {}, {}, compact = true) { CalcScreen(m, true) } } } }
    }
    @Test fun landscapeResult() {
        val m = Samples.model(); m.line = "log2(1024)+3!^2"; m.equals()
        paparazzi.snapshot("calc-landscape-result") { HallowTheme(dark) { Root { Shell("calc", {}, {}, {}, compact = true) { CalcScreen(m, true) } } } }
    }
}

/** the long tool pages below the fold */
@RunWith(Parameterized::class)
class TallSnapshotTest(private val device: String, private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}-{1}")
        fun params() = listOf("phone", "small13").flatMap { d -> listOf(arrayOf<Any>(d, true), arrayOf<Any>(d, false)) }
    }
    private val config = if (device == "phone") DeviceConfig.PIXEL_5.copy(screenWidth = 1080, screenHeight = 2400, xdpi = 480, ydpi = 480, density = Density.XXHIGH)
        else DeviceConfig.NEXUS_5.copy(screenWidth = 720, screenHeight = 1280, xdpi = 320, ydpi = 320, density = Density.XHIGH, fontScale = 1.3f)
    @get:Rule val paparazzi = Paparazzi(deviceConfig = config, showSystemUi = false, maxPercentDifference = 0.0)
    private val step = if (device == "phone") 640 else 400

    private fun tall(name: String, parts: Int, content: @Composable () -> Unit) {
        for (part in 2..parts + 1) paparazzi.snapshot("$name-$part") { HallowTheme(dark) { Root { Shell("gamer", {}, {}, {}) {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSizeCompat().wrapTop().offsetUp(step * (part - 1))) { content() }
        } } } }
    }
    @Test fun gamer() { val m = Samples.model(); tall("more-gamer", if (device == "phone") 2 else 4) { GamerScreen(m) {} } }
    @Test fun convert() { val m = Samples.model(); tall("more-convert", if (device == "phone") 1 else 2) { ConvertScreen(m) {} } }
    @Test fun settings() { val m = Samples.model(currency = true); tall("more-settings", 1) { SettingsScreen(m, "1.0", {}, {}) } }
}
