package com.minimal.launcher

import android.app.ActivityManager
import android.content.Context
import android.net.TrafficStats
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.text.format.Formatter
import java.util.Locale

/** The "?sys" list: phone, processor, storage, ram, android + uptime, live network speed. Reads only; no permissions. */
object SysInfo {

    // Samsung model prefix (Build.MODEL without the region letter, "SM-S938B" -> "SM-S938") -> market name
    private val SAMSUNG = listOf(
        "SM-S938" to "Galaxy S25 Ultra", "SM-S937" to "Galaxy S25 Edge", "SM-S936" to "Galaxy S25+", "SM-S931" to "Galaxy S25",
        "SM-S731" to "Galaxy S25 FE",
        "SM-S928" to "Galaxy S24 Ultra", "SM-S926" to "Galaxy S24+", "SM-S921" to "Galaxy S24", "SM-S721" to "Galaxy S24 FE",
        "SM-S918" to "Galaxy S23 Ultra", "SM-S916" to "Galaxy S23+", "SM-S911" to "Galaxy S23", "SM-S711" to "Galaxy S23 FE",
        "SM-S908" to "Galaxy S22 Ultra", "SM-S906" to "Galaxy S22+", "SM-S901" to "Galaxy S22",
        "SM-F966" to "Galaxy Z Fold7", "SM-F766" to "Galaxy Z Flip7", "SM-F956" to "Galaxy Z Fold6", "SM-F741" to "Galaxy Z Flip6",
        "SM-F946" to "Galaxy Z Fold5", "SM-F731" to "Galaxy Z Flip5"
    )

    private val SOC = mapOf(
        "SM8750" to "snapdragon 8 elite", "SM8650" to "snapdragon 8 gen 3", "SM8550" to "snapdragon 8 gen 2",
        "SM8475" to "snapdragon 8+ gen 1", "SM8450" to "snapdragon 8 gen 1", "SM8350" to "snapdragon 888",
        "SM8250" to "snapdragon 865", "SM8150" to "snapdragon 855",
        "S5E9945" to "exynos 2400", "S5E9925" to "exynos 2200", "S5E9955" to "exynos 2500"
    )

    fun model(): String {
        if (Build.MANUFACTURER.equals("samsung", ignoreCase = true)) {
            val m = Build.MODEL.uppercase(Locale.ROOT)
            SAMSUNG.firstOrNull { m.startsWith(it.first) }?.let { return it.second.lowercase(Locale.ROOT) }
        }
        return Build.MODEL.lowercase(Locale.ROOT)
    }

    fun processor(): String {
        if (Build.VERSION.SDK_INT >= 31) {
            val soc = Build.SOC_MODEL
            if (soc.isNotBlank() && !soc.equals("unknown", ignoreCase = true)) {
                SOC[soc.uppercase(Locale.ROOT)]?.let { return it }
                val maker = Build.SOC_MANUFACTURER
                return (if (maker.isBlank() || maker.equals("unknown", ignoreCase = true)) soc else "$maker $soc").lowercase(Locale.ROOT)
            }
        }
        return Build.HARDWARE.lowercase(Locale.ROOT)
    }

    private fun size(c: Context, bytes: Long) = Formatter.formatFileSize(c, bytes).lowercase(Locale.ROOT)

    /** The number of [size] without its unit ("80,65 gb" -> "80,65"), for "depolama 80,65 / 234 gb". */
    private fun amount(c: Context, bytes: Long): String {
        val s = size(c, bytes).trim()
        val i = s.indexOfLast { it.isWhitespace() }
        return if (i > 0) s.substring(0, i).trim() else s
    }

    /** 3g 4s 12dk (gün, saat, dakika); leading zero units are left out. */
    fun uptime(ms: Long): String {
        val min = ms / 60000
        val d = min / (60 * 24)
        val h = (min / 60) % 24
        val m = min % 60
        return when {
            d > 0 -> "${d}g ${h}s ${m}dk"
            h > 0 -> "${h}s ${m}dk"
            else -> "${m}dk"
        }
    }

    private fun speed(bytesPerSec: Double): String = when {
        bytesPerSec < 1000 -> String.format(Locale.ROOT, "%.0f b/s", bytesPerSec)
        bytesPerSec < 1_000_000 -> String.format(Locale.ROOT, "%.0f kb/s", bytesPerSec / 1000)
        else -> String.format(Locale.ROOT, "%.1f mb/s", bytesPerSec / 1_000_000)
    }

    /** Download / upload speed from the change in the phone's total byte counters. No network access of its own. */
    class Meter {
        private var rx = 0L
        private var tx = 0L
        private var at = 0L
        init { reset() }

        fun reset() {
            rx = TrafficStats.getTotalRxBytes(); tx = TrafficStats.getTotalTxBytes(); at = SystemClock.elapsedRealtime()
        }

        fun read(): String {
            val nrx = TrafficStats.getTotalRxBytes()
            val ntx = TrafficStats.getTotalTxBytes()
            val now = SystemClock.elapsedRealtime()
            if (nrx == TrafficStats.UNSUPPORTED.toLong() || ntx == TrafficStats.UNSUPPORTED.toLong()) return "—"
            val dt = (now - at).coerceAtLeast(1) / 1000.0
            val down = ((nrx - rx).coerceAtLeast(0)) / dt
            val up = ((ntx - tx).coerceAtLeast(0)) / dt
            rx = nrx; tx = ntx; at = now
            return "↓ ${speed(down)} · ↑ ${speed(up)}"
        }
    }

    /**
     * The list, in order: phone, storage, ram, android + uptime, speed ([speedText] from a [Meter]).
     * All rows are [QuickRow.Line.compact]: drawn like a "?tr" result (small main line + small dim hint, tighter rows).
     */
    fun rows(c: Context, speedText: String): List<QuickRow> {
        val rows = ArrayList<QuickRow>()
        rows += QuickRow.Line(model(), "${processor()} · ${Runtime.getRuntime().availableProcessors()} çekirdek", compact = true)

        try {
            val fs = StatFs(Environment.getDataDirectory().path)
            val total = fs.totalBytes
            val free = fs.availableBytes
            rows += QuickRow.Line("depolama ${amount(c, total - free)} / ${size(c, total)}", "${size(c, free)} boş", compact = true)
        } catch (_: Exception) {}

        try {
            val mi = ActivityManager.MemoryInfo()
            (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
            rows += QuickRow.Line("ram ${amount(c, mi.totalMem - mi.availMem)} / ${size(c, mi.totalMem)}", "${size(c, mi.availMem)} boş", compact = true)
        } catch (_: Exception) {}

        rows += QuickRow.Line("android ${Build.VERSION.RELEASE}", "açık ${uptime(SystemClock.elapsedRealtime())}", compact = true)
        rows += QuickRow.Line(speedText, "anlık hız", compact = true)
        return rows
    }
}
