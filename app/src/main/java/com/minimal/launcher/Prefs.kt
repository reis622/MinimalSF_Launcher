package com.minimal.launcher

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

object Prefs {
    private const val P = "launcher_prefs"

    private fun p(c: Context) = c.getSharedPreferences(P, Context.MODE_PRIVATE)

    fun registerListener(c: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        p(c).registerOnSharedPreferenceChangeListener(l)
    fun unregisterListener(c: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        p(c).unregisterOnSharedPreferenceChangeListener(l)

    fun showMusic(c: Context) = p(c).getBoolean("show_music", false)
    fun setShowMusic(c: Context, v: Boolean) { p(c).edit().putBoolean("show_music", v).apply() }
    /** With the bar on: hide it while nothing is playing (paused or stopped). */
    fun musicOnlyWhenPlaying(c: Context) = p(c).getBoolean("music_only_playing", false)
    fun setMusicOnlyWhenPlaying(c: Context, v: Boolean) { p(c).edit().putBoolean("music_only_playing", v).apply() }

    fun autoDelay(c: Context) = p(c).getLong("auto_delay", 100L)
    fun setAutoDelay(c: Context, v: Long) { p(c).edit().putLong("auto_delay", v).apply() }

    /** "phone" (as the language gives it), "lower" (pm) or "upper" (PM). 12 hour clock only. */
    fun amPmCase(c: Context): String = p(c).getString("am_pm_case", "phone") ?: "phone"
    fun setAmPmCase(c: Context, v: String) { p(c).edit().putString("am_pm_case", v).apply() }

    /** "dark" (default), "light" or "system" (follows the phone's dark theme). */
    fun theme(c: Context): String = p(c).getString("theme", "dark") ?: "dark"
    fun setTheme(c: Context, v: String) { p(c).edit().putString("theme", v).apply() }

    fun use24hClock(c: Context) = p(c).getBoolean("use_24h", false)
    fun setUse24hClock(c: Context, v: Boolean) { p(c).edit().putBoolean("use_24h", v).apply() }

    fun isFirstLaunch(c: Context) = !p(c).getBoolean("first_launch_done", false)
    fun setFirstLaunchDone(c: Context) { p(c).edit().putBoolean("first_launch_done", true).apply() }


    fun searchAtBottom(c: Context) = p(c).getBoolean("search_bottom", false)
    fun setSearchAtBottom(c: Context, v: Boolean) { p(c).edit().putBoolean("search_bottom", v).apply() }

    // --- What's on the home screen ---
    fun showClock(c: Context) = p(c).getBoolean("show_clock", true)
    fun setShowClock(c: Context, v: Boolean) { p(c).edit().putBoolean("show_clock", v).apply() }

    fun showDate(c: Context) = p(c).getBoolean("show_date", true)
    fun setShowDate(c: Context, v: Boolean) { p(c).edit().putBoolean("show_date", v).apply() }

    // Off by default: used/total memory in the top corner, for those who like the look
    fun showRam(c: Context) = p(c).getBoolean("show_ram", false)
    fun setShowRam(c: Context, v: Boolean) { p(c).edit().putBoolean("show_ram", v).apply() }

    /** Hides the status bar on the home screen; a swipe from the top edge shows it for a moment. */
    fun hideStatusBar(c: Context) = p(c).getBoolean("hide_status_bar", false)
    fun setHideStatusBar(c: Context, v: Boolean) { p(c).edit().putBoolean("hide_status_bar", v).apply() }

    // --- Options that used to be in MinimalSF Extended (moved into the launcher in 1.3.4) ---
    // Until one is changed here, the value set in the plugin (MinimalSF's copy of it) is kept, so nobody
    // loses a setting when updating.
    private fun ext(c: Context) = c.getSharedPreferences("extended", Context.MODE_PRIVATE)
    private fun moved(c: Context, key: String, old: String, def: Boolean) =
        p(c).getBoolean(key, ext(c).getBoolean(old, def))

    fun colourIcons(c: Context) = moved(c, "colour_icons", "colour_icons", false)
    fun setColourIcons(c: Context, v: Boolean) { p(c).edit().putBoolean("colour_icons", v).apply() }
    fun hideEmptySearch(c: Context) = moved(c, "hide_empty_search", "hide_search", false)
    fun setHideEmptySearch(c: Context, v: Boolean) { p(c).edit().putBoolean("hide_empty_search", v).apply() }
    fun autoLaunchSingle(c: Context) = moved(c, "auto_launch_single", "auto_launch", true)
    fun setAutoLaunchSingle(c: Context, v: Boolean) { p(c).edit().putBoolean("auto_launch_single", v).apply() }

    /** MinimalSF's own long press entries: "menu_shortcuts", "menu_app_info", "menu_uninstall", "menu_keyword", "menu_hide". */
    val MENU_ENTRIES = listOf("menu_shortcuts" to "app shortcuts", "menu_app_info" to "app info",
        "menu_uninstall" to "uninstall", "menu_keyword" to "set keyword", "menu_hide" to "hide from search")
    fun menuShows(c: Context, id: String) = moved(c, "show_$id", id, true)
    fun setMenuShows(c: Context, id: String, v: Boolean) { p(c).edit().putBoolean("show_$id", v).apply() }

    // --- Wallpaper behind the home screen (on by default; settings → home screen turns it off) ---
    fun showWallpaper(c: Context) = p(c).getBoolean("show_wallpaper", true)
    fun setShowWallpaper(c: Context, v: Boolean) { p(c).edit().putBoolean("show_wallpaper", v).apply() }

    /** How dark the layer over the wallpaper is, in percent. Light wallpapers get at least LIGHT_MIN_DIM. */
    const val MIN_DIM = 30L
    const val LIGHT_MIN_DIM = 75L
    fun wallpaperDim(c: Context) = p(c).getLong("wallpaper_dim", 60L).coerceIn(MIN_DIM, 90L)
    fun setWallpaperDim(c: Context, v: Long) { p(c).edit().putLong("wallpaper_dim", v).apply() }

    /** Dim less in the empty middle of the home screen, keeping the full dim behind the text. */
    fun wallpaperGradient(c: Context) = p(c).getBoolean("wallpaper_gradient", true)
    fun setWallpaperGradient(c: Context, v: Boolean) { p(c).edit().putBoolean("wallpaper_gradient", v).apply() }

    fun showTodo(c: Context) = p(c).getBoolean("show_todo", true)
    fun setShowTodo(c: Context, v: Boolean) { p(c).edit().putBoolean("show_todo", v).apply() }

    fun showAllAppsButton(c: Context) = p(c).getBoolean("show_all_apps_button", true)
    fun setShowAllAppsButton(c: Context, v: Boolean) { p(c).edit().putBoolean("show_all_apps_button", v).apply() }

    fun showSettingsButton(c: Context) = p(c).getBoolean("show_settings_button", true)
    fun setShowSettingsButton(c: Context, v: Boolean) { p(c).edit().putBoolean("show_settings_button", v).apply() }

    // "both", "icon", "text"
    fun navStyle(c: Context): String = p(c).getString("nav_style", "both") ?: "both"
    fun setNavStyle(c: Context, v: String) { p(c).edit().putString("nav_style", v).apply() }

    fun autoKeyboard(c: Context) = p(c).getBoolean("auto_keyboard", true)
    fun setAutoKeyboard(c: Context, v: Boolean) { p(c).edit().putBoolean("auto_keyboard", v).apply() }

    // All apps view: a list, or a grid (the size is kept while the list is selected)
    const val MIN_GRID_COLUMNS = 2
    const val MAX_GRID_COLUMNS = 7

    fun allAppsGrid(c: Context) = p(c).getBoolean("all_apps_grid", false)
    fun setAllAppsGrid(c: Context, v: Boolean) { p(c).edit().putBoolean("all_apps_grid", v).apply() }

    // List only: a grid of names without icons doesn't read well, so the grid always shows icons
    fun showAppIcons(c: Context) = p(c).getBoolean("show_app_icons", true)
    fun setShowAppIcons(c: Context, v: Boolean) { p(c).edit().putBoolean("show_app_icons", v).apply() }

    /** A-Z jump strip on the right of all apps. Off by default to keep the list clean. */
    fun showAlphabetScrubber(c: Context) = p(c).getBoolean("show_alphabet_scrubber", false)
    fun setShowAlphabetScrubber(c: Context, v: Boolean) { p(c).edit().putBoolean("show_alphabet_scrubber", v).apply() }

    fun allAppsColumns(c: Context) = p(c).getInt("all_apps_grid_columns", 4)
    fun setAllAppsColumns(c: Context, v: Int) { p(c).edit().putInt("all_apps_grid_columns", v).apply() }

    fun floatingKeyboardLeft(c: Context) = p(c).getBoolean("floating_keyboard_left", false)
    fun setFloatingKeyboardLeft(c: Context, v: Boolean) { p(c).edit().putBoolean("floating_keyboard_left", v).apply() }

    // --- Gestures: each stores a GestureActions code ("" = none) ---
    enum class Gesture(val key: String, val title: String) {
        DOUBLE_TAP("double_tap_action", "double tap"),
        LONG_PRESS("long_press_action", "long press"),
        SWIPE_LEFT("swipe_left_action", "swipe left"),
        SWIPE_RIGHT("swipe_right_action", "swipe right"),
        SWIPE_UP("swipe_up_action", "swipe up"),
        SWIPE_DOWN("swipe_down_action", "swipe down"),
    }

    private fun defaultGesture(g: Gesture) = when (g) {
        Gesture.DOUBLE_TAP -> GestureActions.LOCK
        Gesture.SWIPE_DOWN -> GestureActions.NOTIFICATIONS
        else -> ""
    }

    fun gesture(c: Context, g: Gesture): String = p(c).getString(g.key, defaultGesture(g)) ?: ""
    fun setGesture(c: Context, g: Gesture, v: String) { p(c).edit().putString(g.key, v).apply() }

    // --- Shortcuts other apps pinned to us ("add to home screen", Activity Launcher): "pkg|id|label" ---
    private const val PINNED_KEY = "pinned_shortcuts"

    fun pinnedShortcuts(c: Context): List<String> =
        (p(c).getString(PINNED_KEY, "") ?: "").split('\n').filter { it.isNotBlank() }

    fun addPinnedShortcut(c: Context, entry: String) {
        val list = pinnedShortcuts(c).filterNot { it.substringBeforeLast('|') == entry.substringBeforeLast('|') } + entry
        p(c).edit().putString(PINNED_KEY, list.joinToString("\n")).apply()
    }

    fun removePinnedShortcut(c: Context, entry: String) {
        p(c).edit().putString(PINNED_KEY, pinnedShortcuts(c).filterNot { it == entry }.joinToString("\n")).apply()
        // Its keyword goes with it
        val parts = entry.split('|')
        if (parts.size >= 2) setKeyword(c, SearchShortcuts.key(parts[0], parts[1]), "")
    }

    /**
     * What auto-launches when apps and saved shortcuts both match: "same" (only when exactly one thing
     * matches, the default), "app" (a single matching app wins), "shortcut" (a single matching shortcut
     * wins) or "never" (shortcuts never auto-launch; a lone app still does).
     */
    fun shortcutAutoLaunch(c: Context): String = p(c).getString("shortcut_auto_launch", "same") ?: "same"
    fun setShortcutAutoLaunch(c: Context, v: String) { p(c).edit().putString("shortcut_auto_launch", v).apply() }

    fun homeTipShown(c: Context) = p(c).getBoolean("home_tip_shown", false)
    fun setHomeTipShown(c: Context) { p(c).edit().putBoolean("home_tip_shown", true).apply() }

    /** The contacts permission prompt for the "." search is only raised on its own once. */
    fun contactsPermAsked(c: Context) = p(c).getBoolean("contacts_perm_asked", false)
    fun setContactsPermAsked(c: Context) { p(c).edit().putBoolean("contacts_perm_asked", true).apply() }

    /** The call-log permission prompt for a lone "." is only raised on its own once. */
    fun callLogPermAsked(c: Context) = p(c).getBoolean("call_log_perm_asked", false)
    fun setCallLogPermAsked(c: Context) { p(c).edit().putBoolean("call_log_perm_asked", true).apply() }

    /** "?tr" language pair (language tags). Empty until the user picks one; see [QuickTranslate.pair]. */
    fun trLangA(c: Context) = p(c).getString("tr_lang_a", "") ?: ""
    fun trLangB(c: Context) = p(c).getString("tr_lang_b", "") ?: ""
    fun setTrLangs(c: Context, a: String, b: String) { p(c).edit().putString("tr_lang_a", a).putString("tr_lang_b", b).apply() }

    fun musicTipShown(c: Context) = p(c).getBoolean("music_tip_shown", false)
    fun setMusicTipShown(c: Context) { p(c).edit().putBoolean("music_tip_shown", true).apply() }

    // --- Custom keywords: package -> keyword ---
    // Parsed once and cached; search reads this on every keystroke.
    private const val KEYWORDS_KEY = "app_keywords"
    private var keywordsCache: Map<String, String>? = null

    fun getKeywords(c: Context): Map<String, String> {
        keywordsCache?.let { return it }
        val json = p(c).getString(KEYWORDS_KEY, "{}") ?: "{}"
        val map = mutableMapOf<String, String>()
        try {
            val obj = JSONObject(json)
            obj.keys().forEach { map[it] = obj.getString(it) }
        } catch (_: Exception) {}
        keywordsCache = map
        return map
    }

    fun setKeyword(c: Context, pkg: String, keyword: String) {
        val map = getKeywords(c).toMutableMap()
        val k = keyword.trim().lowercase()
        if (k.isEmpty()) map.remove(pkg) else map[pkg] = k
        keywordsCache = map
        p(c).edit().putString(KEYWORDS_KEY, JSONObject(map as Map<*, *>).toString()).apply()
    }

    /** Drops keywords whose app is gone, so an uninstalled app doesn't keep "owning" its keyword. */
    fun pruneKeywords(c: Context, isGone: (String) -> Boolean) {
        val map = getKeywords(c)
        val keep = map.filterKeys { !isGone(it) }
        if (keep.size == map.size) return
        keywordsCache = keep
        p(c).edit().putString(KEYWORDS_KEY, JSONObject(keep as Map<*, *>).toString()).apply()
    }

    /** Package that already owns [keyword], if any (ignoring [exceptPkg]). */
    fun keywordOwner(c: Context, keyword: String, exceptPkg: String): String? =
        getKeywords(c).entries.firstOrNull { it.value == keyword.trim().lowercase() && it.key != exceptPkg }?.key

    // --- Hidden apps: set of package names ---
    private const val HIDDEN_KEY = "hidden_apps"
    private var hiddenCache: Set<String>? = null

    fun getHiddenApps(c: Context): Set<String> {
        hiddenCache?.let { return it }
        // Copy: the set returned by getStringSet must not be modified or kept
        val set = HashSet(p(c).getStringSet(HIDDEN_KEY, emptySet()) ?: emptySet())
        hiddenCache = set
        return set
    }

    fun setAppHidden(c: Context, pkg: String, hidden: Boolean) {
        val set = HashSet(getHiddenApps(c))
        if (hidden) set.add(pkg) else set.remove(pkg)
        hiddenCache = set
        p(c).edit().putStringSet(HIDDEN_KEY, set).apply()
    }

    // --- Shortcuts hidden from search: "pkg|id|label" lines (the label is for the settings list) ---
    private const val HIDDEN_SHORTCUTS_KEY = "hidden_shortcuts"
    private var hiddenShortcutsRaw: String? = null
    private var hiddenShortcutsKeys: Set<String> = emptySet()

    fun hiddenShortcuts(c: Context): List<String> =
        (p(c).getString(HIDDEN_SHORTCUTS_KEY, "") ?: "").split('\n').filter { it.isNotBlank() }

    /** Search result keys ("shortcut:<pkg>|<id>") of the hidden shortcuts. */
    fun hiddenShortcutKeys(c: Context): Set<String> {
        val raw = p(c).getString(HIDDEN_SHORTCUTS_KEY, "") ?: ""
        if (raw != hiddenShortcutsRaw) {
            hiddenShortcutsRaw = raw
            hiddenShortcutsKeys = raw.split('\n').filter { it.isNotBlank() }
                .map { SearchShortcuts.PREFIX + it.substringBeforeLast('|') }.toHashSet()
        }
        return hiddenShortcutsKeys
    }

    fun hideShortcut(c: Context, pkg: String, id: String, label: String) {
        val entry = "$pkg|$id|$label"
        val list = hiddenShortcuts(c).filterNot { it.substringBeforeLast('|') == "$pkg|$id" } + entry
        p(c).edit().putString(HIDDEN_SHORTCUTS_KEY, list.joinToString("\n")).apply()
    }

    fun unhideShortcut(c: Context, entry: String) {
        p(c).edit().putString(HIDDEN_SHORTCUTS_KEY, hiddenShortcuts(c).filterNot { it == entry }.joinToString("\n")).apply()
    }

    // --- Font ---
    // "mono" (default), "clean", "system" (phone's font), "custom"
    fun fontStyle(c: Context): String = p(c).getString("font_style", "mono") ?: "mono"
    fun setFontStyle(c: Context, v: String) { p(c).edit().putString("font_style", v).apply() }

    fun fontBold(c: Context) = p(c).getBoolean("font_bold", false)
    fun setFontBold(c: Context, v: Boolean) { p(c).edit().putBoolean("font_bold", v).apply() }

    fun customFontPath(c: Context): String = p(c).getString("custom_font_path", "") ?: ""
    fun setCustomFontPath(c: Context, v: String) { p(c).edit().putString("custom_font_path", v).apply() }

    // Display name of the stored custom font ("JetBrains Mono", or "" for an imported file)
    fun customFontName(c: Context): String = p(c).getString("custom_font_name", "") ?: ""
    fun setCustomFontName(c: Context, v: String) { p(c).edit().putString("custom_font_name", v).apply() }

    fun showScreenTime(c: Context) = p(c).getBoolean("show_screen_time", false)
    fun setShowScreenTime(c: Context, v: Boolean) { p(c).edit().putBoolean("show_screen_time", v).apply() }

    // "small", "default", "large"
    fun fontSize(c: Context): String = p(c).getString("font_size", "default") ?: "default"
    fun setFontSize(c: Context, v: String) { p(c).edit().putString("font_size", v).apply() }

    // "small", "default", "large"
    fun clockSize(c: Context): String = p(c).getString("clock_size", "default") ?: "default"
    fun setClockSize(c: Context, v: String) { p(c).edit().putString("clock_size", v).apply() }

    // Search mode: true = match from beginning only, false = match anywhere
    fun searchFromStart(c: Context) = p(c).getBoolean("search_from_start", true)
    /** An app with a keyword is searched by the keyword alone, not its name. Off by default. */
    fun keywordReplacesName(c: Context) = p(c).getBoolean("keyword_replaces_name", false)
    fun setKeywordReplacesName(c: Context, on: Boolean) { p(c).edit().putBoolean("keyword_replaces_name", on).apply() }
    fun setSearchFromStart(c: Context, v: Boolean) { p(c).edit().putBoolean("search_from_start", v).apply() }

    /** Todo section starts collapsed so the home screen has more room. */
    fun todoCollapsed(c: Context) = p(c).getBoolean("todo_collapsed", true)
    fun setTodoCollapsed(c: Context, v: Boolean) { p(c).edit().putBoolean("todo_collapsed", v).apply() }
}
