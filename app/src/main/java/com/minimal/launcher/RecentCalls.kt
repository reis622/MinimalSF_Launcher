package com.minimal.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.telephony.PhoneNumberUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The last 15 calls, shown for a lone "." in apps mode. Loaded on a background thread.
 * [refresh] always reloads, so showing the lone "." again picks up new calls.
 */
object RecentCalls {
    private const val LIMIT = 15
    private val NEGATIVE_PLACEHOLDER = Regex("^-\\d+$")

    @Volatile var onChanged: (() -> Unit)? = null
    @Volatile private var cache: List<ContactInfo>? = null
    private val loading = AtomicBoolean(false)
    private val pending = AtomicBoolean(false)
    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "minimalsf-calllog").apply { isDaemon = true }
    }

    fun hasPermission(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    fun cached(): List<ContactInfo>? = cache

    fun invalidate() {
        cache = null
    }

    private const val RETRY_DELAY_MS = 700L
    private val waiters = ArrayList<(List<ContactInfo>) -> Unit>()

    /** Reload the latest calls in the background. Coalesces overlapping requests. */
    fun refresh(ctx: Context) = refresh(ctx, null, retried = false)

    /**
     * Reload the latest calls in the background. [done] is posted on the main thread with the loaded
     * list once this request (or the one it was merged into) has finished. If the load fails, it is
     * retried once after a short delay.
     */
    fun refresh(ctx: Context, done: ((List<ContactInfo>) -> Unit)?) = refresh(ctx, done, retried = false)

    private fun refresh(ctx: Context, done: ((List<ContactInfo>) -> Unit)?, retried: Boolean) {
        if (done != null) synchronized(waiters) { waiters += done }
        if (!loading.compareAndSet(false, true)) {
            pending.set(true)
            return
        }
        val app = ctx.applicationContext
        executor.execute {
            var failed = false
            val list = try { loadBlocking(app) } catch (_: Exception) { failed = true; emptyList() }
            if (failed && !retried) {
                loading.set(false)
                main.postDelayed({ refresh(app, null, retried = true) }, RETRY_DELAY_MS)
                return@execute
            }
            cache = list
            loading.set(false)
            val notify = synchronized(waiters) { waiters.toList().also { waiters.clear() } }
            main.post {
                onChanged?.invoke()
                notify.forEach { it(list) }
            }
            if (pending.compareAndSet(true, false)) refresh(app, null, retried = false)
        }
    }

    private fun loadBlocking(ctx: Context): List<ContactInfo> {
        if (!hasPermission(ctx)) return emptyList()
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.NUMBER_PRESENTATION
        )
        val out = ArrayList<ContactInfo>(LIMIT)
        val canLookupContacts = ContactsSearch.hasPermission(ctx)
        try {
            val cursor = ctx.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )
            if (cursor == null) throw IllegalStateException("call log unavailable")
            cursor.use { c ->
                val iId = c.getColumnIndex(CallLog.Calls._ID)
                val iNum = c.getColumnIndex(CallLog.Calls.NUMBER)
                val iName = c.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val iType = c.getColumnIndex(CallLog.Calls.TYPE)
                val iDate = c.getColumnIndex(CallLog.Calls.DATE)
                val iPres = c.getColumnIndex(CallLog.Calls.NUMBER_PRESENTATION)
                // Keep walking the newest-first cursor until 15 usable numbers are collected.
                while (c.moveToNext() && out.size < LIMIT) {
                    val id = if (iId >= 0) c.getLong(iId) else out.size.toLong()
                    val number = if (iNum >= 0) c.getString(iNum)?.trim().orEmpty() else ""
                    val presentation = if (iPres >= 0) c.getInt(iPres) else CallLog.Calls.PRESENTATION_ALLOWED
                    if (!isUsableNumber(number, presentation)) continue
                    val cached = if (iName >= 0) c.getString(iName)?.trim().orEmpty() else ""
                    val type = if (iType >= 0) c.getInt(iType) else CallLog.Calls.INCOMING_TYPE
                    val date = if (iDate >= 0) c.getLong(iDate) else 0L
                    val lookedUp = if (cached.isEmpty() && canLookupContacts && number.isNotEmpty())
                        lookupContactName(ctx, number) else ""
                    val label = when {
                        cached.isNotEmpty() -> cached
                        lookedUp.isNotEmpty() -> lookedUp
                        number.isNotEmpty() -> formatNumber(number)
                        else -> "—"
                    }
                    val missed = isMissed(type)
                    out += ContactInfo(
                        id = id,
                        name = label,
                        number = number,
                        callMarker = markerFor(type),
                        callTimeLabel = timeLabel(date),
                        missed = missed
                    )
                }
            }
        } catch (e: Exception) {
            // Permission revoked mid-query: keep what was read. Provider unavailable: report it so it is retried.
            if (e !is SecurityException) throw e
        }
        return out
    }

    /**
     * Skip private / unknown / payphone / restricted rows, blank numbers, and negative
     * placeholders such as "-1", "-2", "-3".
     */
    private fun isUsableNumber(number: String, presentation: Int): Boolean {
        if (presentation != CallLog.Calls.PRESENTATION_ALLOWED) return false
        if (number.isBlank()) return false
        if (number.matches(NEGATIVE_PLACEHOLDER)) return false
        return true
    }

    private fun lookupContactName(ctx: Context, number: String): String {
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            ctx.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.trim().orEmpty() else ""
            }.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun formatNumber(number: String): String {
        return try {
            PhoneNumberUtils.formatNumber(number, Locale.getDefault().country) ?: number
        } catch (_: Exception) {
            number
        }
    }

    private fun isMissed(type: Int): Boolean = type == CallLog.Calls.MISSED_TYPE

    private fun isRejected(type: Int): Boolean =
        type == CallLog.Calls.REJECTED_TYPE || type == CallLog.Calls.BLOCKED_TYPE

    /** Tokens read by ContactAdapter: in, out, missed, rejected. */
    private fun markerFor(type: Int): String = when {
        isRejected(type) -> "rejected"
        isMissed(type) -> "missed"
        type == CallLog.Calls.OUTGOING_TYPE -> "out"
        else -> "in" // incoming, voicemail, answered externally
    }

    /** HH:mm today, "dün" yesterday, otherwise dd.MM (e.g. 08.12). */
    private fun timeLabel(dateMs: Long): String {
        if (dateMs <= 0L) return ""
        val call = Calendar.getInstance().apply { timeInMillis = dateMs }
        val today = Calendar.getInstance()
        if (sameDay(call, today)) {
            return SimpleDateFormat("HH:mm", Locale.getDefault()).format(call.time)
        }
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (sameDay(call, yesterday)) return "dün"
        return SimpleDateFormat("dd.MM", Locale.getDefault()).format(call.time)
    }

    private fun sameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}
