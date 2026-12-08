package at.techbee.spectacled.screens.details.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.domain.Attachment
import at.techbee.spectacled.screens.core.presentation.components.DestructiveConfirmDialog
import at.techbee.spectacled.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.delete
import spectacled.shared.generated.resources.delete_attachment_warning
import spectacled.shared.generated.resources.delete_attachment_x
import spectacled.shared.generated.resources.unknown

@Composable
fun DeleteAttachmentDialog(
    attachment: Attachment,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {

    val fileName = attachment.fileName ?: stringResource(Res.string.unknown)

    DestructiveConfirmDialog(
        icon = Icons.Outlined.Delete,
        title = stringResource(Res.string.delete_attachment_x, fileName),
        message = stringResource(Res.string.delete_attachment_warning),
        confirmText = stringResource(Res.string.delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Preview
@Composable
private fun DeleteAttachmentDialog_Preview() {

    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            DeleteAttachmentDialog(
                attachment = Attachment(
                    id = 1L,
                    fileName = "my document.pdf",
                    mimeType = "application/pdf",
                    size = 125000L
                ),
                onConfirm = {},
                onDismiss = {}
            )
        }
    }
}
