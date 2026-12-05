package at.techbee.spectacled.screens.account.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NoAccounts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import at.techbee.spectacled.screens.account.presentation.ProcessingState
import at.techbee.spectacled.screens.core.domain.Calendar
import at.techbee.spectacled.screens.core.domain.Principal
import at.techbee.spectacled.screens.core.presentation.components.DestructiveConfirmDialog
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.delete
import spectacled.shared.generated.resources.delete_folder_warning
import spectacled.shared.generated.resources.delete_folder_x
import spectacled.shared.generated.resources.folder_could_not_be_deleted

@Composable
fun DeleteCalendarDialog(
    principal: Principal,
    calendar: Calendar,
    processingState: ProcessingState,
    onConfirm: (Principal, Calendar) -> Unit,
    onDismiss: () -> Unit
) {

    val errorState = processingState as? ProcessingState.Error

    DestructiveConfirmDialog(
        icon = Icons.Outlined.NoAccounts,
        title = stringResource(Res.string.delete_folder_x, calendar.displayLabel),
        message = stringResource(Res.string.delete_folder_warning),
        confirmText = stringResource(Res.string.delete),
        showCannotBeUndoneWarning = true,
        isProcessing = processingState == ProcessingState.Processing,
        onConfirm = { onConfirm(principal, calendar) },
        onDismiss = onDismiss
    ) {
        AnimatedVisibility(errorState != null) {
            Text(
                text = stringResource(Res.string.folder_could_not_be_deleted, errorState?.message ?: ""),
                color = MaterialTheme.colorScheme.error,
                fontStyle = FontStyle.Italic
            )
        }
    }
}

@Preview
@Composable
private fun DeleteCalendarDialog_Preview_Idle() {
    Box(modifier = Modifier.fillMaxSize()) {
        DeleteCalendarDialog(
            principal = Principal.getPrincipalForPreview(),
            calendar = Calendar.getCalendarForPreview(),
            processingState = ProcessingState.Idle,
            onConfirm = { _, _ -> },
            onDismiss = {}
        )
    }
}


@Preview
@Composable
private fun DeleteCalendarDialog_Preview_Processing() {
    Box(modifier = Modifier.fillMaxSize()) {
        DeleteCalendarDialog(
            principal = Principal.getPrincipalForPreview(),
            calendar = Calendar.getCalendarForPreview(),
            processingState = ProcessingState.Processing,
            onConfirm = { _, _ -> },
            onDismiss = {}
        )
    }
}

@Preview
@Composable
private fun DeleteCalendarDialog_Preview_Error() {
    Box(modifier = Modifier.fillMaxSize()) {
        DeleteCalendarDialog(
            principal = Principal.getPrincipalForPreview(),
            calendar = Calendar.getCalendarForPreview(),
            processingState = ProcessingState.Error("This is an error"),
            onConfirm = { _, _ -> },
            onDismiss = {}
        )
    }
}
