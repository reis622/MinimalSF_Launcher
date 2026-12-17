package com.minimal.launcher

import android.content.Context

/**
 * Lite build: no translation. "?tr" is never treated as a quick query (see [QuickSearch]), and there is
 * no "Çeviri dilleri" settings row (see [TranslationFlavor.addSettingsRow]); these members only keep
 * the shared code compiling without ML Kit.
 */
object QuickTranslate {
    sealed class State {
        object NeedPick : State()
        class NeedPack(val langs: List<String>) : State()
        object Downloading : State()
        class Done(val text: String, val from: String, val to: String, val source: String = "ml kit", val note: String? = null) : State()
        class Failed(val message: String) : State()
    }

    fun packMb(count: Int) = 0
    fun name(tag: String) = tag
    fun languages(): List<Pair<String, String>> = emptyList()
    fun pair(ctx: Context): Pair<String, String>? = null
    fun run(ctx: Context, text: String, current: () -> Boolean, cb: (State) -> Unit) {}
    fun download(langs: List<String>, done: (Boolean) -> Unit) { done(false) }
    fun release() {}
}
