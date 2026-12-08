// Screenshots of what 1.2 adds (Paparazzi, no device): Hallow Hub's "update ready" popup over the calculator - ready and too old - and
// Settings with "Tell me when an update is ready", dark and light, on a 1080x2400 phone with the text at 1x and at 2x (200%). Made-up data.
package com.hallow.calculator.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.hallow.hubupdate.HubUpdateSheet
import com.hallow.hubupdate.Latest
import com.hallow.hubupdate.Offer
import com.hallow.hubupdate.OfferKind
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class Screens12SnapshotTest(private val device: String, private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}-{1}")
        fun params() = listOf("phone", "phone20").flatMap { d -> listOf(arrayOf<Any>(d, true), arrayOf<Any>(d, false)) }
    }
    private val config = DeviceConfig.PIXEL_5.copy(screenWidth = 1080, screenHeight = 2400, xdpi = 480, ydpi = 480, density = Density.XXHIGH,
        fontScale = if (device == "phone20") 2f else 1f)
    @get:Rule val paparazzi = Paparazzi(deviceConfig = config, showSystemUi = false, maxPercentDifference = 0.0)

    private val ready = Offer(OfferKind.READY, Latest("1.3", 4, null, "Made-up notes: a fraction key, and the history keeps 500 lines.", 0))
    private val tooOld = Offer(OfferKind.TOO_OLD, Latest("1.3", 4, 4, "Made-up notes: the PC's rules changed.", 0))

    private fun popup(name: String, o: Offer) { val m = Samples.model(); paparazzi.snapshot(name) {
        HallowTheme(dark) { Root { Shell(m.tab, {}, {}, {}, m.toast) { CalcScreen(m, false) }; HubUpdateSheet("Hallow Calculator", o, hubLook(P), false, {}, {}) } }
    } }

    @Test fun updateReady() = popup("update-ready", ready)
    @Test fun updateTooOld() = popup("update-too-old", tooOld)
    @Test fun settings() { val m = Samples.model(); paparazzi.snapshot("settings-updates") {
        HallowTheme(dark) { Root { Shell("calc", {}, {}, {}, title = "Settings", onBack = {}) { SettingsScreen(m, "1.2", {}, {}) } } }
    } }
}

/** Settings top to bottom (a very tall phone), so the new switch is in the picture */
@RunWith(Parameterized::class)
class Tall12SnapshotTest(private val dark: Boolean) {
    companion object { @JvmStatic @Parameterized.Parameters(name = "{0}") fun params() = listOf(arrayOf<Any>(true), arrayOf<Any>(false)) }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1080, screenHeight = 3400, xdpi = 480, ydpi = 480, density = Density.XXHIGH), showSystemUi = false, maxPercentDifference = 0.0)
    @Test fun settings() { val m = Samples.model(); paparazzi.snapshot("settings-updates-all") {
        HallowTheme(dark) { Root { Shell("calc", {}, {}, {}, title = "Settings", onBack = {}) { SettingsScreen(m, "1.2", {}, {}) } } }
    } }
}
