package com.streamtube.app.util

import android.app.LocaleManager
import android.content.Context
import android.content.res.Resources
import android.os.Build
import java.text.DateFormat
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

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

    fun compact(n: Long): String {
        if (n < 0) return ""
        val a = abs(n.toDouble())
        return when {
            a >= 1_000_000_000 -> decimal("0.#").format(n / 1_000_000_000.0) + "B"
            a >= 1_000_000 -> decimal("0.#").format(n / 1_000_000.0) + "M"
            a >= 10_000 -> number(n / 1_000) + "K"
            a >= 1_000 -> decimal("0.#").format(n / 1_000.0) + "K"
            else -> number(n)
        }
    }

    private val arabic: Boolean get() = Locale.getDefault().language == "ar"

    fun views(n: Long): String = when {
        n < 0 -> ""
        arabic && n == 1L -> "مشاهدة واحدة"
        arabic && n == 2L -> "مشاهدتان"
        arabic -> compact(n) + " مشاهدة"
        n == 1L -> "${number(1)} view"
        else -> compact(n) + " views"
    }

    fun watching(n: Long): String = when {
        n < 0 -> ""
        arabic -> compact(n) + " يشاهد الآن"
        else -> compact(n) + " watching"
    }

    fun subscribers(n: Long): String = when {
        n < 0 -> ""
        arabic && n == 1L -> "مشترك واحد"
        arabic && n == 2L -> "مشتركان"
        arabic -> compact(n) + " مشترك"
        n == 1L -> "${number(1)} subscriber"
        else -> compact(n) + " subscribers"
    }

    fun duration(totalSec: Long): String {
        if (totalSec <= 0) return ""
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format(deviceLocale, "%d:%02d:%02d", h, m, s)
        else String.format(deviceLocale, "%d:%02d", m, s)
    }

    fun position(ms: Long): String = duration((ms / 1000).coerceAtLeast(0)).ifEmpty { String.format(deviceLocale, "%d:%02d", 0, 0) }

    fun relative(epochMs: Long?, now: Long = System.currentTimeMillis()): String {
        if (epochMs == null || epochMs <= 0) return ""
        val diff = (now - epochMs) / 1000
        if (diff < 0) return if (arabic) "قادم" else "Upcoming"
        fun plural(v: Long, unit: String): String {
            if (!arabic) return if (v == 1L) "${number(1)} $unit ago" else "${number(v)} ${unit}s ago"
            val (one, two, few, many) = when (unit) {
                "minute" -> listOf("دقيقة", "دقيقتين", "دقائق", "دقيقة")
                "hour" -> listOf("ساعة", "ساعتين", "ساعات", "ساعة")
                "day" -> listOf("يوم", "يومين", "أيام", "يومًا")
                "week" -> listOf("أسبوع", "أسبوعين", "أسابيع", "أسبوعًا")
                "month" -> listOf("شهر", "شهرين", "أشهر", "شهرًا")
                else -> listOf("سنة", "سنتين", "سنوات", "سنة")
            }
            return when {
                v == 1L -> "قبل $one"
                v == 2L -> "قبل $two"
                v in 3..10 -> "قبل ${number(v)} $few"
                else -> "قبل ${number(v)} $many"
            }
        }
        return when {
            diff < 60 -> if (arabic) "الآن" else "Just now"
            diff < 3600 -> plural(diff / 60, "minute")
            diff < 86_400 -> plural(diff / 3600, "hour")
            diff < 7 * 86_400 -> plural(diff / 86_400, "day")
            diff < 30 * 86_400 -> plural(diff / (7 * 86_400), "week")
            diff < 365 * 86_400 -> plural(diff / (30 * 86_400), "month")
            else -> plural(diff / (365 * 86_400), "year")
        }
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
