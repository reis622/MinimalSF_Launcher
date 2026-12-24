package com.minimal.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * "?" prefix in apps mode: "?map <text>" (Google Maps search), "?tr <text>" (translation, see
 * [QuickTranslate]) and "?sys" (phone info, see [SysInfo]). The keyboard's auto-space after "?" is ignored and the keywords are case-insensitive.
 * "=" prefix: "=25*8" (calculator, see [Calculator]).
 */
object QuickSearch {
    enum class Kind { MAP, TR, SYS, CALC }
    class Query(val kind: Kind, val text: String)

    private const val PREFIX = '?'
    private const val CALC_PREFIX = '='
    private const val MAPS_PACKAGE = "com.google.android.apps.maps"

    private fun skippable(c: Char) = c.isWhitespace() || c == '\u200B'

    /** Null when [raw] is not a "?map" / "?tr" / "?sys" / "=" query. */
    fun parse(raw: String): Query? {
        val t = raw.trimStart(::skippable)
        if (t.isEmpty()) return null
        if (t[0] == CALC_PREFIX) return Query(Kind.CALC, t.substring(1).trim { skippable(it) })
        if (t[0] != PREFIX) return null
        val rest = t.substring(1).trimStart(::skippable)
        val kind = when {
            keyword(rest, "map") -> Kind.MAP
            keyword(rest, "sys") -> Kind.SYS
            // Lite build: "?tr" is ordinary text
            keyword(rest, "tr") && TranslationFlavor.ENABLED -> Kind.TR
            else -> return null
        }
        val word = if (kind == Kind.TR) 2 else 3
        return Query(kind, rest.substring(word).trim { skippable(it) })
    }

    /**
     * Sticky "?tr" mode: if [raw] is "?tr" (the auto-space after "?" ignored, any case), optionally
     * followed by whitespace and more text, the text after it (empty for exactly "?tr"); otherwise null.
     * Never in the lite build.
     */
    fun trModeText(raw: String): String? {
        if (!TranslationFlavor.ENABLED) return null
        val t = raw.trimStart(::skippable)
        if (t.isEmpty() || t[0] != PREFIX) return null
        val rest = t.substring(1).trimStart(::skippable)
        if (rest.length < 2 || !rest.regionMatches(0, "tr", 0, 2, ignoreCase = true) ||
            (rest.length > 2 && !skippable(rest[2]))) return null
        return rest.substring(2).trimStart(::skippable)
    }

    /** [rest] starts with [word] (any case) followed by nothing or whitespace. */
    private fun keyword(rest: String, word: String): Boolean {
        if (rest.length < word.length || !rest.regionMatches(0, word, 0, word.length, ignoreCase = true)) return false
        return rest.length == word.length || skippable(rest[word.length])
    }

    /**
     * Google Maps search for [text]: a geo:0,0?q= intent (Google Maps first when it is installed, then
     * any app that handles it), then the maps web page. False when nothing could open it.
     */
    fun openMap(ctx: Context, text: String): Boolean {
        val q = text.trim()
        if (q.isEmpty()) return false
        val geo = Uri.parse("geo:0,0?q=" + Uri.encode(q))
        val attempts = listOf(
            Intent(Intent.ACTION_VIEW, geo).setPackage(MAPS_PACKAGE),
            Intent(Intent.ACTION_VIEW, geo),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(q)))
        )
        for (i in attempts) {
            try {
                ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: Exception) {}
        }
        return false
    }
}
