// Hallow Calculator for Android - the app's settings and its history tape, over a tiny key-value store (SharedPreferences on the phone,
// a map in the tests). Nothing here leaves the phone; the history and settings are left out of Android backups.
package com.hallow.calculator.core

import java.math.BigDecimal

interface Kv {
    fun str(k: String): String?
    fun long(k: String): Long?
    fun put(k: String, v: String?)
    fun put(k: String, v: Long?)
}

class MemoryKv : Kv {
    private val m = HashMap<String, Any>()
    override fun str(k: String) = m[k] as? String
    override fun long(k: String) = m[k] as? Long
    override fun put(k: String, v: String?) { if (v == null) m.remove(k) else m[k] = v }
    override fun put(k: String, v: Long?) { if (v == null) m.remove(k) else m[k] = v }
}

/** the sens converter's favourite (shown by the home-screen widget) */
data class SensFav(val gameA: String, val sensA: String, val dpiA: String, val gameB: String, val dpiB: String, val yawA: String = "", val yawB: String = "") {
    fun encode() = listOf(gameA, sensA, dpiA, gameB, dpiB, yawA, yawB).joinToString("\t")
    companion object {
        fun decode(s: String?): SensFav? {
            val f = s?.split('\t') ?: return null
            if (f.size < 5) return null
            return SensFav(f[0], f[1], f[2], f[3], f[4], f.getOrElse(5) { "" }, f.getOrElse(6) { "" })
        }
    }
}

class Settings(private val kv: Kv) {
    private val SEP = '\u001F'
    private fun bool(k: String, def: Boolean) = kv.long(k)?.let { it != 0L } ?: def

    init {
        // 1.1: where the currency rates come from - someone who had currency on in 1.0 keeps the ECB; everyone else types them
        if (kv.str("ratesSource") == null) kv.put("ratesSource", if (bool("currency", false)) "ecb" else "mine")
    }

    var degrees: Boolean get() = bool("degrees", true); set(v) = kv.put("degrees", if (v) 1L else 0L)
    var haptics: Boolean get() = bool("haptics", true); set(v) = kv.put("haptics", if (v) 1L else 0L)
    var keepHistory: Boolean get() = bool("keepHistory", true); set(v) { kv.put("keepHistory", if (v) 1L else 0L); if (!v) { kv.put("history", null as String?); names = emptyMap() } }
    /** currency: OFF until turned on (then the ECB's daily rates are fetched) */
    var currency: Boolean get() = bool("currency", false); set(v) = kv.put("currency", if (v) 1L else 0L)
    var mode: String get() = kv.str("mode") ?: "basic"; set(v) = kv.put("mode", v)
    var progBase: Int get() = (kv.long("progBase") ?: 10L).toInt(); set(v) = kv.put("progBase", v.toLong())
    var progBits: Int get() = (kv.long("progBits") ?: 64L).toInt(); set(v) = kv.put("progBits", v.toLong())
    var ans: BigDecimal get() = kv.str("ans")?.let { try { BigDecimal(it) } catch (e: NumberFormatException) { null } } ?: BigDecimal.ZERO; set(v) = kv.put("ans", v.toPlainString())

