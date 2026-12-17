package com.minimal.launcher

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * DeepL translation for "?tr" (translate flavor only). Used when the user saved an API key and
 * the network is up. The key is kept in the
 * app's settings and sent only in the Authorization header; it is never logged.
 */
object DeepL {
    private const val PREF = "deepl_key"
    private const val TIMEOUT_MS = 4000
    private const val CACHE_SIZE = 32

    /** Why DeepL wasn't used, for the hint shown instead of the result (null: no hint). */
    enum class Problem(val hint: Int?) {
        NONE(null),
        BAD_KEY(R.string.deepl_bad_key),
        QUOTA(R.string.deepl_quota)
    }

    class Result(val text: String?, val problem: Problem, val detected: String? = null)

    // --- Settings ---

    fun key(c: Context): String =
        c.getSharedPreferences("launcher_prefs", Context.MODE_PRIVATE).getString(PREF, "")?.trim() ?: ""

    private fun setKey(c: Context, key: String) {
        c.getSharedPreferences("launcher_prefs", Context.MODE_PRIVATE).edit().putString(PREF, key.trim()).apply()
    }

    /** "Off" or the masked key, e.g. "••••abcd:fx". */
    fun masked(c: Context): String {
        val k = key(c)
        if (k.isEmpty()) return c.getString(R.string.deepl_off)
        val suffix = if (k.endsWith(":fx")) ":fx" else ""
        val body = k.removeSuffix(suffix)
        return "••••" + body.takeLast(4) + suffix
    }

    fun addSettingsRow(a: SettingsActivity) {
        a.row(a.getString(R.string.deepl_key), { masked(a) }) {
            MinimalDialog.textInput(a, a.getString(R.string.deepl_key_dialog), a.getString(R.string.deepl_key_hint)) { typed ->
                setKey(a, typed) // empty clears it: translation off
                a.refresh()
            }
        }
    }

    // --- Translating ---

    fun online(c: Context): Boolean = try {
        val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Exception) { false }


    /** The final DeepL outcome for a text, cached per (pair, text). */
    class Final(val text: String, val from: String, val to: String)

    private val finals = object : LinkedHashMap<String, Final>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Final>?) = size > CACHE_SIZE
    }

    fun cachedFinal(a: String, b: String, text: String): Final? = synchronized(finals) { finals["$a|$b|$text"] }
    fun cacheFinal(a: String, b: String, text: String, f: Final) { synchronized(finals) { finals["$a|$b|$text"] = f } }

    /** DeepL language code for a detected language, as a language tag ("EN" -> "en", "PT-BR" -> "pt"). */
    fun detectedTag(code: String): String = code.substringBefore('-').lowercase()

    /** Whether [tag] can be a DeepL target, so a request towards it can be sent. */
    fun supportsTarget(tag: String) = targetCode(tag) != null

    /**
     * Translates [input] from [from] to [to] (language tags). Blocking: call off the main thread.
     * [xml] means [input] holds <x>…</x> names that must stay as they are.
     */
    fun translate(key: String, input: String, from: String?, to: String, xml: Boolean): Result {
        val src = if (from == null) null else sourceCode(from) ?: return Result(null, Problem.NONE)
        val dst = targetCode(to) ?: return Result(null, Problem.NONE)
        var conn: HttpURLConnection? = null
        try {
            val host = if (key.endsWith(":fx")) "https://api-free.deepl.com" else "https://api.deepl.com"
            conn = (URL("$host/v2/translate").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Authorization", "DeepL-Auth-Key $key")
                setRequestProperty("Content-Type", "application/json")
            }
            val body = JSONObject()
                .put("text", JSONArray().put(input))
                .put("target_lang", dst)
            if (src != null) body.put("source_lang", src)
            if (xml) body.put("tag_handling", "xml").put("ignore_tags", "x")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code != 200) return Result(null, when (code) { 403 -> Problem.BAD_KEY; 456 -> Problem.QUOTA; else -> Problem.NONE })
            val tr = JSONObject(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                .getJSONArray("translations").getJSONObject(0)
            val text = tr.getString("text")
            if (text.isBlank()) return Result(null, Problem.NONE)
            return Result(text, Problem.NONE, tr.optString("detected_source_language").ifEmpty { null })
        } catch (_: Exception) {
            return Result(null, Problem.NONE) // timeout, no connection, unreadable answer
        } finally {
            conn?.disconnect()
        }
    }

    /** DeepL source code for a language tag, or null if DeepL doesn't translate it. */
    private fun sourceCode(tag: String): String? = when (tag) {
        "no" -> "NB"
        "zh" -> "ZH"
        else -> tag.uppercase().takeIf { it in SOURCE }
    }

    /** DeepL target code: English and Portuguese need a variant. */
    private fun targetCode(tag: String): String? = when (tag) {
        "en" -> "EN-US"
        "pt" -> "PT-PT"
        else -> sourceCode(tag)
    }

    private val SOURCE = setOf(
        "AR", "BG", "CS", "DA", "DE", "EL", "EN", "ES", "ET", "FI", "FR", "HE", "HU", "ID", "IT", "JA", "KO",
        "LT", "LV", "NB", "NL", "PL", "PT", "RO", "RU", "SK", "SL", "SV", "TH", "TR", "UK", "VI", "ZH"
    )
}
