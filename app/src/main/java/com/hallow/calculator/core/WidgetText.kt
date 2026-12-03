// Hallow Calculator for Android - the words the home-screen widgets show, from the saved settings only (kept here so the tests check them).
package com.hallow.calculator.core

import java.math.BigDecimal

object WidgetText {
    data class Sens(val title: String, val result: String, val sub: String)

    private fun yaw(id: String, custom: String, games: List<Game>): BigDecimal? =
        if (id == "custom") custom.toBigDecimalOrNull() else games.firstOrNull { it.id == id }?.yaw
    private fun name(id: String, games: List<Game>) = if (id == "custom") "Custom yaw" else games.firstOrNull { it.id == id }?.name ?: id

    /** the sens favourite: "CS2 1 at 800 DPI" / "Valorant 0.3143" / "51.95 cm/360" */
    fun sens(f: SensFav?, games: List<Game>): Sens {
        if (f == null) return Sens("Sens favourite", "No favourite yet", "Save one in Gamer > Sensitivity")
        return try {
            val ya = yaw(f.gameA, f.yawA, games) ?: throw CalcError("no yaw"); val yb = yaw(f.gameB, f.yawB, games) ?: throw CalcError("no yaw")
            val r = Gamer.sens(BigDecimal(f.sensA), ya, BigDecimal(f.dpiA), yb, BigDecimal(f.dpiB))
            val dpi = if (f.dpiA == f.dpiB) "" else "at ${f.dpiB} DPI · "
            Sens("${short(name(f.gameA, games))} ${f.sensA} at ${f.dpiA} DPI", "${short(name(f.gameB, games))} ${Gamer.sensText(r.sensB)}", "$dpi${Gamer.distText(r.cm360)} cm/360")
        } catch (e: Exception) { Sens("Sens favourite", "Open to fix it", "The saved numbers don't work any more") }
    }

    /** "Call of Duty (MW 2019 and later, legacy sensitivity)" -> "Call of Duty" */
    fun short(n: String) = n.substringBefore(" (").substringBefore(" / ")

    /** the mini calculator: the line (small) and the answer (big) */
    fun calc(line: String, result: String): Pair<String, String> = line to result.ifEmpty { if (line.isEmpty()) "0" else "" }

    /** the answer's text size (sp): long answers and messages get smaller so they fit */
    fun resultSize(text: String): Float = when { text.length <= 10 -> 26f; text.length <= 16 -> 20f; else -> 15f }
}
