package at.techbee.spectacled.screens.core.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * A [TextFieldState] kept in sync with a plain [text] owned elsewhere (e.g. the domain state), for
 * editors that need the selection (formatting bar) but whose source of truth stays a String.
 *
 * - When [text] changes from outside (loads, undo, AI processing), the field is re-seeded — but only
 *   if it actually differs, so the user's own keystrokes never reset the caret.
 * - Every edit made in the field is reported via [onTextChange]; text that already equals [text]
 *   (the initial value, or a re-seed) is not reported back.
 */
@Composable
fun rememberSyncedTextFieldState(text: String, onTextChange: (String) -> Unit): TextFieldState {
    val state = rememberTextFieldState(text)
    val currentText by rememberUpdatedState(text)
    val currentOnTextChange by rememberUpdatedState(onTextChange)

    LaunchedEffect(text) {
        if (text != state.text.toString()) state.setTextAndPlaceCursorAtEnd(text)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect {
            if (it != currentText) currentOnTextChange(it)
        }
    }
    return state
}
