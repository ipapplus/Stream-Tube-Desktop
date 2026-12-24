package com.streamtube.app.util

import android.app.LocaleManager
import android.content.Context
import android.content.res.Resources
import android.icu.text.CompactDecimalFormat
import android.os.Build
import com.streamtube.app.R
import com.streamtube.app.data.innertube.J
import java.text.DateFormat
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

object Format {
    @Volatile
    var deviceLocale: Locale = Locale.getDefault()
        private set

    fun init(context: Context) {
        deviceLocale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.systemLocales?.get(0)
                ?: Resources.getSystem().configuration.locales[0]
                ?: Locale.getDefault()
        } else {
            Resources.getSystem().configuration.locales[0] ?: Locale.getDefault()
        }
    }

    private fun decimal(pattern: String) = DecimalFormat(pattern, DecimalFormatSymbols(deviceLocale))

    fun number(n: Long): String = NumberFormat.getIntegerInstance(deviceLocale).format(n)
    fun number(n: Int): String = number(n.toLong())

    fun date(epochMs: Long): String =
        DateFormat.getDateInstance(DateFormat.MEDIUM, deviceLocale).format(Date(epochMs))

    /** Rewrites digits in already-translated UI text to the device's digit set. */
    fun deviceDigits(text: String): String {
        val zero = DecimalFormatSymbols(deviceLocale).zeroDigit
        if (zero == '0') return text.map { if (it in '٠'..'٩') '0' + (it - '٠') else it }.joinToString("")
        return text.map { if (it in '0'..'9') zero + (it - '0') else it }.joinToString("")
    }

    private val compactFormats = ThreadLocal<Pair<Locale, CompactDecimalFormat>>()

    /**
     * Words and suffixes follow the app language ([res]); the digits follow the
     * device locale, so the app locale is combined with the device numbering system.
     */
    private fun appLocaleWithDeviceDigits(res: Resources): Locale {
        val appLocale = res.configuration.locales[0]
        val numbering = when (DecimalFormatSymbols(deviceLocale).zeroDigit) {
            '0' -> "latn"
            '٠' -> "arab"
            '۰' -> "arabext"
            else -> return appLocale
        }
        return runCatching {
            Locale.Builder().setLocale(appLocale).setExtension('u', "nu-$numbering").build()
        }.getOrDefault(appLocale)
    }

    fun compact(res: Resources, n: Long): String {
        if (n < 0) return ""
        if (n < 1000) return number(n)
        val locale = appLocaleWithDeviceDigits(res)
        val formatter = compactFormats.get()?.takeIf { it.first == locale }?.second
            ?: CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT).also {
                compactFormats.set(locale to it)
            }
        return formatter.format(n)
    }

    private fun compactQuantity(res: Resources, plural: Int, abbreviated: Int, n: Long): String = when {
        n < 0 -> ""
        n < 1000 -> quantity(res, plural, n, number(n))
        // A rounded magnitude has its own grammar; 1001 isn't displayed as «1001 просмотр».
        else -> res.getString(abbreviated, compact(res, n))
    }

    private fun quantity(res: Resources, id: Int, n: Long, text: String): String {
        // Android takes an Int. For larger Long counts this preserves EN/RU endings, not every CLDR rule.
        val q = if (n <= Int.MAX_VALUE) n.toInt() else (100 + n % 100).toInt()
        return res.getQuantityString(id, q, text)
    }

    fun views(res: Resources, n: Long) = compactQuantity(res, R.plurals.meta_views, R.string.meta_views_compact, n)
    fun watching(res: Resources, n: Long) = if (n < 0) "" else res.getString(R.string.meta_watching, compact(res, n))
    fun subscribers(res: Resources, n: Long) = compactQuantity(res, R.plurals.meta_subscribers, R.string.meta_subscribers_compact, n)
    fun videos(res: Resources, n: Long) = if (n < 0) "" else quantity(res, R.plurals.meta_videos, n, number(n))

    fun duration(totalSec: Long): String {
        if (totalSec <= 0) return ""
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format(deviceLocale, "%d:%02d:%02d", h, m, s)
        else String.format(deviceLocale, "%d:%02d", m, s)
    }

    fun position(ms: Long): String = duration((ms / 1000).coerceAtLeast(0)).ifEmpty { String.format(deviceLocale, "%d:%02d", 0, 0) }

    fun uploadTime(res: Resources, epochMs: Long?, fallback: String?, now: Long = System.currentTimeMillis()): String? {
        val timestamp = epochMs?.takeIf { it > 0 }
        val age = J.relativeAge(fallback)
        // Items may derive the timestamp from the same label. Keep its precision while current,
        // but do not freeze a cached "12 days ago" label when that video is now months old.
        if (age != null && (timestamp == null || (timestamp <= now && (now - timestamp) / age.unit.millis == age.count))) {
            val id = when (age.unit) {
                J.AgeUnit.SECOND -> R.plurals.meta_second
                J.AgeUnit.MINUTE -> R.plurals.meta_minute
                J.AgeUnit.HOUR -> R.plurals.meta_hour
                J.AgeUnit.DAY -> R.plurals.meta_day
                J.AgeUnit.WEEK -> R.plurals.meta_week
                J.AgeUnit.MONTH -> R.plurals.meta_month
                J.AgeUnit.YEAR -> R.plurals.meta_year
            }
            return quantity(res, id, age.count, number(age.count))
        }
        if (timestamp == null) return fallback
        if (timestamp > now) return res.getString(R.string.meta_upcoming)
        val diff = (now - timestamp) / 1000
        val (n, id) = when {
            diff < 60 -> return res.getString(R.string.meta_now)
            diff < 3600 -> diff / 60 to R.plurals.meta_minute
            diff < 86_400 -> diff / 3600 to R.plurals.meta_hour
            diff < 7 * 86_400 -> diff / 86_400 to R.plurals.meta_day
            diff < 30 * 86_400 -> diff / (7 * 86_400) to R.plurals.meta_week
            diff < 365 * 86_400 -> diff / (30 * 86_400) to R.plurals.meta_month
            else -> diff / (365 * 86_400) to R.plurals.meta_year
        }
        return quantity(res, id, n, number(n))
    }

    fun bytes(n: Long): String {
        if (n <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        var v = n.toDouble()
        var i = 0
        while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
        return if (i == 0) "${number(n)} B" else decimal("0.0").format(v) + " " + units[i]
    }

    /** Joins the non-blank parts with a middle dot, as the meta line under a video title. */
    fun meta(vararg parts: String?): String = parts.filter { !it.isNullOrBlank() }.joinToString(" • ")
}

fun Format.speed(s: Float): String {
    val t = if (s == s.toInt().toFloat()) Format.number(s.toInt()) else DecimalFormat("0.##", DecimalFormatSymbols(Format.deviceLocale)).format(s)
    return "${t}x"
}
