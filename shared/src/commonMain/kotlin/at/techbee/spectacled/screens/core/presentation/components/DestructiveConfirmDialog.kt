package at.techbee.spectacled.screens.core.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.cancel
import spectacled.shared.generated.resources.warning_operation_cannot_be_undone

/**
 * The one look for every "are you sure?" dialog of a destructive action (delete, remove, empty):
 * neutral icon and centered title, start-aligned neutral [message], an optional red italic
 * "cannot be undone" line, and a red [confirmText] button next to Cancel.
 *
 * @param isProcessing while true, a progress indicator replaces the confirm button and the dialog
 *   cannot be dismissed.
 * @param additionalContent shown below the message, e.g. an error of a failed attempt.
 */
@Composable
fun DestructiveConfirmDialog(
    icon: ImageVector,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    message: String? = null,
    showCannotBeUndoneWarning: Boolean = false,
    isProcessing: Boolean = false,
    additionalContent: @Composable ColumnScope.() -> Unit = {}
) {
    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        confirmButton = {
            if (isProcessing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(40.dp).padding(8.dp)
                )
            } else {
                TextButton(
                    onClick = { onConfirm() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(confirmText)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onDismiss() },
                enabled = !isProcessing
            ) {
                Text(stringResource(Res.string.cancel))
            }
        },
        icon = { Icon(icon, null, tint = MaterialTheme.colorScheme.error) },
        title = {
            Text(
                text = title,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                message?.let { Text(it) }
                if (showCannotBeUndoneWarning) {
                    Text(
                        text = stringResource(Res.string.warning_operation_cannot_be_undone),
                        color = MaterialTheme.colorScheme.error,
                        fontStyle = FontStyle.Italic
                    )
                }
                additionalContent()
            }
        }
    )
}

@Preview
@Composable
private fun DestructiveConfirmDialog_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            DestructiveConfirmDialog(
                icon = Icons.Outlined.Delete,
                title = "Delete entry \"My entry\"?",
                message = "Are you sure you want to delete this entry?",
                confirmText = "Delete",
                showCannotBeUndoneWarning = true,
                onConfirm = {},
                onDismiss = {}
            )
        }
    }
}

@Preview
@Composable
private fun DestructiveConfirmDialog_Processing_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {
        Scaffold {
            DestructiveConfirmDialog(
                icon = Icons.Outlined.Delete,
                title = "Delete folder \"Work\"?",
                message = "Are you sure you want to remove this folder?",
                confirmText = "Delete",
                showCannotBeUndoneWarning = true,
                isProcessing = true,
                onConfirm = {},
                onDismiss = {}
            )
        }
    }
}
