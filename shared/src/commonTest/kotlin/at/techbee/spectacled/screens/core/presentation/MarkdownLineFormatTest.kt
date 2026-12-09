package at.techbee.spectacled.screens.core.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class MarkdownLineFormatTest {

    private fun TextFieldState.heading() = apply { edit { applyMarkdownLineFormat(MarkdownLineFormat.HEADING) } }
    private fun TextFieldState.list() = apply { edit { applyMarkdownLineFormat(MarkdownLineFormat.LIST) } }
    private val TextFieldState.string get() = text.toString()

    @Test
    fun headingCyclesThroughThreeLevelsThenRemoves() {
        // caret inside "Title", on the second line
        val value = TextFieldState("Intro\nTitle\nEnd", TextRange(8))

        value.heading()
        assertEquals("Intro\n# Title\nEnd", value.string)
        assertEquals(TextRange(10), value.selection)

        value.heading()
        assertEquals("Intro\n## Title\nEnd", value.string)

        value.heading()
        assertEquals("Intro\n### Title\nEnd", value.string)

        value.heading()
        assertEquals("Intro\nTitle\nEnd", value.string)
        assertEquals(TextRange(8), value.selection)
    }

    @Test
    fun headingOnEmptyText() {
        val value = TextFieldState("", TextRange(0)).heading()
        assertEquals("# ", value.string)
        assertEquals(TextRange(2), value.selection)
    }

    @Test
    fun deeperHeadingIsRemovedByTheButton() {
        val value = TextFieldState("#### Deep", TextRange(9)).heading()
        assertEquals("Deep", value.string)
        assertEquals(TextRange(4), value.selection)
    }

    @Test
    fun listTogglesCaretLine() {
        val value = TextFieldState("one\ntwo", TextRange(5)).list()
        assertEquals("one\n- two", value.string)
        assertEquals(TextRange(7), value.selection)

        value.list()
        assertEquals("one\ntwo", value.string)
        assertEquals(TextRange(5), value.selection)
    }

    @Test
    fun listAddsToEverySelectedLineAndKeepsSelection() {
        // "pples\nbanan" selected
        val value = TextFieldState("apples\nbananas\ncherries", TextRange(1, 12)).list()
        assertEquals("- apples\n- bananas\ncherries", value.string)
        assertEquals("pples\n- banan", value.string.substring(value.selection.start, value.selection.end))
    }

    @Test
    fun listOnMixedLinesAddsOnlyWhereMissing() {
        val text = "- apples\nbananas"
        val value = TextFieldState(text, TextRange(0, text.length)).list()
        assertEquals("- apples\n- bananas", value.string)
    }

    @Test
    fun listRemovalKeepsIndentation() {
        val text = "- fruit\n  - apples"
        val value = TextFieldState(text, TextRange(0, text.length)).list()
        assertEquals("fruit\n  apples", value.string)
    }

    @Test
    fun listSkipsBlankLinesInSelection() {
        val text = "a\n\nb"
        val added = TextFieldState(text, TextRange(0, text.length)).list()
        assertEquals("- a\n\n- b", added.string)

        added.list()
        assertEquals(text, added.string)
    }

    @Test
    fun listOnBlankCaretLineStartsAList() {
        val value = TextFieldState("one\n", TextRange(4)).list()
        assertEquals("one\n- ", value.string)
        assertEquals(TextRange(6), value.selection)
    }

    @Test
    fun headingReplacesListMarker() {
        val value = TextFieldState("- milk", TextRange(6)).heading()
        assertEquals("# milk", value.string)
        assertEquals(TextRange(6), value.selection)
    }
}
