package com.minimal.launcher

/** Whether this build includes "?tr" translation (translate flavor: true, lite flavor: false). */
object TranslationFlavor {
    const val ENABLED = false

    /** Translate flavor only (the DeepL key row); never called in lite, see [ENABLED]. */
    fun addSettingsRows(a: SettingsActivity) {}
}
