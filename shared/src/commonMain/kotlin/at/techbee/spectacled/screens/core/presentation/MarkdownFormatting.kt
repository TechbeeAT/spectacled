package at.techbee.spectacled.screens.core.presentation

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.TextRange

/**
 * The inline formatting options supported by [MarkdownTransformation].
 *
 * Each option is a single delimiter character that both opens and closes a span, e.g. `*bold*`.
 * Keeping the delimiters here means the formatter (this file) and the renderer
 * ([MarkdownTransformation]) share a single source of truth.
 */
enum class MarkdownFormat(val tag: Char) {
    BOLD('*'),
    ITALIC('_'),
    UNDERLINE('~')
}

/**
 * Applies [format] to the text held by this [TextFieldBuffer], i.e. inside `TextFieldState.edit { }`.
 * Intended to be called from a formatting button.
 *
 * - If text is selected, the selection is wrapped with the format's delimiter on each side and stays
 *   selected afterwards.
 * - If nothing is selected, an empty delimiter pair is inserted at the caret and the caret is placed
 *   between the two delimiters, ready for the user to type.
 */
fun TextFieldBuffer.applyMarkdownFormat(format: MarkdownFormat) {
    val tag = format.tag.toString()

    if (selection.collapsed) {
        // No selection: insert an empty tag pair and place the caret between the tags.
        val at = selection.start
        insert(at, tag + tag)
        selection = TextRange(at + 1)
    } else {
        // Selection: wrap it and keep the same text selected (shifted by the opening delimiter).
        val start = selection.min
        val end = selection.max
        insert(end, tag)
        insert(start, tag)
        selection = TextRange(start + 1, end + 1)
    }
}


private val markdownListItemRegex = Regex("""^(\s*)- (.*)$""")

/**
 * Continues a Markdown list ("- item") when Enter was just typed, given the text from before the
 * edit, [originalText]. Used by [MarkdownListContinuation]; called on the buffer of the edit.
 *
 * - Enter at the end of (or inside) a list item starts the next line with the same indentation and "- ".
 * - Enter on an empty list item ("- " alone) ends the list: the marker is removed instead.
 * - Anything else (typing, pasting, deleting, Enter outside a list) leaves the buffer unchanged.
 */
fun TextFieldBuffer.continueMarkdownList(originalText: CharSequence) {
    val text = asCharSequence().toString()
    // Only a single typed newline at the caret, nothing else changed
    if (!selection.collapsed || text.length != originalText.length + 1) return
    val newlineAt = selection.start - 1
    if (newlineAt < 0 || text[newlineAt] != '\n') return
    if (text.removeRange(newlineAt, newlineAt + 1) != originalText.toString()) return

    val lineStart = text.lastIndexOf('\n', newlineAt - 1) + 1
    val line = text.substring(lineStart, newlineAt)
    val match = markdownListItemRegex.find(line) ?: return
    val indent = match.groupValues[1]
    val itemText = match.groupValues[2]

    if (itemText.isBlank()) {
        // Empty item: drop the marker and the newline just typed, the caret stays on that line.
        delete(lineStart, newlineAt + 1)
        selection = TextRange(lineStart)
    } else {
        val marker = "$indent- "
        insert(newlineAt + 1, marker)
        selection = TextRange(newlineAt + 1 + marker.length)
    }
}

/** [InputTransformation] that continues or ends Markdown lists on Enter, see [continueMarkdownList]. */
object MarkdownListContinuation : InputTransformation {
    override fun TextFieldBuffer.transformInput() = continueMarkdownList(originalText)
}


/** The line formatting options supported by [MarkdownTransformation], applied with [applyMarkdownLineFormat]. */
enum class MarkdownLineFormat {
    HEADING,
    LIST
}

/** Deepest heading level the heading button cycles through before removing the heading again. */
private const val MAX_HEADING_LEVEL_FROM_BUTTON = 3

private val markdownHeadingPrefixRegex = Regex("""^#{1,6} """)
private val markdownListPrefixRegex = Regex("""^(\s*)- """)

/**
 * Applies the line format [format] to the text held by this [TextFieldBuffer], i.e. inside
 * `TextFieldState.edit { }`. Intended to be called from a formatting button.
 *
 * - [MarkdownLineFormat.HEADING] cycles the caret's line through "# ", "## ", "### " and no heading.
 * - [MarkdownLineFormat.LIST] toggles "- " on every line touched by the selection (or the caret's
 *   line): added to all of them, or removed from all of them if they all are list items already.
 *
 * The selection keeps covering the same text.
 */
fun TextFieldBuffer.applyMarkdownLineFormat(format: MarkdownLineFormat) {
    val text = asCharSequence().toString()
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

    val newSelection = TextRange(shift(selection.start), shift(selection.end))
    replace(firstLineStart, lastLineEnd, newLines.joinToString("\n"))
    selection = newSelection
}