    // the cached ECB file and when it was fetched
    var ratesXml: String? get() = kv.str("ratesXml"); set(v) = kv.put("ratesXml", v)
    var ratesFetched: Long? get() = kv.long("ratesFetched"); set(v) = kv.put("ratesFetched", v)
    var ratesError: String? get() = kv.str("ratesError"); set(v) = kv.put("ratesError", v)
    fun rates(): Rates? = if (!currency) null else if (ratesSource == "mine") myRates() else ratesXml?.let { xml -> ecbFrom.takeIf { it === xml || it == xml }?.let { ecb } ?: Rates.parse(xml).also { ecb = it; ecbFrom = xml } }
    // 1.3: the ECB file is parsed once and kept until it changes (the answer under the line asked for it again on every key press)
    private var ecbFrom: String? = null; private var ecb: Rates? = null
    /** at most once per calendar day (the phone's own day), and only with the ECB as the source */
    fun ratesDue(now: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Boolean = currency && ratesSource == "ecb" && (ratesTried == null || day(ratesTried!!, zone) != day(now, zone))
    private fun day(ms: Long, zone: java.time.ZoneId) = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    /** the last attempt, good or not (so a failing network isn't asked again and again the same day) */
    var ratesTried: Long? get() = kv.long("ratesTried"); set(v) = kv.put("ratesTried", v)
    /** turning currency off forgets the cached rates too */
    fun currencyOff() { currency = false; ratesXml = null; ratesFetched = null; ratesTried = null; ratesError = null }

    // ---- 1.1
    /** the kept names ("rent = 1450"), only while the history is kept */
    var names: Map<String, Value> get() = Names.decode(kv.str("names")); set(v) = kv.put("names", if (v.isEmpty() || !keepHistory) null else Names.encode(v))
    /** digit grouping in the box (off by default) */
    var groupDigits: Boolean get() = bool("groupDigits", false); set(v) = kv.put("groupDigits", if (v) 1L else 0L)
    var progUnsigned: Boolean get() = bool("progUnsigned", false); set(v) = kv.put("progUnsigned", if (v) 1L else 0L)
    /** "mine" (rates you type - nothing is downloaded) or "ecb" */
    var ratesSource: String get() = if (kv.str("ratesSource") == "ecb") "ecb" else "mine"; set(v) = kv.put("ratesSource", if (v == "ecb") "ecb" else "mine")
    var myRatesBase: String get() = kv.str("myRatesBase") ?: "EUR"; set(v) = kv.put("myRatesBase", v)
    var myRatesText: String get() = kv.str("myRatesText") ?: ""; set(v) = kv.put("myRatesText", v)
    var myRatesSaved: String? get() = kv.str("myRatesSaved"); set(v) = kv.put("myRatesSaved", v)
    fun myRates(): Rates? = if (myRatesText.isBlank()) null else Rates.parseTyped(myRatesBase, myRatesText, myRatesSaved ?: "").first
    /** the graph's lines (at most four) and what a tap finds */
    var graphLines: List<String> get() = kv.str("graphLines")?.split(SEP)?.take(4) ?: listOf("x^2 - 2", "x/2 + 1")
        set(v) = kv.put("graphLines", v.take(4).joinToString(SEP.toString()) { it.replace(SEP, ' ').replace('\n', ' ') })
    var graphTap: String get() = if (kv.str("graphTap") == "crossings") "crossings" else "roots"; set(v) = kv.put("graphTap", v)

    /** the memory (MC MR M+ M- MS; "mem" in a line) */
    var mem: BigDecimal get() = kv.str("mem")?.let { try { BigDecimal(it) } catch (e: NumberFormatException) { null } } ?: BigDecimal.ZERO; set(v) = kv.put("mem", v.toPlainString())

    var sensFav: SensFav? get() = SensFav.decode(kv.str("sensFav")); set(v) = kv.put("sensFav", v?.encode())
    /** the converter's last choices */
    var sensForm: SensFav? get() = SensFav.decode(kv.str("sensForm")); set(v) = kv.put("sensForm", v?.encode())

    // ---- the mini calculator widget's line
    var widgetLine: String get() = kv.str("widgetLine") ?: ""; set(v) = kv.put("widgetLine", v)
    var widgetResult: String get() = kv.str("widgetResult") ?: ""; set(v) = kv.put("widgetResult", v)

    // ---- the history tape (newest first, at most [History.MAX] unpinned lines; pinned ones never drop)
    fun history(): List<History.Entry> = History.decode(kv.str("history"))
    fun addHistory(e: History.Entry) { if (keepHistory) kv.put("history", History.encode(History.add(history(), e))) }
    fun setHistory(l: List<History.Entry>) { if (keepHistory) kv.put("history", History.encode(History.trim(l))) }
    /** clearing keeps the pinned lines */
    fun clearHistory() = kv.put("history", History.encode(history().filter { it.pinned }).ifEmpty { null })
}

object History {
    const val MAX = 200
    const val MAX_PINS = 50
    /** 1.1: [pinned] lines are listed first (newest pin first, by [pinnedAt]) and don't count toward the 200 */
    data class Entry(val expr: String, val result: String, val at: Long, val pinned: Boolean = false, val pinnedAt: Long = 0)

    fun add(list: List<Entry>, e: Entry): List<Entry> {
        if (list.firstOrNull()?.let { it.expr == e.expr && it.result == e.result } == true) return list   // the same = twice
        return trim(listOf(e) + list)
    }
    /** the 200 counts the unpinned lines only */
    fun trim(list: List<Entry>): List<Entry> { var n = 0; return list.filter { it.pinned || ++n <= MAX } }
    /** pinned first (newest pin first), then the rest as they are (newest first) */
    fun ordered(list: List<Entry>): List<Entry> = list.filter { it.pinned }.sortedByDescending { it.pinnedAt } + list.filter { !it.pinned }
    /** the entries whose line or answer has [query] in it (any case; digits also match the grouped form) */
    fun matches(e: Entry, query: String): Boolean {
        val q = query.trim(); if (q.isEmpty()) return true
        fun has(s: String) = s.contains(q, ignoreCase = true)
        return has(e.expr) || has(e.result) || has(Num.group(e.result)) || has(Grouping.line(e.result)) || has(e.expr.replace(",", "")) || has(e.result.replace(",", ""))
    }
    fun search(list: List<Entry>, query: String) = ordered(list).filter { matches(it, query) }

    // one entry a line, its fields split by U+001F (they can't be typed); newlines in a field become spaces
    private const val SEP = '\u001F'
    private fun clean(s: String) = s.replace('\n', ' ').replace('\r', ' ').replace(SEP, ' ')
    // 1.1: a pinned line has two more fields - 1 and when it was pinned (1.0 reads only the first three)
    fun encode(list: List<Entry>): String = list.joinToString("\n") { "${clean(it.expr)}$SEP${clean(it.result)}$SEP${it.at}" + if (it.pinned) "$SEP" + "1$SEP${it.pinnedAt}" else "" }
    fun decode(s: String?): List<Entry> = s?.lineSequence()?.mapNotNull { l ->
        val f = l.split(SEP); if (f.size >= 3) f[2].toLongOrNull()?.let { Entry(f[0], f[1], it, f.getOrNull(3) == "1", f.getOrNull(4)?.toLongOrNull() ?: 0L) } else null
    }?.toList() ?: emptyList()
}
