package at.techbee.spectacled.screens.core.presentation

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * The inline formatting options supported by [MarkdownVisualTransformation].
 *
 * Each option is a single delimiter character that both opens and closes a span, e.g. `*bold*`.
 * Keeping the delimiters here means the formatter (this file) and the renderer
 * ([MarkdownVisualTransformation]) share a single source of truth.
 */
enum class MarkdownFormat(val tag: Char) {
    BOLD('*'),
    ITALIC('_'),
    UNDERLINE('~')
}

/**
 * Applies [format] to this [TextFieldValue] and returns the new value, ready to be assigned back to
 * the editor's state. Intended to be called from a formatting button.
 *
 * - If text is selected, the selection is wrapped with the format's delimiter on each side and stays
 *   selected afterwards.
 * - If nothing is selected, an empty delimiter pair is inserted at the caret and the caret is placed
 *   between the two delimiters, ready for the user to type.
 */
fun TextFieldValue.applyMarkdownFormat(format: MarkdownFormat): TextFieldValue {
    val tag = format.tag

    return if (selection.collapsed) {
        // No selection: insert an empty tag pair and place the caret between the tags.
        val at = selection.start
        val newText = buildString {
            append(text, 0, at)
            append(tag)
            append(tag)
            append(text, at, text.length)
        }
        copy(text = newText, selection = TextRange(at + 1))
    } else {
        // Selection: wrap it and keep the same text selected (shifted by the opening delimiter).
        val start = selection.min
        val end = selection.max
        val newText = buildString {
            append(text, 0, start)
            append(tag)
            append(text, start, end)
            append(tag)
            append(text, end, text.length)
        }
        copy(text = newText, selection = TextRange(start + 1, end + 1))
    }
}

/** Wraps the selection (or inserts a tag pair at the caret) with the bold delimiter. */
fun TextFieldValue.formatBold(): TextFieldValue = applyMarkdownFormat(MarkdownFormat.BOLD)

/** Wraps the selection (or inserts a tag pair at the caret) with the italic delimiter. */
fun TextFieldValue.formatItalic(): TextFieldValue = applyMarkdownFormat(MarkdownFormat.ITALIC)

/** Wraps the selection (or inserts a tag pair at the caret) with the underline delimiter. */
fun TextFieldValue.formatUnderline(): TextFieldValue = applyMarkdownFormat(MarkdownFormat.UNDERLINE)


private val markdownListItemRegex = Regex("""^(\s*)- (.*)$""")

/**
 * Continues a Markdown list ("- item") when Enter was just typed in this new value, coming from
 * [previous]. Intended to be called from the editor's onValueChange, before storing the value.
 *
 * - Enter at the end of (or inside) a list item starts the next line with the same indentation and "- ".
 * - Enter on an empty list item ("- " alone) ends the list: the marker is removed instead.
 * - Anything else (typing, pasting, deleting, Enter outside a list) is returned unchanged.
 */
fun TextFieldValue.continueMarkdownList(previous: TextFieldValue): TextFieldValue {
    // Only a single typed newline at the caret, nothing else changed
    if (!selection.collapsed || text.length != previous.text.length + 1) return this
    val newlineAt = selection.start - 1
    if (newlineAt < 0 || text[newlineAt] != '\n') return this
    if (text.removeRange(newlineAt, newlineAt + 1) != previous.text) return this

    val lineStart = text.lastIndexOf('\n', newlineAt - 1) + 1
    val line = text.substring(lineStart, newlineAt)
    val match = markdownListItemRegex.find(line) ?: return this
    val indent = match.groupValues[1]
    val itemText = match.groupValues[2]

    return if (itemText.isBlank()) {
        // Empty item: drop the marker and the newline just typed, the caret stays on that line.
        val newText = text.removeRange(lineStart, newlineAt + 1)
        copy(text = newText, selection = TextRange(lineStart))
    } else {
        val marker = "$indent- "
        val newText = text.substring(0, newlineAt + 1) + marker + text.substring(newlineAt + 1)
        copy(text = newText, selection = TextRange(newlineAt + 1 + marker.length))
    }
}


/** The line formatting options supported by [MarkdownVisualTransformation], applied with [applyMarkdownLineFormat]. */
enum class MarkdownLineFormat {
    HEADING,
    LIST
}

/** Deepest heading level the heading button cycles through before removing the heading again. */
private const val MAX_HEADING_LEVEL_FROM_BUTTON = 3

private val markdownHeadingPrefixRegex = Regex("""^#{1,6} """)
private val markdownListPrefixRegex = Regex("""^(\s*)- """)

/**
 * Applies the line format [format] and returns the new value. Intended to be called from a
 * formatting button.
 *
 * - [MarkdownLineFormat.HEADING] cycles the caret's line through "# ", "## ", "### " and no heading.
 * - [MarkdownLineFormat.LIST] toggles "- " on every line touched by the selection (or the caret's
 *   line): added to all of them, or removed from all of them if they all are list items already.
 *
 * The selection keeps covering the same text.
 */
fun TextFieldValue.applyMarkdownLineFormat(format: MarkdownLineFormat): TextFieldValue {
    val firstLineStart = text.lastIndexOf('\n', selection.min - 1) + 1
    val lastLineEnd = text.indexOf('\n', selection.max).let { if (it == -1) text.length else it }
    val lines = text.substring(firstLineStart, lastLineEnd).split('\n')

    val newLines = when (format) {
        MarkdownLineFormat.HEADING -> {
            val line = lines.first()
            val prefix = markdownHeadingPrefixRegex.find(line)?.value
            val level = prefix?.length?.minus(1) ?: 0
            val newPrefix = if (level in 1 until MAX_HEADING_LEVEL_FROM_BUTTON) "#".repeat(level + 1) + " "
                else if (level == 0) "# " else ""
            listOf(newPrefix + line.removePrefix(prefix ?: "")) + lines.drop(1)
        }
        MarkdownLineFormat.LIST -> {
            if (lines.all { markdownListPrefixRegex.containsMatchIn(it) })
                lines.map { line -> markdownListPrefixRegex.replace(line) { it.groupValues[1] } }
            else
                lines.map { line -> if (markdownListPrefixRegex.containsMatchIn(line)) line else "- $line" }
        }
    }

    // Shift the selection by what changed on the lines before each of its ends.
    fun shift(offset: Int): Int {
        var oldPos = firstLineStart
        var delta = 0
        lines.forEachIndexed { index, line ->
            val lineEnd = oldPos + line.length
            if (offset <= lineEnd) {
                val change = newLines[index].length - line.length
                // A caret inside a removed prefix lands at the start of the remaining text.
                return (offset + delta + change).coerceAtLeast(oldPos + delta)
            }
            delta += newLines[index].length - line.length
            oldPos = lineEnd + 1
        }
        return offset + delta
    }

    val newText = text.substring(0, firstLineStart) + newLines.joinToString("\n") + text.substring(lastLineEnd)
    return copy(text = newText, selection = TextRange(shift(selection.start), shift(selection.end)))
}
