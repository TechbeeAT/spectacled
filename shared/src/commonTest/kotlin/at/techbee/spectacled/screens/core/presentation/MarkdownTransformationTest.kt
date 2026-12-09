package at.techbee.spectacled.screens.core.presentation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MarkdownTransformationTest {

    @Test
    fun headingLineIsBoldAndListMarkerIsHighlighted() {
        val text = "# Title\n- item\nplain"
        val result = MarkdownTransformation(localContentColor = Color.Black, linkColor = Color.Blue)
            .formatAnnotatedString(text)

        assertEquals(text, result.text)   // no character added or removed, offsets stay the same
        assertTrue(result.spanStyles.any { it.start == 0 && it.end == "# Title".length && it.item.fontWeight == FontWeight.Bold && it.item.fontSize == 1.5.em })
        val markerPosition = "# Title\n".length
        assertTrue(result.spanStyles.any { it.start == markerPosition && it.end == markerPosition + 1 && it.item.color == Color.Blue })
        assertTrue(result.spanStyles.none { it.start >= "# Title\n- item\n".length })
    }

    @Test
    fun headingsKeepTheirSizeWhenScalingIsOff() {
        val result = MarkdownTransformation(localContentColor = Color.Black, scaleHeadings = false)
            .formatAnnotatedString("# Title")

        assertTrue(result.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.item.fontSize == 1.em })
        assertTrue(result.spanStyles.none { it.item.fontSize == 1.5.em })
    }
}
