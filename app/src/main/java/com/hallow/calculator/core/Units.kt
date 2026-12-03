// Hallow Calculator for Android - the units, from data/units.tsv (the same table as the PC Hallow Calculator, as its Units.cs; see the
// engine rules, section 7). Each unit: one of it = num / den of its category's base unit, plus an offset for temperatures:
//   base = (x + offset) * num / den      x = base * den / num - offset
// A unit is found by its aliases: those written with a leading "=" match their exact case only and are tried first ("Mb" is a megabit),
// the rest match without regard to case ("MB" and "mb" a megabyte); spaces inside are squeezed.
package com.hallow.calculator.core

import java.math.BigDecimal

class Unit(val sym: String, val name: String, val cat: String, val num: BigDecimal, val den: BigDecimal, val offset: BigDecimal, val aliases: List<String>) {
    fun toBase(v: BigDecimal): BigDecimal = v.add(offset, Num.MC).multiply(num, Num.MC).divide(den, Num.MC)
    fun fromBase(b: BigDecimal): BigDecimal = b.multiply(den, Num.MC).divide(num, Num.MC).subtract(offset, Num.MC)
    override fun toString() = sym
}

class UnitTable(val units: List<Unit>) {
    fun find(text: String): Unit? {
        val t = text.trim().split(' ', '\t').filter { it.isNotEmpty() }.joinToString(" ")
        if (t.isEmpty()) return null
        units.firstOrNull { u -> u.aliases.any { it.startsWith("=") && it.substring(1) == t } }?.let { return it }
        val low = t.lowercase()
        return units.firstOrNull { u -> u.aliases.any { !it.startsWith("=") && it.lowercase() == low } }
    }

    /** the categories in the table's order: length, mass, temperature, volume, speed, data, time */
    val cats: List<String> = units.map { it.cat }.distinct()
    fun of(cat: String): List<Unit> = units.filter { it.cat == cat }

    companion object {
        /** units.tsv: category, symbol, num, den, offset, aliases, name - TAB separated, # comments */
        fun parse(tsv: String): UnitTable = UnitTable(tsv.split('\n').map { it.trimEnd('\r') }.filter { it.isNotBlank() && !it.trimStart().startsWith("#") }.mapNotNull { line ->
            val f = line.split('\t')
            if (f.size < 7) null
            else Unit(f[1].trim(), f[6].trim(), f[0].trim(), BigDecimal(f[2].trim()), BigDecimal(f[3].trim().ifBlank { "1" }), BigDecimal(f[4].trim().ifBlank { "0" }),
                f[5].split(',').map { it.trim() }.filter { it.isNotEmpty() && it != "=" })
        })
    }
}

object Units {
    /** the app's copy of the shared table (app/src/main/resources/data/units.tsv - keep it identical to the PC's data\units.tsv) */
    val table: UnitTable by lazy { UnitTable.parse(resource("units.tsv")) }

    fun resource(name: String): String = (Units::class.java.getResourceAsStream("/data/$name") ?: throw IllegalStateException("data/$name is missing"))
        .use { it.readBytes().toString(Charsets.UTF_8) }

    fun find(word: String): Unit? = table.find(word)

    private val names = mapOf("length" to "Length", "mass" to "Mass", "temperature" to "Temperature", "volume" to "Volume", "speed" to "Speed",
        "data" to "Data size", "time" to "Time", "currency" to "Currency")
    fun catLabel(cat: String) = names[cat] ?: cat.replaceFirstChar { it.uppercase() }

    /** [v] in [from] as [to]; both of one category ("Can't convert km to kg - length vs mass") */
    fun convert(v: BigDecimal, from: Unit, to: Unit): BigDecimal {
        if (from.cat != to.cat) throw CalcError("Can't convert ${from.sym} to ${to.sym} - ${from.cat} vs ${to.cat}")
        val r = to.fromBase(from.toBase(v))
        if (r.abs() > Num.DEC_MAX) throw CalcError("Number too big")
        return r
    }

    /** a conversion's number as shown: 10 significant digits and the symbol (currency: 2 decimals and the code) */
    fun show(v: BigDecimal, u: Unit): String = if (u.cat == Rates.CAT) Rates.show(v, u.sym) else Num.format(v, 10) + " " + u.sym
}
