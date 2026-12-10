package com.minimal.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import java.text.Normalizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** One contact with its primary phone number, as shown in a "." search. */
data class ContactInfo(
    val id: Long,
    val name: String,
    val number: String,
    /** Recent-call marker ('↙' '↗' '✕'); null for a contacts-search row. */
    val callMarker: String? = null,
    /** Recent-call time label (HH:mm / dün / dd.MM); null for a contacts-search row. */
    val callTimeLabel: String? = null,
    val missed: Boolean = false,
) {
    /** Lower-cased, accent-folded name (same length as [name], so match positions line up). */
    val folded: String = ContactsSearch.fold(name)
}

/**
 * Contacts search for the "." prefix in apps mode. Contacts are read once on a background thread
 * (only with READ_CONTACTS) and filtered in memory on every keystroke.
 */
object ContactsSearch {
    const val PREFIX = '.'
    private const val FRESH_MS = 15_000L
    private const val MAX_RESULTS = 50
    private val WHATSAPP_PACKAGES = arrayOf("com.whatsapp", "com.whatsapp.w4b")

    /** Called on the main thread when the contact list has been (re)loaded. */
    @Volatile var onChanged: (() -> Unit)? = null
    @Volatile private var cache: List<ContactInfo>? = null
    @Volatile private var loadedAt = 0L
    private val loading = AtomicBoolean(false)
    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "minimalsf-contacts").apply { isDaemon = true }
    }

    /**
     * Null when [raw] is not a contacts query. Otherwise the name part: the "." and any
     * whitespace after it are dropped (Samsung's keyboard adds a space after "."), so
     * ". name" and ".name" both give "name". A lone "." gives "".
     */
    fun queryOf(raw: String): String? {
        val t = raw.trimStart { it.isWhitespace() || it == '\u200B' }
        if (t.isEmpty() || t[0] != PREFIX) return null
        return t.substring(1).trimStart { it.isWhitespace() || it == '\u200B' }.trimEnd()
    }

    /** Case, Turkish dotted/dotless i and accents folded away. Keeps the length, one char per char. */
    fun fold(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(foldChar(c))
        return sb.toString()
    }

    private fun foldChar(c: Char): Char {
        if (c == '\u0131' || c == 'I' || c == '\u0130') return 'i' // ı I İ
        val l = c.lowercaseChar()
        if (l.code < 0x80) return l
        val d = Normalizer.normalize(l.toString(), Normalizer.Form.NFD)
        return if (d.isNotEmpty()) d[0] else l
    }

    fun hasPermission(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /** What is loaded so far, or null before the first load finishes. */
    fun cached(): List<ContactInfo>? = cache

    fun invalidate() {
        cache = null
        loadedAt = 0L
    }

    /** Reload in the background unless the list is recent. Calls [onChanged] when done. */
    fun refresh(ctx: Context) {
        if (cache != null && System.currentTimeMillis() - loadedAt < FRESH_MS) return
        if (!loading.compareAndSet(false, true)) return
        val app = ctx.applicationContext
        executor.execute {
            val list = try { loadBlocking(app) } catch (_: Exception) { emptyList() }
            cache = list
            loadedAt = System.currentTimeMillis()
            loading.set(false)
            main.post { onChanged?.invoke() }
        }
    }

    private fun loadBlocking(ctx: Context): List<ContactInfo> {
        if (!hasPermission(ctx)) return emptyList()
        val phone = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.IS_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY
        )
        val best = LinkedHashMap<Long, ContactInfo>()
        val score = HashMap<Long, Int>()
        try {
            ctx.contentResolver.query(phone, projection, null, null, null)?.use { c ->
                val iId = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val iName = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val iNum = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val iPrimary = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.IS_PRIMARY)
                val iSuper = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY)
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val name = c.getString(iName)?.trim().orEmpty()
                    val number = c.getString(iNum)?.trim().orEmpty()
                    if (name.isEmpty() || number.isEmpty()) continue
                    // The primary number wins; otherwise the first one listed
                    val s = if (c.getInt(iSuper) != 0) 2 else if (c.getInt(iPrimary) != 0) 1 else 0
                    val prev = score[id]
                    if (prev == null || s > prev) {
                        score[id] = s
                        best[id] = ContactInfo(id, name, number)
                    }
                }
            }
        } catch (_: Exception) {
            // Permission revoked mid-query or provider unavailable: show nothing rather than crash
        }
        return best.values.toList()
    }

    /** Names that start with the query first, then word starts, then anywhere. */
    fun search(all: List<ContactInfo>, rawQuery: String): List<ContactInfo> {
        val q = fold(rawQuery).trim()
        if (q.isEmpty()) return emptyList()
        val tokens = q.split(' ').filter { it.isNotEmpty() }
        return all.mapNotNull { c -> rank(c.folded, q, tokens)?.let { c to it } }
            .sortedWith(compareBy({ it.second }, { it.first.folded }))
            .take(MAX_RESULTS)
            .map { it.first }
    }

    private fun rank(name: String, q: String, tokens: List<String>): Int? = when {
        name.startsWith(q) -> 0
        name.contains(" $q") -> 1
        name.contains(q) -> 2
        tokens.size > 1 && tokens.all { name.contains(it) } -> 3
        else -> null
    }

    /**
     * Digits for wa.me / whatsapp://, in international form without "+": "+90…" and "0090…" lose
     * their prefix, Turkish "05XX…" becomes "905XX…", a bare "5XXXXXXXXX" gets "90". Null when
     * there is no usable number.
     */
    fun whatsappDigits(raw: String): String? {
        val t = raw.trim()
        var d = t.filter { it in '0'..'9' }
        if (d.isEmpty()) return null
        d = when {
            t.startsWith("+") -> d
            d.startsWith("00") -> d.drop(2)
            d.startsWith("0") -> "90" + d.drop(1)
            d.length == 10 && d.startsWith("5") -> "90$d"
            else -> d
        }
        return d.takeIf { it.length in 8..15 }
    }

    /** The installed WhatsApp (or WhatsApp Business) package, or null. */
    fun whatsappPackage(ctx: Context): String? {
        for (p in WHATSAPP_PACKAGES) {
            try {
                ctx.packageManager.getPackageInfo(p, 0)
                return p
            } catch (_: PackageManager.NameNotFoundException) {
            } catch (_: Exception) {
            }
        }
        return null
    }
}
