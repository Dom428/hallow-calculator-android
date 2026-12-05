// Hallow Calculator for Android - the phone's side of the settings: the app's private SharedPreferences behind the small Kv interface
// (the tests use a map), and the ECB fetch for currency rates (only when currency is on with the ECB as the source; at most once a day).
package com.hallow.calculator

import android.content.Context
import com.hallow.calculator.core.Kv
import com.hallow.calculator.core.Rates
import com.hallow.calculator.core.Settings
import java.net.HttpURLConnection
import java.net.URL

class PrefsKv(ctx: Context) : Kv {
    private val p = ctx.getSharedPreferences("calculator", Context.MODE_PRIVATE)
    override fun str(k: String): String? = try { p.getString(k, null) } catch (e: ClassCastException) { null }
    override fun long(k: String): Long? = if (!p.contains(k)) null else try { p.getLong(k, 0) } catch (e: ClassCastException) { null }
    override fun put(k: String, v: String?) { p.edit().apply { if (v == null) remove(k) else putString(k, v) }.apply() }
    override fun put(k: String, v: Long?) { p.edit().apply { if (v == null) remove(k) else putLong(k, v) }.apply() }
}

object Stores {
    @Volatile private var settings: Settings? = null
    fun settings(ctx: Context): Settings = settings ?: synchronized(this) { settings ?: Settings(PrefsKv(ctx.applicationContext)).also { settings = it } }
}

object RatesFetch {
    /** fetches the ECB file when currency is on and today's fetch hasn't been tried; keeps the old rates when it fails. Call off the main thread. */
    fun ifDue(s: Settings, now: Long = System.currentTimeMillis(), force: Boolean = false): Boolean {
        if (!s.currency || s.ratesSource != "ecb" || (!force && !s.ratesDue(now))) return false
        s.ratesTried = now
        return try {
            val c = URL(Rates.URL).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 15_000; c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "HallowCalculator/" + BuildConfig.VERSION_NAME)
            val text = try {
                if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
                c.inputStream.use { it.readBytes().take(200_000).toByteArray().toString(Charsets.UTF_8) }
            } finally { c.disconnect() }
            if (Rates.parse(text) == null) { s.ratesError = "The ECB's file wasn't usable - kept the last rates"; false }
            else { s.ratesXml = text; s.ratesFetched = now; s.ratesError = null; true }
        } catch (e: Exception) {
            s.ratesError = "Couldn't reach the ECB - kept the last rates"; false
        }
    }
}
