package at.techbee.spectacled.screens.account.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NoAccounts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.screens.account.presentation.ProcessingState
import at.techbee.spectacled.screens.core.domain.Calendar
import at.techbee.spectacled.screens.core.domain.Principal
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.cancel
import spectacled.shared.generated.resources.delete
import spectacled.shared.generated.resources.delete_folder_warning
import spectacled.shared.generated.resources.delete_folder_x
import spectacled.shared.generated.resources.folder_could_not_be_deleted
import spectacled.shared.generated.resources.warning_operation_cannot_be_undone

@Composable
fun DeleteCalendarDialog(
    principal: Principal,
    calendar: Calendar,
    processingState: ProcessingState,
    onConfirm: (Principal, Calendar) -> Unit,
    onDismiss: () -> Unit
) {

    AlertDialog(
        onDismissRequest = { onDismiss() },
        confirmButton = {

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(processingState == ProcessingState.Processing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(40.dp).padding(8.dp)
                    )
                }

                TextButton(
                    onClick = { onDismiss() }
                ) {
                    Text(stringResource(Res.string.cancel))
                }

                TextButton(
                    onClick = { onConfirm(principal, calendar) },
                    enabled = processingState != ProcessingState.Processing
                ) {
                    Text(
                        text = stringResource(Res.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        icon = { Icon(Icons.Outlined.NoAccounts, null) },
        title = {
            Text(
                text = stringResource(Res.string.delete_folder_x, calendar.displayLabel),
                textAlign = TextAlign.Center)
        },
        text = {
            Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(Res.string.delete_folder_warning),)
                Text(
                    text = stringResource(Res.string.warning_operation_cannot_be_undone),
                    color = MaterialTheme.colorScheme.error,
                    fontStyle = FontStyle.Italic
                )

                val errorState = processingState as? ProcessingState.Error
                AnimatedVisibility(errorState != null) {
                    Text(
                        text = stringResource(Res.string.folder_could_not_be_deleted, errorState?.message ?: ""),
                        color = MaterialTheme.colorScheme.error,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    )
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
