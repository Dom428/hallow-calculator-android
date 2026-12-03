// Hallow Calculator for Android - the gamer tools:
//  - sensitivity: from one game (and mouse DPI) to another, cm/360 and in/360, eDPI, and the sens for a cm/360 you want. A game's yaw is the
//    degrees the view turns per mouse count at sensitivity 1 (games.tsv, the same table as the PC Hallow Calculator; "Custom yaw" for the
//    rest). cm/360 = 360 / (sens x yaw x DPI) x 2.54;  sens B = sens A x yaw A x DPI A / (yaw B x DPI B).
//  - frame time: FPS <-> milliseconds per frame (1000 / x both ways).
//  - aspect ratio and resolution scaling: 2560 x 1440 = 16:9, 3440 x 1440 = 43:18 (about 21:9), a render scale applied to a resolution.
//  - stream bitrate: kbps -> GB an hour (decimal GB, as streaming sites count), GiB an hour and MB a minute.
package com.hallow.calculator.core

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

data class Game(val id: String, val name: String, val yaw: BigDecimal?, val status: String, val scale: String)

object Gamer {
    private val CM_PER_IN = BigDecimal("2.54")
    private val D360 = BigDecimal(360)
    private val THOUSAND = BigDecimal(1000)
    private fun dv(a: BigDecimal, b: BigDecimal): BigDecimal { if (b.signum() == 0) throw CalcError("Can't divide by zero"); return a.divide(b, Num.MC) }

    /** the same feel at a new DPI: sens x old DPI / new DPI */
    fun newDpi(sens: BigDecimal, oldDpi: BigDecimal, newDpi: BigDecimal): BigDecimal = dv(positive(sens, "Sensitivity").multiply(positive(oldDpi, "DPI"), Num.MC), positive(newDpi, "DPI"))

    /** the refresh rates whose frame budget is shown */
    val REFRESH = listOf(60, 120, 144, 165, 240, 360)

    /** the share of the native pixels at [percent] per axis: p^2 / 100 % */
    fun pixelPercent(percent: BigDecimal): BigDecimal = percent.multiply(percent, Num.MC).divide(Num.HUNDRED, Num.MC)

    /** GB for [hours] of a stream at [kbps] */
    fun sizeFor(kbps: BigDecimal, hours: BigDecimal): BigDecimal = bitrate(kbps).gbPerHour.multiply(hours, Num.MC)

    // ---- the shown forms (engine rules, section 8): sens 4 decimals, cm / in per 360 2, ms 3, fps 2, GB 2
    fun sensText(x: BigDecimal) = Num.fixed(x, 4)
    fun distText(x: BigDecimal) = Num.fixed(x, 2)
    fun msText(x: BigDecimal) = Num.fixed(x, 3)
    fun fpsText(x: BigDecimal) = Num.fixed(x, 2)
    fun gbText(x: BigDecimal) = Num.fixed(x, 2)


    /** games.tsv: id, name, yaw, status, scale, source - TAB separated, # comments */
    fun parseGames(tsv: String): List<Game> = tsv.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { line ->
        val f = line.split('\t')
        if (f.size < 4) null
        else Game(f[0].trim(), f[1].trim(), f[2].trim().takeIf { it.isNotEmpty() }?.let { BigDecimal(it) }, f[3].trim(), f.getOrElse(4) { "" }.trim())
    }.toList()

    fun positive(x: BigDecimal?, what: String): BigDecimal { if (x == null || x.signum() <= 0) throw CalcError("$what has to be above 0"); return x }

    fun cm360(sens: BigDecimal, yaw: BigDecimal, dpi: BigDecimal): BigDecimal {
        val countsPer360 = dv(D360, positive(sens, "Sensitivity").multiply(positive(yaw, "Yaw"), Num.MC).multiply(positive(dpi, "DPI"), Num.MC))
        return countsPer360.multiply(CM_PER_IN, Num.MC)
    }
    fun in360(sens: BigDecimal, yaw: BigDecimal, dpi: BigDecimal): BigDecimal = dv(cm360(sens, yaw, dpi), CM_PER_IN)

    fun convert(sensA: BigDecimal, yawA: BigDecimal, dpiA: BigDecimal, yawB: BigDecimal, dpiB: BigDecimal): BigDecimal =
        dv(positive(sensA, "Sensitivity").multiply(positive(yawA, "Yaw"), Num.MC).multiply(positive(dpiA, "DPI"), Num.MC),
            positive(yawB, "Yaw").multiply(positive(dpiB, "DPI"), Num.MC))

