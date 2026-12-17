package com.minimal.launcher

/** Whether this build includes "?tr" translation (translate flavor: true, lite flavor: false). */
object TranslationFlavor {
    const val ENABLED = true

    /** Extra rows on the search & keyboard page, right under "Çeviri dilleri": the DeepL API key. */
    fun addSettingsRows(a: SettingsActivity) = DeepL.addSettingsRow(a)
}
