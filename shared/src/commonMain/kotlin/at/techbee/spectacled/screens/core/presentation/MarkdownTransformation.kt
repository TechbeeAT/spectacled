package at.techbee.spectacled.screens.core.presentation

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em

/**
 * Renders the app's Markdown: inline `*bold*`, `_italic_`, `~underline~` and URLs, plus the line
 * formats `# heading` (levels 1 to 6) and `- list item`.
 *
 * Used as the [OutputTransformation] of the state-based `BasicTextField(state = ...)` editors, and
 * via [formatAnnotatedString] for read-only text such as list items. Offsets never change (the
 * delimiters stay visible, only faded), so the editor only gets styles added. Link annotations
 * cannot be added in an [OutputTransformation]; editors resolve link taps via [findUrls].
 */
class MarkdownTransformation(
    val localContentColor: Color,
    val linkColor: Color = Color(0xFF2196F3),
    /** Whether headings are enlarged; off for compact previews, where they stay bold only. */
    val scaleHeadings: Boolean = true
) : OutputTransformation {

    val tagAlpha = 0.33f

    /** Font size of heading levels 1 to 6, relative to the text around them. */
    private val headingFontSizes = listOf(1.5.em, 1.3.em, 1.15.em, 1.05.em, 1.em, 1.em)

    override fun TextFieldBuffer.transformOutput() {
        formatAnnotatedString(asCharSequence().toString()).spanStyles.forEach {
            addStyle(it.item, it.start, it.end)
        }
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

        // Line-level formatting. The inline pass above keeps every character (delimiters are only
        // faded), so offsets in the input are offsets in the result.
        var lineStart = 0
        input.split('\n').forEach { line ->
            val lineEnd = lineStart + line.length

            // Headings: "# Title" to "###### Title"
            MarkdownLineFormat.HEADING.prefixRegex.find(line)?.let { match ->
                val level = match.groupValues[1].length
                finalBuilder.addStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (scaleHeadings) headingFontSizes.getOrElse(level - 1) { 1.em } else 1.em
                    ),
                    lineStart,
                    lineEnd
                )
                finalBuilder.addStyle(SpanStyle(localContentColor.copy(alpha = tagAlpha)), lineStart, lineStart + level)
            }

            // List items: "- item", also indented
            MarkdownLineFormat.LIST.prefixRegex.find(line)?.let { match ->
                val markerPosition = lineStart + match.groupValues[1].length
                finalBuilder.addStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Bold), markerPosition, markerPosition + 1)
            }

            lineStart = lineEnd + 1
        }

        val linkStyle = SpanStyle(
            color = linkColor,
            textDecoration = TextDecoration.Underline
        )
        findUrls(input).forEach { [range, url] ->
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
 * [text] formatted as a compact, read-only Markdown preview (headings not enlarged), e.g. for list
 * rows. The result is kept across recompositions and only rebuilt when the text or the content
 * colour changes.
 */
@Composable
fun rememberMarkdownPreview(text: String?): AnnotatedString {
    val contentColor = LocalContentColor.current
    return remember(text, contentColor) {
        MarkdownTransformation(contentColor, scaleHeadings = false).formatAnnotatedString(text)
    }
}
