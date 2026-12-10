package com.minimal.launcher

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.IdentifiedLanguage
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import java.text.Collator
import java.util.Locale

/**
 * On-device translation for "?tr" (ML Kit). The language is detected, then the text goes from the
 * detected language to the other one of the pair. English is built in; other languages are
 * downloaded packs (asked first, see [State.NeedPack]). Everything here runs on the main thread:
 * ML Kit delivers its task results there.
 */
object QuickTranslate {
    sealed class State {
        object NeedPick : State()
        class NeedPack(val langs: List<String>) : State()
        object Downloading : State()
        class Done(val text: String, val from: String, val to: String) : State()
        class Failed(val message: String) : State()
    }

    private const val ENGLISH = "en"
    private const val PACK_MB = 35
    // Languages the detector can name that are close to a pair language; only used to prefer the pair
    private const val PAIR_CONFIDENCE = 0.2f

    private val downloading = mutableSetOf<String>()
    private var downloadError: String? = null
    private var cached: Triple<String, String, Translator>? = null

    private val langId by lazy {
        LanguageIdentification.getClient(LanguageIdentificationOptions.Builder().setConfidenceThreshold(0.01f).build())
    }

    // --- Languages ---

    fun packMb(count: Int) = PACK_MB * count

    private fun normalise(tag: String?): String? {
        if (tag.isNullOrEmpty()) return null
        val t = when (tag) { "iw" -> "he"; "in" -> "id"; "ji" -> "yi"; else -> tag }
        return TranslateLanguage.fromLanguageTag(t)
    }

    /** Name of a language in that language itself, e.g. "Türkçe". */
    fun name(tag: String): String {
        val l = Locale.forLanguageTag(tag)
        val n = l.getDisplayLanguage(l)
        return if (n.isEmpty()) tag else n.replaceFirstChar { it.titlecase(l) }
    }

    /** Every language ML Kit translates, as (tag, name), sorted by name. */
    fun languages(): List<Pair<String, String>> {
        val collator = Collator.getInstance(Locale("tr"))
        return TranslateLanguage.getAllLanguages().map { it to name(it) }.sortedWith { x, y -> collator.compare(x.second, y.second) }
    }

    private fun systemLanguage(): String? = normalise(Locale.getDefault().language)

    /**
     * The chosen pair, else the system language and English. Null when the system language is English
     * or one ML Kit can't translate and nothing was picked yet: the user is asked.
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
        detect(text) { found ->
            if (!current()) return@detect
            val (from, to) = decide(a, b, found)
            if (from == to) { cb(State.Failed(str(R.string.quick_unsupported))); return@detect }
            val needed = listOf(from, to).filter { it != ENGLISH }.distinct()
            RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel::class.java)
                .addOnSuccessListener { have ->
                    if (!current()) return@addOnSuccessListener
                    val haveTags = have.map { it.language }.toSet()
                    val missing = needed.filter { it !in haveTags }
                    when {
                        missing.isEmpty() -> translate(text, from, to, cb)
                        missing.any { it in downloading } -> cb(State.Downloading)
                        else -> {
                            val err = downloadError
                            downloadError = null
                            cb(if (err != null) State.Failed(err) else State.NeedPack(missing))
                        }
                    }
                }
                .addOnFailureListener { if (current()) cb(State.Failed(str(R.string.quick_error))) }
        }
    }

    private fun detect(text: String, done: (List<Pair<String, Float>>) -> Unit) {
        try {
            langId.identifyPossibleLanguages(text)
                .addOnSuccessListener { list: List<IdentifiedLanguage> ->
                    done(list.mapNotNull { l -> normalise(l.languageTag)?.let { it to l.confidence } })
                }
                .addOnFailureListener { done(emptyList()) }
        } catch (_: Exception) { done(emptyList()) }
    }

    /**
     * Text in language A goes to B, anything else goes to A. When the detector can't tell, the text is
     * taken to be B. A language the detector names that is not in the pair, but the pair is nearly as
     * likely, counts as the pair language (avoids a pointless extra pack for a near miss).
     */
    private fun decide(a: String, b: String, found: List<Pair<String, Float>>): Pair<String, String> {
        val top = found.firstOrNull()?.first
        var source = top
        if (top != null && top != a && top != b) {
            val near = found.filter { it.first == a || it.first == b }.maxByOrNull { it.second }
            if (near != null && near.second >= PAIR_CONFIDENCE) source = near.first
        }
        if (source == a) return a to b
        return (source ?: b) to a
    }

    private fun translate(text: String, from: String, to: String, cb: (State) -> Unit) {
        try {
            translator(from, to).translate(text)
                .addOnSuccessListener { cb(State.Done(it, from, to)) }
                .addOnFailureListener { cb(State.Failed(str(R.string.quick_error))) }
        } catch (_: Exception) {
            cb(State.Failed(str(R.string.quick_error)))
        }
    }

    private fun translator(from: String, to: String): Translator {
        cached?.let { if (it.first == from && it.second == to) return it.third; it.third.close() }
        val t = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build())
        cached = Triple(from, to, t)
        return t
    }

    // --- Language packs ---

    /** Downloads [langs] (no Wi-Fi-only condition). [done] gets true when all of them arrived. */
    fun download(langs: List<String>, done: (Boolean) -> Unit) {
        downloadError = null
        if (langs.isEmpty()) { done(true); return }
        val manager = RemoteModelManager.getInstance()
        var left = langs.size
        var failed = false
        for (l in langs) {
            downloading += l
            manager.download(TranslateRemoteModel.Builder(l).build(), DownloadConditions.Builder().build())
                .addOnFailureListener { failed = true }
                .addOnCompleteListener {
                    downloading -= l
                    if (--left == 0) {
                        if (failed) downloadError = str(R.string.quick_download_failed)
                        done(!failed)
                    }
                }
        }
    }

    fun release() {
        cached?.third?.close()
        cached = null
    }
}
