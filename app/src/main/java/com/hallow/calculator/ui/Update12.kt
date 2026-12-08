// Hallow Calculator for Android 1.2 - "an update is ready" from Hallow Hub (1.3+), through the shared com/hallow/hubupdate/HubUpdate.kt:
// the popup in the app's own colours, and Settings > Updates > Tell me when an update is ready (kept in the shared file's own small
// preferences file, so the app's settings from 1.1 are untouched).
package com.hallow.calculator.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.hallow.hubupdate.HubUpdate
import com.hallow.hubupdate.HubUpdateLook
import com.hallow.hubupdate.HubUpdates

/** the update popup in Hallow Calculator's palette (dark and light) */
fun hubLook(p: Palette) = HubUpdateLook(p.panel, p.panelHi, p.text, p.muted, p.accent, p.onAccent, p.warn)

/** Settings > Updates: Tell me when an update is ready (on) */
@Composable
fun UpdateSettings() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { HubUpdates.enabled(ctx) }
    Section("Updates")
    Card { SwitchRow(HubUpdate.SETTING, HubUpdate.SETTING_DETAIL, HubUpdates.notifyOn, icon = "rotate") { HubUpdates.setEnabled(ctx, it) } }
}
