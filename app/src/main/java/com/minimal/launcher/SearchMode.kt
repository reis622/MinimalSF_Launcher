package com.minimal.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** The three search-bar modes, chosen by the icons at the right of the slot. */
enum class SearchMode { APPS, WEB, GEMINI }

/**
 * Opens a typed (or handwritten) query in Samsung Internet or Gemini.
 * Existing app search / auto-launch is unchanged and only used in [SearchMode.APPS].
 */
object SearchActions {
    const val SAMSUNG_INTERNET = "com.sec.android.app.sbrowser"
    const val GEMINI_APP = "com.google.android.apps.bard"
    const val GOOGLE_APP = "com.google.android.googlequicksearchbox"

    private val SCHEME_URL = Regex("^https?://\\S+$", RegexOption.IGNORE_CASE)
    // name.tld[:port][/path?query#frag]: letters-only TLD of 2+ chars, no spaces ("3.5", "a.b c" don't match)
    private val DOMAIN_URL = Regex(
        "^(?:[\\p{L}\\p{N}](?:[\\p{L}\\p{N}-]*[\\p{L}\\p{N}])?\\.)+\\p{L}{2,}(?::\\d+)?(?:[/?#]\\S*)?$"
    )

    /** The address to open directly when [q] is a URL (https:// is added if missing), else null. */
    fun asUrl(q: String): String? = when {
        SCHEME_URL.matches(q) -> q
        DOMAIN_URL.matches(q) -> "https://$q"
        else -> null
    }

    fun openWeb(c: Context, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return false
        val url = asUrl(q)
        val uri = Uri.parse(url ?: ("https://www.google.com/search?q=" + Uri.encode(q)))
        val view = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            c.startActivity(Intent(view).setPackage(SAMSUNG_INTERNET))
            DebugLog.add("web", "opened Samsung Internet q='$q'")
            return true
        } catch (_: Exception) {
            try {
                c.startActivity(view)
                DebugLog.add("web", "opened default browser q='$q'")
                return true
            } catch (_: Exception) {
                Toast.makeText(c, c.getString(R.string.can_t_open, "web"), Toast.LENGTH_SHORT).show()
                DebugLog.add("web", "failed to open q='$q'")
                return false
            }
        }
    }

    /**
     * Web mode with an empty field: open the phone's default browser app itself (no page). Falls back to
     * Samsung Internet, then to a blank google page.
     */
    fun openBrowserApp(c: Context): Boolean {
        val tries = listOf(
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER),
            c.packageManager.getLaunchIntentForPackage(SAMSUNG_INTERNET),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
        )
        for (i in tries) {
            if (i == null) continue
            try {
                c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                DebugLog.add("web", "opened browser app (empty field)")
                return true
            } catch (_: Exception) {}
        }
        Toast.makeText(c, c.getString(R.string.can_t_open, "web"), Toast.LENGTH_SHORT).show()
        DebugLog.add("web", "failed to open browser app (empty field)")
        return false
    }

    /**
     * Open Gemini (or the Google app) to a new chat WITHOUT putting the query in the intent.
     * Passing EXTRA_TEXT / a ?q= URL makes Gemini show the "shared from another app" consent
     * dialog. A non-empty query is armed for the accessibility service, which types it with
     * ACTION_SET_TEXT and then presses a verified send once. An empty query only opens the
     * app: nothing is typed and send is not pressed.
     */
    fun openGemini(c: Context, query: String): Boolean {
        val q = query.trim()
        if (q.isNotEmpty()) GeminiAutoSend.arm(c, q)
        if (launchGemini(c)) {
            DebugLog.add("gemini", "launched arm=${q.isNotEmpty()} q='$q'")
            return true
        }
        if (q.isNotEmpty()) GeminiAutoSend.clear(c)
        Toast.makeText(c, c.getString(R.string.can_t_open, "gemini"), Toast.LENGTH_SHORT).show()
        return false
    }

    private fun launchGemini(c: Context): Boolean {
        val pm = c.packageManager
        val tries = mutableListOf<Intent>()
        pm.getLaunchIntentForPackage(GEMINI_APP)?.let { tries += it }
        tries += Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(GEMINI_APP)
        tries += Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app")).setPackage(GEMINI_APP)
        pm.getLaunchIntentForPackage(GOOGLE_APP)?.let { tries += it }
        tries += Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(GOOGLE_APP)
        tries += Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app"))
        for (base in tries) {
            try {
                val pkg = base.`package` ?: "(default)"
                c.startActivity(base.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                DebugLog.add("gemini", "launched (no query in intent) via $pkg action=${base.action}")
                return true
            } catch (_: ActivityNotFoundException) {
                DebugLog.add("gemini", "not found ${base.`package`} ${base.action}")
            } catch (e: Exception) {
                DebugLog.add("gemini", "launch error ${base.`package`}: ${e.javaClass.simpleName}")
            }
        }
        return false
    }
}
