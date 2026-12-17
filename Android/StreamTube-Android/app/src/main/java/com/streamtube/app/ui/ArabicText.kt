package com.streamtube.app.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.streamtube.app.util.Format
import java.util.Locale

/**
 * Arabic for the strings that still live in code instead of string resources.
 * When the app language is Arabic, [tr] swaps known English UI text for Arabic;
 * anything unknown (video titles, channel names, user text) passes through as is.
 */
fun tr(text: String): String {
    if (Locale.getDefault().language != "ar") return text
    ARABIC[text]?.let { return Format.deviceDigits(it) }
    for ((pattern, replacement) in ARABIC_PATTERNS) {
        if (pattern.matches(text)) return Format.deviceDigits(pattern.replace(text, replacement))
    }
    return text
}

private val ARABIC_PATTERNS: List<Pair<Regex, String>> = listOf(
    Regex("""^Saved to (.+)$""") to "تم الحفظ في $1",
    Regex("""^Signed in as (.+)$""") to "تم تسجيل الدخول باسم $1",
    Regex("""^Unsubscribed from (.+)$""") to "أُلغي الاشتراك في $1",
    Regex("""^(.+) is blocked\. Unblock it in Settings › Feed & content\.$""") to "$1 محظورة. ألغِ الحظر من الإعدادات › المقاطع والمحتوى.",
    Regex("""^(.+) copied$""") to "تم نسخ $1",
    Regex("""^Created "(.+)"$""") to "أُنشئت \"$1\"",
    Regex("""^Skipped (.+)$""") to "تم تخطي $1",
    Regex("""^(\d+) channels? couldn't be refreshed$""") to "تعذّر تحديث $1 قناة",
    Regex("""^Version (.+)$""") to "الإصدار $1",
    Regex("""^(.+) ago$""") to "قبل $1",
    Regex("""^You have the latest version \((.+)\)$""") to "عندك أحدث إصدار ($1)",
    Regex("""^Version (.+) is available$""") to "الإصدار $1 متوفر",
    Regex("""^Version (.+) ready to install$""") to "الإصدار $1 جاهز للتثبيت",
    Regex("""^Downloading… (.+)%$""") to "جارٍ التنزيل… $1%",
    Regex("""^Stream Tube (.+) is available\.$""") to "إصدار Stream Tube $1 متوفر.",
    Regex("""^GitHub returned HTTP (.+)$""") to "GitHub رجع خطأ HTTP $1",
    Regex("""^Download failed \(HTTP (.+)\)$""") to "فشل التنزيل (HTTP $1)",
    Regex("""^(\d+) channels$""") to "$1 قناة",
    Regex("""^(\d+) videos$""") to "$1 فيديو",
    Regex("""^(\d+) sections$""") to "$1 قسم",
    Regex("""^(\d+) seconds$""") to "$1 ثانية",
    Regex("""^(\d+) minutes$""") to "$1 دقيقة",
    Regex("""^(\d+) min left$""") to "باقي $1 دقيقة",
    Regex("""^(\d+) min$""") to "$1 دقيقة",
    Regex("""^(\d+) downloaded • (.+)$""") to "$1 تم تنزيلها • $2",
    Regex("""^Category: (.+)$""") to "التصنيف: $1",
    Regex("""^License: (.+)$""") to "الترخيص: $1",
    Regex("""^Queue (.+)$""") to "قائمة التشغيل $1",
    Regex("""^Up next in (.+)$""") to "التالي بعد $1",
    Regex("""^Connected as (.+)$""") to "تم الاتصال باسم $1",
    Regex("""^Replying to (.+)$""") to "الرد على $1",
    Regex("""^Removed from (.+)$""") to "أُزيل من $1",
    Regex("""^Remove (.+)$""") to "إزالة $1",
    Regex("""^(.+) unblocked$""") to "أُلغي حظر $1",
    Regex("""^Videos from (.+) won't be shown$""") to "ما راح تطلع فيديوهات $1",
    Regex("""^This channel has no (.+) yet\.$""") to "ما عند القناة $1 للحين.",
    Regex("""^Every video will be removed from (.+)\.$""") to "بينحذف كل فيديو من $1.",
    Regex("""^Delete "(.+)"\?$""") to "تحذف \"$1\"؟",
    Regex("""^Nothing in your history matches "(.+)"\.$""") to "ما فيه شي في سجلك يطابق \"$1\".",
    Regex("""^"(.+)" will be removed from this device\.$""") to "بينحذف \"$1\" من هذا الجهاز.",
    Regex("""^Import failed: (.+)$""") to "فشل الاستيراد: $1",
    Regex("""^Restore failed: (.+)$""") to "فشلت الاستعادة: $1",
    Regex("""^Imported (\d+) new of (\d+) channels from (.+)$""") to "تم استيراد $1 قناة جديدة من $2 من $3",
    Regex("""^No YouTube channels found in this (.+) file$""") to "ما لقينا قنوات يوتيوب في ملف $1",
    Regex("""^Restored (\d+) new subscriptions, (\d+) history entries and (\d+) playlists$""") to "تمت استعادة $1 اشتراك جديد و$2 من السجل و$3 قائمة تشغيل",
    Regex("""^(\d+) hidden from your feeds\. Tap to show them again\.$""") to "$1 مخفية من مقاطعك. اضغط عشان تطلع من جديد.",
    Regex("""^(\d+) comments mention a moment\. They appear as the video reaches it\.$""") to "$1 تعليق يذكر لحظة من الفيديو، ويطلع إذا وصلها الفيديو.",
    Regex("""^Keep watching: the first one comes at (.+)\.$""") to "كمل المشاهدة: أول واحد يجي عند $1.",
    Regex("""^Skip (.+)$""") to "تخطي $1",
    Regex("""^Audio: (.+)$""") to "الصوت: $1",
    Regex("""^Video: (.+)$""") to "الفيديو: $1",
    Regex("""^Bitrate: (.+)$""") to "معدل البيانات: $1",
    Regex("""^Buffer health: (.+)$""") to "حالة التخزين المؤقت: $1",
    Regex("""^Frames: (.+) dropped of (.+)$""") to "الإطارات: سقط $1 من $2",
    Regex("""^Speed: (.+)x  Volume: (.+)%$""") to "السرعة: $1x  الصوت: $2%",
)

@Composable
fun ArText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    Text(
        text = tr(text), modifier = modifier, color = color, fontSize = fontSize,
        fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = fontFamily,
        letterSpacing = letterSpacing, textDecoration = textDecoration,
        textAlign = textAlign, lineHeight = lineHeight, overflow = overflow,
        softWrap = softWrap, maxLines = maxLines, minLines = minLines,
        onTextLayout = onTextLayout, style = style,
    )
}

@Composable
fun ArText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = emptyMap(),
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    Text(
        text = text, modifier = modifier, color = color, fontSize = fontSize,
        fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = fontFamily,
        letterSpacing = letterSpacing, textDecoration = textDecoration,
        textAlign = textAlign, lineHeight = lineHeight, overflow = overflow,
        softWrap = softWrap, maxLines = maxLines, minLines = minLines,
        inlineContent = inlineContent, onTextLayout = onTextLayout ?: {}, style = style,
    )
}
