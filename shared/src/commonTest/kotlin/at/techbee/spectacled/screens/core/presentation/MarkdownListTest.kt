package at.techbee.spectacled.screens.core.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class MarkdownListTest {

    /** Simulates typing Enter at the caret of [text] and lets [continueMarkdownList] react to it. */
    private fun typeEnter(text: String, caret: Int = text.length): TextFieldState =
        TextFieldState(text, TextRange(caret)).apply {
            edit {
                insert(caret, "\n")
                selection = TextRange(caret + 1)
                continueMarkdownList(originalText = text)
            }
        }

    /** Applies [continueMarkdownList] to an edit that turned [before] into [after] (caret at the end). */
    private fun applyEdit(before: String, after: String): TextFieldState =
        TextFieldState(after, TextRange(after.length)).apply {
            edit { continueMarkdownList(originalText = before) }
        }

    @Test
    fun enterAfterListItemStartsNextItem() {
        val result = typeEnter("Shopping\n- apples")
        assertEquals("Shopping\n- apples\n- ", result.text.toString())
        assertEquals(TextRange(result.text.length), result.selection)
    }

    @Test
    fun enterKeepsIndentationOfNestedItem() {
        val result = typeEnter("- fruit\n  - apples")
        assertEquals("- fruit\n  - apples\n  - ", result.text.toString())
    }

    @Test
    fun enterInsideListItemSplitsItIntoTwoItems() {
        val result = typeEnter("- apples pears", caret = "- apples".length)
        assertEquals("- apples\n- pears", result.text.toString())
        assertEquals(TextRange("- apples\n- ".length), result.selection)
    }

    @Test
    fun enterOnEmptyItemEndsTheList() {
        val result = typeEnter("- apples\n- ")
        assertEquals("- apples\n", result.text.toString())
        assertEquals(TextRange("- apples\n".length), result.selection)
    }

    @Test
    fun enterRightAfterMarkerOfNonEmptyItemKeepsTheItem() {
        val result = typeEnter("- apples", caret = "- ".length)
        assertEquals("- \n- apples", result.text.toString())
        assertEquals(TextRange("- \n- ".length), result.selection)
    }

    @Test
    fun enterOutsideListIsUnchanged() {
        val result = typeEnter("Just a line")
        assertEquals("Just a line\n", result.text.toString())
        assertEquals(TextRange("Just a line\n".length), result.selection)
    }

    @Test
    fun otherEditsAreUnchanged() {
        assertEquals("- apples!", applyEdit(before = "- apples", after = "- apples!").text.toString())
        assertEquals("- apples\nmore\n", applyEdit(before = "- apples", after = "- apples\nmore\n").text.toString())
    }
}
