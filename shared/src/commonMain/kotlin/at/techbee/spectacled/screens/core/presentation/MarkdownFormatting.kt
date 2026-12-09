package at.techbee.spectacled.screens.core.presentation

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.TextRange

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