    /** the sens that turns 360 degrees in [cm] */
    fun sensFor(cm: BigDecimal, yaw: BigDecimal, dpi: BigDecimal): BigDecimal =
        dv(D360.multiply(CM_PER_IN, Num.MC), positive(cm, "cm/360").multiply(positive(yaw, "Yaw"), Num.MC).multiply(positive(dpi, "DPI"), Num.MC))

    fun edpi(sens: BigDecimal, dpi: BigDecimal): BigDecimal = sens.multiply(dpi, Num.MC)

    data class SensResult(val sensB: BigDecimal, val cm360: BigDecimal, val in360: BigDecimal, val edpiA: BigDecimal, val edpiB: BigDecimal)

    fun sens(sensA: BigDecimal, yawA: BigDecimal, dpiA: BigDecimal, yawB: BigDecimal, dpiB: BigDecimal): SensResult {
        val b = convert(sensA, yawA, dpiA, yawB, dpiB)
        return SensResult(b, cm360(sensA, yawA, dpiA), in360(sensA, yawA, dpiA), edpi(sensA, dpiA), edpi(b, dpiB))
    }

    // ---- frame time
    fun frameMs(fps: BigDecimal): BigDecimal = dv(THOUSAND, positive(fps, "FPS"))
    fun fps(ms: BigDecimal): BigDecimal = dv(THOUSAND, positive(ms, "Frame time"))

    // ---- aspect ratio and resolution
    data class Aspect(val w: Long, val h: Long, val rw: Long, val rh: Long, val decimal: BigDecimal, val nearest: String?) {
        /** "16:9", "43:18 (about 21:9)" */
        fun text(): String = "$rw:$rh" + if (nearest != null && nearest != "$rw:$rh") " (about $nearest)" else ""
    }
    /** the common names (engine rules, section 8) - the closest within 3% */
    private val COMMON = listOf(Triple("16:9", 16L, 9L), Triple("16:10", 16L, 10L), Triple("21:9", 21L, 9L), Triple("32:9", 32L, 9L), Triple("4:3", 4L, 3L),
        Triple("5:4", 5L, 4L), Triple("3:2", 3L, 2L))

    fun aspect(w: Long, h: Long): Aspect {
        if (w <= 0 || h <= 0) throw CalcError("Width and height have to be above 0")
        val g = BigInteger.valueOf(w).gcd(BigInteger.valueOf(h)).toLong()
        val dec = BigDecimal(w).divide(BigDecimal(h), Num.MC)
        // the closest common name within 3% (2560 x 1080 = 64:27, about 21:9)
        val near = COMMON.minByOrNull { (_, a, b) -> Math.abs(a.toDouble() / b - dec.toDouble()) / (a.toDouble() / b) }!!
        val off = Math.abs(near.second.toDouble() / near.third - dec.toDouble()) / (near.second.toDouble() / near.third)
        return Aspect(w, h, w / g, h / g, dec, if (off <= 0.03) near.first else null)
    }

    /** a resolution at [percent] render scale: each side scaled and rounded to whole pixels */
    fun scale(w: Long, h: Long, percent: BigDecimal): Pair<Long, Long> {
        positive(percent, "Scale")
        if (w <= 0 || h <= 0) throw CalcError("Width and height have to be above 0")
        fun side(x: Long) = BigDecimal(x).multiply(percent, Num.MC).divide(Num.HUNDRED, Num.MC).setScale(0, RoundingMode.HALF_UP).toLong()
        return side(w) to side(h)
    }

    /** the height for [w] at a:b */
    fun heightFor(w: Long, a: Long, b: Long): Long = BigDecimal(w).multiply(BigDecimal(b)).divide(BigDecimal(a), Num.MC).setScale(0, RoundingMode.HALF_UP).toLong()

    fun pixels(w: Long, h: Long): Long = w * h

    // ---- stream bitrate
    data class Bitrate(val gbPerHour: BigDecimal, val gibPerHour: BigDecimal, val mbPerMinute: BigDecimal, val hoursPer100Gb: BigDecimal)

    /** [kbps] kilobits a second (1000 bits) -> storage per hour / minute */
    fun bitrate(kbps: BigDecimal): Bitrate {
        positive(kbps, "Bitrate")
        val bytesPerSec = kbps.multiply(THOUSAND).divide(BigDecimal(8), Num.MC)
        val perHour = bytesPerSec.multiply(BigDecimal(3600), Num.MC)
        return Bitrate(perHour.divide(BigDecimal("1E9"), Num.MC), perHour.divide(BigDecimal(1073741824), Num.MC),
            bytesPerSec.multiply(BigDecimal(60), Num.MC).divide(BigDecimal("1E6"), Num.MC), dv(BigDecimal("1E11"), perHour))
    }
}
