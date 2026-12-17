package com.minimal.launcher

import android.content.Context
import java.text.Collator
import java.util.Locale

/**
 * Translation for "?tr", DeepL only (translate flavor). DeepL detects the language: the text goes to
 * language A, and if DeepL says it is already A it goes to B instead. Callbacks arrive on the main thread.
 */
object QuickTranslate {
    sealed class State {
        object NeedPick : State()
        /** Only produced by the old on-device engine; kept so the shared UI compiles. */
        class NeedPack(val langs: List<String>) : State()
        /** Only produced by the old on-device engine; kept so the shared UI compiles. */
        object Downloading : State()
        class Done(val text: String, val from: String, val to: String, val source: String = "deepl", val note: String? = null) : State()
        /** A short hint shown as the row text, e.g. no key or no internet. */
        class Failed(val message: String) : State()
    }

    private const val ENGLISH = "en"

    // --- Languages ---

    fun packMb(count: Int) = 0

    private fun normalise(tag: String?): String? {
        if (tag.isNullOrEmpty()) return null
        val t = when (tag) { "iw" -> "he"; "in" -> "id"; "ji" -> "yi"; "nb" -> "no"; else -> tag }
        return t.takeIf { DeepL.supportsTarget(it) }
    }

    /** Name of a language in that language itself, e.g. "Türkçe". */
    fun name(tag: String): String {
        val l = Locale.forLanguageTag(tag)
        val n = l.getDisplayLanguage(l)
        return if (n.isEmpty()) tag else n.replaceFirstChar { it.titlecase(l) }
    }

    /** Every language the translation supports, as (tag, name), sorted by name. */
    fun languages(): List<Pair<String, String>> {
        val collator = Collator.getInstance(Locale("tr"))
        return LANGS.map { it to name(it) }.sortedWith { x, y -> collator.compare(x.second, y.second) }
    }

    private fun systemLanguage(): String? = normalise(Locale.getDefault().language)

    /**
     * The chosen pair, else the system language and English. Null when the system language is English
     * or one the translation doesn't support and nothing was picked yet: the user is asked.
     */
    fun pair(ctx: Context): Pair<String, String>? {
        val a = normalise(Prefs.trLangA(ctx)); val b = normalise(Prefs.trLangB(ctx))
        if (a != null && b != null && a != b) return a to b
        val sys = systemLanguage()
        return if (sys != null && sys != ENGLISH) sys to ENGLISH else null
    }

    // --- Translating ---

    /** Calls [cb] once with the outcome, unless [current] says the query has moved on. */
    fun run(ctx: Context, text: String, current: () -> Boolean, cb: (State) -> Unit) {
        val (a, b) = pair(ctx) ?: run { cb(State.NeedPick); return }
        val key = DeepL.key(ctx)
        when {
            key.isEmpty() -> cb(State.Failed(str(R.string.deepl_no_key)))
            !DeepL.online(ctx) -> cb(State.Failed(str(R.string.deepl_offline)))
            else -> deepl(text, a, b, key) { result, problem ->
                if (!current()) return@deepl
                cb(result ?: State.Failed(problem.hint?.let { str(it) } ?: str(R.string.deepl_offline)))
            }
        }
    }

    /**
     * DeepL decides the direction. The prepared text goes to DeepL with target A and no source; if DeepL
     * detected A (the text is already in A) it is sent again with source A and target B. Otherwise the
     * first result is used (detected -> A), even if the detected language is neither A nor B.
     */
    private fun deepl(text: String, a: String, b: String, key: String, done: (State?, DeepL.Problem) -> Unit) {
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        Thread {
            DeepL.cachedFinal(a, b, text)?.let { f ->
                main.post { done(State.Done(f.text, f.from, f.to, "deepl"), DeepL.Problem.NONE) }
                return@Thread
            }
            // Slang on the first request only when B is Turkish (and A isn't): if A is Turkish, a text in A
            // is prepared again with slang for the second request, and a non-A text is never Turkish.
            val slangFirst = b == "tr" && a != "tr"
            var problem = DeepL.Problem.NONE
            var final: DeepL.Final? = null

            val first = deeplOnce(key, TranslatePrep.prepare(text, if (slangFirst) "tr" else ""), null, a)
            problem = first.second
            val detected = first.third
            if (first.first != null) {
                if (detected != null && DeepL.detectedTag(detected) == a) {
                    val second = deeplOnce(key, TranslatePrep.prepare(text, a), a, b)
                    problem = second.second
                    if (second.first != null) final = DeepL.Final(second.first!!, a, b)
                } else {
                    final = DeepL.Final(first.first!!, detected?.let { DeepL.detectedTag(it) } ?: b, a)
                }
            }
            final?.let { DeepL.cacheFinal(a, b, text, it) }
            val result = final?.let { State.Done(it.text, it.from, it.to, "deepl") }
            val p = problem
            main.post { done(result, p) }
        }.start()
    }

    /** One DeepL translation of [prep] (names protected, plain retry if a name was lost). text, problem, detected. */
    private fun deeplOnce(key: String, prep: TranslatePrep.Prepared, from: String?, to: String): Triple<String?, DeepL.Problem, String?> {
        var problem = DeepL.Problem.NONE
        var out: String? = null
        var detected: String? = null
        if (prep.hasTokens) {
            val r = DeepL.translate(key, prep.deeplInput, from, to, xml = true)
            problem = r.problem
            detected = r.detected
            out = r.text?.let { prep.restoreDeepL(it) }
        }
        if (out == null && problem == DeepL.Problem.NONE) {
            // no protected names, or DeepL dropped one: translate the plain text
            val r = DeepL.translate(key, prep.plainInput, from, to, xml = false)
            problem = r.problem
            if (detected == null) detected = r.detected
            out = r.text?.let { prep.finish(prep.unescapeXml(it)) }
        }
        return Triple(out, problem, detected)
    }

    /** Never called: nothing is downloaded any more. Kept so the shared UI compiles. */
    fun download(langs: List<String>, done: (Boolean) -> Unit) { done(false) }

    /** Nothing to release any more; kept for the shared code. */
    fun release() {}

    /** Languages DeepL translates (the ones it can target; variants folded into their base tag). */
    private val LANGS = listOf(
        "ar", "bg", "cs", "da", "de", "el", "en", "es", "et", "fi", "fr", "he", "hu", "id", "it", "ja", "ko",
        "lt", "lv", "no", "nl", "pl", "pt", "ro", "ru", "sk", "sl", "sv", "th", "tr", "uk", "vi", "zh"
    )
}
