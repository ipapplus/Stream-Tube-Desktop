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
import java.util.Locale

/**
 * Arabic for the strings that still live in code instead of string resources.
 * When the app language is Arabic, [tr] swaps known English UI text for Arabic;
 * anything unknown (video titles, channel names, user text) passes through as is.
 */
fun tr(text: String): String {
    if (Locale.getDefault().language != "ar") return text
    ARABIC[text]?.let { return it }
    for ((pattern, replacement) in ARABIC_PATTERNS) {
        if (pattern.matches(text)) return pattern.replace(text, replacement)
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
