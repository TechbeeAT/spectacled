package at.techbee.spectacled.screens.core.presentation

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals

class MarkdownLineFormatTest {

    private fun TextFieldValue.heading() = applyMarkdownLineFormat(MarkdownLineFormat.HEADING)
    private fun TextFieldValue.list() = applyMarkdownLineFormat(MarkdownLineFormat.LIST)

    @Test
    fun headingCyclesThroughThreeLevelsThenRemoves() {
        // caret inside "Title", on the second line
        var value = TextFieldValue("Intro\nTitle\nEnd", TextRange(8))

        value = value.heading()
        assertEquals("Intro\n# Title\nEnd", value.text)
        assertEquals(TextRange(10), value.selection)

        value = value.heading()
        assertEquals("Intro\n## Title\nEnd", value.text)

        value = value.heading()
        assertEquals("Intro\n### Title\nEnd", value.text)

        value = value.heading()
        assertEquals("Intro\nTitle\nEnd", value.text)
        assertEquals(TextRange(8), value.selection)
    }

    @Test
    fun headingOnEmptyText() {
        val value = TextFieldValue("", TextRange(0)).heading()
        assertEquals("# ", value.text)
        assertEquals(TextRange(2), value.selection)
    }

    @Test
    fun deeperHeadingIsRemovedByTheButton() {
        val value = TextFieldValue("#### Deep", TextRange(9)).heading()
        assertEquals("Deep", value.text)
        assertEquals(TextRange(4), value.selection)
    }

    @Test
    fun listTogglesCaretLine() {
        val added = TextFieldValue("one\ntwo", TextRange(5)).list()
        assertEquals("one\n- two", added.text)
        assertEquals(TextRange(7), added.selection)

        val removed = added.list()
        assertEquals("one\ntwo", removed.text)
        assertEquals(TextRange(5), removed.selection)
    }

    @Test
    fun listAddsToEverySelectedLineAndKeepsSelection() {
        // "pples\nbanan" selected
        val value = TextFieldValue("apples\nbananas\ncherries", TextRange(1, 12)).list()
        assertEquals("- apples\n- bananas\ncherries", value.text)
        assertEquals("pples\n- banan", value.text.substring(value.selection.start, value.selection.end))
    }

    @Test
    fun listOnMixedLinesAddsOnlyWhereMissing() {
        val text = "- apples\nbananas"
        val value = TextFieldValue(text, TextRange(0, text.length)).list()
        assertEquals("- apples\n- bananas", value.text)
    }

    @Test
    fun listRemovalKeepsIndentation() {
        val text = "- fruit\n  - apples"
        val value = TextFieldValue(text, TextRange(0, text.length)).list()
        assertEquals("fruit\n  apples", value.text)
    }
}
