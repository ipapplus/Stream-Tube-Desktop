package com.streamtube.app.util

import java.text.DecimalFormat
import java.util.Locale
import kotlin.math.abs

object Format {
    private val oneDecimal = DecimalFormat("0.#")

    fun compact(n: Long): String {
        if (n < 0) return ""
        val a = abs(n.toDouble())
        return when {
            a >= 1_000_000_000 -> oneDecimal.format(n / 1_000_000_000.0) + "B"
            a >= 1_000_000 -> oneDecimal.format(n / 1_000_000.0) + "M"
            a >= 10_000 -> (n / 1_000).toString() + "K"
            a >= 1_000 -> oneDecimal.format(n / 1_000.0) + "K"
            else -> n.toString()
        }
    }

    private val arabic: Boolean get() = Locale.getDefault().language == "ar"

    fun views(n: Long): String = when {
        n < 0 -> ""
        arabic && n == 1L -> "مشاهدة واحدة"
        arabic && n == 2L -> "مشاهدتان"
        arabic -> compact(n) + " مشاهدة"
        n == 1L -> "1 view"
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
        n == 1L -> "1 subscriber"
        else -> compact(n) + " subscribers"
    }

    fun duration(totalSec: Long): String {
        if (totalSec <= 0) return ""
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }

    fun position(ms: Long): String = duration((ms / 1000).coerceAtLeast(0)).ifEmpty { "0:00" }

    fun relative(epochMs: Long?, now: Long = System.currentTimeMillis()): String {
        if (epochMs == null || epochMs <= 0) return ""
        val diff = (now - epochMs) / 1000
        if (diff < 0) return if (arabic) "قادم" else "Upcoming"
        fun plural(v: Long, unit: String): String {
            if (!arabic) return if (v == 1L) "1 $unit ago" else "$v ${unit}s ago"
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
                v in 3..10 -> "قبل $v $few"
                else -> "قبل $v $many"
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
        return if (i == 0) "$n B" else DecimalFormat("0.0").format(v) + " " + units[i]
    }

    /** Joins the non-blank parts with a middle dot, as the meta line under a video title. */
    fun meta(vararg parts: String?): String = parts.filter { !it.isNullOrBlank() }.joinToString(" • ")
}

fun Format.speed(s: Float): String {
    val t = if (s == s.toInt().toFloat()) s.toInt().toString() else DecimalFormat("0.##").format(s)
    return "${t}x"
}
