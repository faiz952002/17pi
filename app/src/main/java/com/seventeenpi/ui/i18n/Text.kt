package com.seventeenpi.ui.i18n

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.seventeenpi.ui.components.Appearance

/** The text in the chosen language when it is known, otherwise as written. */
fun tr(text: String): String = when (val l = Appearance.lang) { "en" -> text; "hi" -> hindiOf(text); else -> Lang.of(l, text) }

private class Template(val re: Regex, val order: List<Int>, val hindi: String)

private val TEMPLATES: List<Template> by lazy {
    HINDI_TEMPLATES.map { (en, hi) ->
        val order = ArrayList<Int>()
        val pattern = StringBuilder()
        var last = 0
        Regex("""\{(\d+)\}""").findAll(en).forEach { m ->
            pattern.append(Regex.escape(en.substring(last, m.range.first)).takeIf { last < m.range.first } ?: "")
            pattern.append("(.+?)"); order.add(m.groupValues[1].toInt()); last = m.range.last + 1
        }
        if (last < en.length) pattern.append(Regex.escape(en.substring(last)))
        Template(Regex(pattern.toString(), RegexOption.DOT_MATCHES_ALL), order, hi)
    }
}

private val cache = HashMap<String, String>()

/** Exact Hindi if known; otherwise a template match (the changing parts are kept, and translated when they are known words). */
fun hindiOf(text: String): String {
    HINDI[text]?.let { return it }
    HINDI_MORE[text]?.let { return it }
    synchronized(cache) { cache[text]?.let { return it } }
    var out = text
    if (text.isNotBlank() && text.length < 600) {
        for (t in TEMPLATES) {
            val m = t.re.matchEntire(text) ?: continue
            var r = t.hindi
            t.order.forEachIndexed { i, n ->
                val part = m.groupValues[i + 1]
                r = r.replace("{$n}", HINDI[part] ?: HINDI_MORE[part] ?: part)
            }
            out = r; break
        }
    }
    synchronized(cache) { if (cache.size > 4000) cache.clear(); cache[text] = out }
    return out
}

/** Same as Material 3 Text, but shows the Hindi text when Hindi is chosen (see [HINDI]). */
@Composable
fun Text(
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
) = androidx.compose.material3.Text(
    text = tr(text), modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight,
    fontFamily = fontFamily, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
    overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout, style = style,
)

@Composable
fun Text(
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
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) = androidx.compose.material3.Text(
    text = text, modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight,
    fontFamily = fontFamily, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
    overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines, inlineContent = inlineContent, onTextLayout = onTextLayout, style = style,
)
