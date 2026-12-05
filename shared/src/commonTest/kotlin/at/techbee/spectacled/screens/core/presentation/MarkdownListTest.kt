package at.techbee.spectacled.screens.core.presentation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class MarkdownListTest {

    /** Simulates typing Enter at the caret of [before]. */
    private fun typeEnter(before: TextFieldValue): TextFieldValue {
        val at = before.selection.start
        return before.copy(
            text = before.text.substring(0, at) + "\n" + before.text.substring(at),
            selection = TextRange(at + 1)
        )
    }

    private fun caretAtEnd(text: String) = TextFieldValue(text, TextRange(text.length))

    @Test
    fun enterAfterListItemStartsNextItem() {
        val before = caretAtEnd("Shopping\n- apples")
        val result = typeEnter(before).continueMarkdownList(before)
        assertEquals("Shopping\n- apples\n- ", result.text)
        assertEquals(TextRange(result.text.length), result.selection)
    }

    @Test
    fun enterKeepsIndentationOfNestedItem() {
        val before = caretAtEnd("- fruit\n  - apples")
        val result = typeEnter(before).continueMarkdownList(before)
        assertEquals("- fruit\n  - apples\n  - ", result.text)
    }

    @Test
    fun enterInsideListItemSplitsItIntoTwoItems() {
        val before = TextFieldValue("- apples pears", TextRange("- apples".length))
        val result = typeEnter(before).continueMarkdownList(before)
        assertEquals("- apples\n-  pears", result.text)
        assertEquals(TextRange("- apples\n- ".length), result.selection)
    }

    @Test
    fun enterOnEmptyItemEndsTheList() {
        val before = caretAtEnd("- apples\n- ")
        val result = typeEnter(before).continueMarkdownList(before)
        assertEquals("- apples\n", result.text)
        assertEquals(TextRange("- apples\n".length), result.selection)
    }

    @Test
    fun enterOutsideListIsUnchanged() {
        val before = caretAtEnd("Just a line")
        val typed = typeEnter(before)
        assertSame(typed, typed.continueMarkdownList(before))
    }

    @Test
    fun otherEditsAreUnchanged() {
        val before = caretAtEnd("- apples")
        val typed = caretAtEnd("- apples!")
        assertSame(typed, typed.continueMarkdownList(before))

        val pasted = caretAtEnd("- apples\nmore\n")
        assertSame(pasted, pasted.continueMarkdownList(before))
    }

    @Test
    fun headingLineIsBoldAndListMarkerIsHighlighted() {
        val text = "# Title\n- item\nplain"
        val result = MarkdownVisualTransformation(localContentColor = Color.Black, linkColor = Color.Blue)
            .formatAnnotatedString(text)

        assertEquals(text, result.text)   // no character added or removed, OffsetMapping stays Identity
        assertTrue(result.spanStyles.any { it.start == 0 && it.end == "# Title".length && it.item.fontWeight == FontWeight.Bold })
        val markerPosition = "# Title\n".length
        assertTrue(result.spanStyles.any { it.start == markerPosition && it.end == markerPosition + 1 && it.item.color == Color.Blue })
        assertTrue(result.spanStyles.none { it.start >= "# Title\n- item\n".length })
    }
}
