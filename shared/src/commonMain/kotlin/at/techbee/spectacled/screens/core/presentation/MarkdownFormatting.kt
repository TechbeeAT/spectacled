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


/**
 * The line formatting options supported by [MarkdownTransformation], applied with [applyMarkdownLineFormat].
 *
 * [prefixRegex] matches the format's marker at the start of a line and is shared by the formatter
 * (this file) and the renderer ([MarkdownTransformation]); group 1 holds the hashes of a heading
 * and the indentation of a list item.
 */
enum class MarkdownLineFormat(val prefixRegex: Regex) {
    HEADING(Regex("""^(#{1,6}) """)),
    LIST(Regex("""^([ \t]*)- """))
}

/**
 * Continues a Markdown list ("- item") when Enter was just typed into this buffer. Used by
 * [MarkdownListContinuation]; [originalText] is the text from before the edit.
 *
 * - Enter at the end of (or inside) a list item starts the next line with the same indentation and
 *   "- "; spaces the caret was followed by are dropped, so splitting "- a b" gives "- a" and "- b".
 * - Enter on an empty list item ("- " with nothing else on the line) ends the list: the marker is
 *   removed instead.
 * - Anything else (typing, pasting, deleting, Enter outside a list) leaves the buffer unchanged.
 */
fun TextFieldBuffer.continueMarkdownList(originalText: CharSequence) {
    val current = asCharSequence()
    // Only a single typed newline at the caret, nothing else changed. The cheap checks come first,
    // the full comparison only runs once a newline really was typed.
    if (!selection.collapsed || current.length != originalText.length + 1) return
    val newlineAt = selection.start - 1
    if (newlineAt < 0 || current[newlineAt] != '\n') return
    val text = current.toString()
    if (text.removeRange(newlineAt, newlineAt + 1) != originalText.toString()) return

    val lineStart = text.lastIndexOf('\n', newlineAt - 1) + 1
    val line = text.substring(lineStart, newlineAt)
    val match = MarkdownLineFormat.LIST.prefixRegex.find(line) ?: return
    val indent = match.groupValues[1]
    val restAfterCaret = text.substring(newlineAt + 1).substringBefore('\n')

    if (line.substring(match.value.length).isBlank() && restAfterCaret.isBlank()) {
        // Empty item: drop the marker and the newline just typed, the caret stays on that line.
        delete(lineStart, newlineAt + 1)
        selection = TextRange(lineStart)
    } else {
        val marker = "$indent- "
        val spacesAfterCaret = restAfterCaret.length - restAfterCaret.trimStart(' ', '\t').length
        replace(newlineAt + 1, newlineAt + 1 + spacesAfterCaret, marker)
        selection = TextRange(newlineAt + 1 + marker.length)
    }
}

/** [InputTransformation] that continues or ends Markdown lists on Enter, see [continueMarkdownList]. */
object MarkdownListContinuation : InputTransformation {
    override fun TextFieldBuffer.transformInput() = continueMarkdownList(originalText)
}

/** Deepest heading level the heading button cycles through before removing the heading again. */
private const val MAX_HEADING_LEVEL_FROM_BUTTON = 3

/**
 * Applies the line format [format] to the text held by this [TextFieldBuffer], i.e. inside
 * `TextFieldState.edit { }`. Intended to be called from a formatting button.
 *
 * - [MarkdownLineFormat.HEADING] cycles the caret's line through "# ", "## ", "### " and no heading.
 *   A list item becomes a heading (its "- " marker is replaced).
 * - [MarkdownLineFormat.LIST] toggles "- " on every non-blank line touched by the selection (or on
 *   the caret's line, even if blank): added to all of them, or removed from all of them if they all
 *   are list items already.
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
            val headingPrefix = MarkdownLineFormat.HEADING.prefixRegex.find(line)?.value
            val level = headingPrefix?.length?.minus(1) ?: 0
            val newPrefix = when (level) {
                0 -> "# "
                in 1 until MAX_HEADING_LEVEL_FROM_BUTTON -> "#".repeat(level + 1) + " "
                else -> ""
            }
            val content = headingPrefix?.let { line.removePrefix(it) }
                ?: MarkdownLineFormat.LIST.prefixRegex.replace(line, "")
            listOf(newPrefix + content) + lines.drop(1)
        }
        MarkdownLineFormat.LIST -> {
            val listRegex = MarkdownLineFormat.LIST.prefixRegex
            // Blank lines inside a selection are left alone, unless there is nothing else to format.
            fun isTarget(line: String) = line.isNotBlank() || lines.all { it.isBlank() }
            if (lines.filter(::isTarget).all { listRegex.containsMatchIn(it) })
                lines.map { line -> listRegex.replace(line) { it.groupValues[1] } }
            else
                lines.map { line -> if (!isTarget(line) || listRegex.containsMatchIn(line)) line else "- $line" }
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
