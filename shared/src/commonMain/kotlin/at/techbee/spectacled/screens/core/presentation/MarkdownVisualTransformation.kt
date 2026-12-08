package at.techbee.spectacled.screens.core.presentation

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration

class MarkdownVisualTransformation(
    val localContentColor: Color,
    val linkColor: Color = Color(0xFF2196F3)
) : VisualTransformation {

    val tagAlpha = 0.33f

    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(formatAnnotatedString(text), OffsetMapping.Identity)
    }

    fun formatAnnotatedString(text: String?) = formatAnnotatedString(AnnotatedString(text ?: ""))

    fun formatAnnotatedString(text: AnnotatedString): AnnotatedString {

        val input = text.text
        val builder = AnnotatedString.Builder()

        var i = 0

        while (i < input.length) {
            if (input[i] == '*' || input[i] == '_' || input[i] == '~') {
                val delimiter = input[i]
                val start = i

                // Find closing delimiter
                val end = input.indexOf(delimiter, start + 1)

                if (end != -1) {
                    // Apply faded style to opening delimiter
                    builder.pushStyle(
                        SpanStyle(localContentColor.copy(alpha = tagAlpha))
                    )
                    builder.append(delimiter)
                    builder.pop()

                    // Apply formatting to inner text
                    val content = input.substring(start + 1, end)

                    val style = when (delimiter) {
                        '*' -> SpanStyle(fontWeight = FontWeight.Bold)
                        '_' -> SpanStyle(fontStyle = FontStyle.Italic)
                        '~' -> SpanStyle(textDecoration = TextDecoration.Underline)
                        else -> SpanStyle()
                    }

                    builder.pushStyle(style)
                    builder.append(content)
                    builder.pop()

                    // Apply faded style to closing delimiter
                    builder.pushStyle(
                        SpanStyle(localContentColor.copy(alpha = tagAlpha))
                    )
                    builder.append(delimiter)
                    builder.pop()

                    i = end + 1
                    continue
                }
            }

            builder.append(input[i])
            i++
        }

        val result = builder.toAnnotatedString()
        val finalBuilder = AnnotatedString.Builder(result)

        val linkStyle = SpanStyle(
            color = linkColor,
            textDecoration = TextDecoration.Underline
        )
        findUrls(input).forEach { (range, url) ->
            finalBuilder.addStyle(linkStyle, range.first, range.last + 1)
            finalBuilder.addLink(
                LinkAnnotation.Url(url, styles = TextLinkStyles(style = linkStyle)),
                range.first,
                range.last + 1
            )
        }

        return finalBuilder.toAnnotatedString()
    }

    companion object {
        private val urlRegex = Regex("""https?://[^\s\n]+""")

        /**
         * Finds the URLs in [input] together with the range (in [input]) each one covers. Trailing
         * punctuation that a simple regex tends to swallow is not counted as part of the URL.
         */
        fun findUrls(input: String): List<Pair<IntRange, String>> =
            urlRegex.findAll(input).map { match ->
                val url = match.value.removeSuffix(".").removeSuffix(",").removeSuffix(";").removeSuffix(")")
                (match.range.first until match.range.first + url.length) to url
            }.toList()
    }
}

/**
 * Renders the same Markdown styling as [MarkdownVisualTransformation] in a state-based
 * `BasicTextField(state = ...)`. The offsets are unchanged (delimiters stay visible, only faded), so
 * only styles are added and the text itself is left alone. Link annotations cannot be added here;
 * tapping a link is handled by the caller via [MarkdownVisualTransformation.findUrls].
 */
class MarkdownOutputTransformation(
    private val markdown: MarkdownVisualTransformation
) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        markdown.formatAnnotatedString(asCharSequence().toString()).spanStyles.forEach {
            addStyle(it.item, it.start, it.end)
        }
    }
}
