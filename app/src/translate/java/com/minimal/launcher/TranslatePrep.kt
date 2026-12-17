package com.minimal.launcher

import java.util.Locale

/**
 * Text clean-up for "?tr" (pure Kotlin, no Android types):
 * - names and quoted text are swapped for numbered placeholders, so the model leaves them alone,
 * - a small set of Turkish chat abbreviations is spelled out when the source is Turkish,
 * - a final period is added when the text has no closing punctuation, and removed again from the result.
 */
object TranslatePrep {
    private val TR = Locale("tr")

    /** Prepared text, plus what [restore] needs to put the protected words back. */
    class Prepared(
        val input: String,
        /** The same text without placeholders (slang and period only): the fallback input. */
        val plainInput: String,
        private val tokens: List<String>,
        private val addedPeriod: Boolean,
        /** The DeepL form of [input]: protected names as <x>…</x>, the rest XML-escaped. */
        val deeplInput: String = plainInput
    ) {
        val hasTokens get() = tokens.isNotEmpty()

        /** [out] with the original words back, or null if the model lost or garbled a placeholder. */
        fun restore(out: String): String? {
            if (tokens.isEmpty()) return finish(out)
            val seen = HashSet<Int>()
            val restored = PLACEHOLDER.replace(out) { m ->
                val i = m.groupValues[1].toInt()
                if (i in 1..tokens.size) { seen += i; tokens[i - 1] } else m.value
            }
            return if (seen.size == tokens.size) finish(restored) else null
        }

        /**
         * DeepL output of [deeplInput] with the <x> tags removed, or null if a protected name is missing
         * or was changed (then the plain text is translated instead).
         */
        fun restoreDeepL(out: String): String? {
            val found = X_TAG.findAll(out).map { unescape(it.groupValues[1]) }.toList()
            if (found.size != tokens.size || !found.containsAll(tokens) || !tokens.containsAll(found)) return null
            return finish(unescape(X_TAG.replace(out) { it.groupValues[1] }))
        }

        fun unescapeXml(out: String) = unescape(out)

        /** Result when no placeholders were used (or after the fallback). */
        fun finish(out: String): String {
            val t = out.trim()
            return if (addedPeriod && t.endsWith(".")) t.dropLast(1).trimEnd() else t
        }
    }

    private val PLACEHOLDER = Regex("""\[\s*(\d+)\s*]""")
    private val STRAIGHT_QUOTES = Regex("\"([^\"]+)\"")
    private val CURLY_QUOTES = Regex("\u201C([^\u201D]+)\u201D")
    // A word with an optional Turkish suffix after an apostrophe ("Ali'nin"); the placeholder takes the suffix too
    private val WORD = Regex("""\p{L}[\p{L}\p{N}]*(?:['\u2019]\p{L}+)?""")
    private const val SENTENCE_END = ".!?\u2026\n\r"
    private const val FINAL_PUNCTUATION = ".!?\u2026:;\"'\u201D\u2019\u00BB)"

    private val SLANG = mapOf(
        "naber" to "ne haber", "nbr" to "ne haber", "slm" to "selam", "mrb" to "merhaba", "mrhb" to "merhaba",
        "tmm" to "tamam", "tşk" to "teşekkürler", "tsk" to "teşekkürler", "sağol" to "sağ ol",
        "nasılsn" to "nasılsın", "bi" to "bir", "hrkes" to "herkes"
    )
    private val SLANG_RX = Regex(
        "(?<![\\p{L}\\p{N}])(" + SLANG.keys.joinToString("|") { Regex.escape(it) } + ")(?![\\p{L}\\p{N}])",
        RegexOption.IGNORE_CASE
    )

    private val X_TAG = Regex("""<x(?:\s[^>]*)?>(.*?)</x>""", RegexOption.DOT_MATCHES_ALL)

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun unescape(s: String) = s
        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
        .replace(Regex("&#(\\d+);")) { m -> m.groupValues[1].toIntOrNull()?.takeIf { it in 1..0x10FFFF }?.let { String(Character.toChars(it)) } ?: m.value }
        .replace("&amp;", "&")

    /** [original] XML-escaped, with quoted text and names (same choice as the placeholders) in <x>…</x>. */
    private fun xmlForm(original: String): String {
        val held = ArrayList<String>()
        fun mark(i: Int) = "\u0001${i}\u0001"
        fun hold(s: String): String { held += s; return mark(held.size - 1) }
        var p = STRAIGHT_QUOTES.replace(original) { hold(it.groupValues[1]) }
        p = CURLY_QUOTES.replace(p) { hold(it.groupValues[1]) }
        p = protectNames(p, ::hold)
        val sb = StringBuilder()
        var last = 0
        for (m in Regex("\u0001(\\d+)\u0001").findAll(p)) {
            sb.append(escape(p.substring(last, m.range.first)))
            sb.append("<x>").append(escape(held[m.groupValues[1].toInt()])).append("</x>")
            last = m.range.last + 1
        }
        return sb.append(escape(p.substring(last))).toString()
    }

    fun prepare(text: String, from: String): Prepared {
        val original = text.trim()
        val hadFinal = original.isNotEmpty() && original.last() in FINAL_PUNCTUATION

        // 1. protect quoted text and names with placeholders
        val tokens = ArrayList<String>()
        fun hold(s: String): String { tokens += s; return "[${tokens.size}]" }
        var p = STRAIGHT_QUOTES.replace(original) { hold(it.groupValues[1]) }
        p = CURLY_QUOTES.replace(p) { hold(it.groupValues[1]) }
        p = protectNames(p, ::hold)

        // 2. slang (Turkish only), 3. final period
        val plain = finishInput(if (from == "tr") spellOut(original) else original, hadFinal)
        val protectedText = finishInput(if (from == "tr") spellOut(p) else p, hadFinal)
        // DeepL: same text, but names wrapped in <x>…</x> (sent with tag_handling=xml, ignore_tags=x)
        val xml = finishInput(if (from == "tr") spellOut(xmlForm(original)) else xmlForm(original), hadFinal)
        return Prepared(protectedText, plain, tokens, !hadFinal, xml)
    }

    private fun finishInput(s: String, hadFinal: Boolean) = if (hadFinal || s.isEmpty()) s else "$s."

    /** Uppercase-initial words (two letters or more) that don't start a sentence. */
    private fun protectNames(s: String, hold: (String) -> String): String {
        val sb = StringBuilder()
        var last = 0
        for (m in WORD.findAll(s)) {
            val w = m.value
            if (w.length < 2 || !isUpper(w[0])) continue
            // The word before it decides: nothing, or sentence-ending punctuation, means it starts a sentence
            var i = m.range.first - 1
            while (i >= 0 && s[i] in " \t") i--
            if (i < 0 || s[i] in SENTENCE_END) continue
            sb.append(s, last, m.range.first).append(hold(w))
            last = m.range.last + 1
        }
        return sb.append(s, last, s.length).toString()
    }

    /** Uppercase by Turkish rules (İ and I count, ı does not). */
    private fun isUpper(c: Char): Boolean {
        val one = c.toString()
        return one.lowercase(TR) != one
    }

    private fun spellOut(s: String): String = SLANG_RX.replace(s) { m ->
        val r = SLANG.getValue(m.value.lowercase(TR))
        if (isUpper(m.value[0])) r.replaceFirstChar { it.titlecase(TR) } else r
    }
}
