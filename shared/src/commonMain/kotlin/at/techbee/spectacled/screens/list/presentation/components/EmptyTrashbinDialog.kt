package at.techbee.spectacled.screens.list.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.presentation.components.DestructiveConfirmDialog
import at.techbee.spectacled.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.empty_trashbin
import spectacled.shared.generated.resources.empty_trashbin_message
import spectacled.shared.generated.resources.empty_trashbin_title

@Composable
fun EmptyTrashbinDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {

    DestructiveConfirmDialog(
        icon = Icons.Outlined.DeleteSweep,
        title = stringResource(Res.string.empty_trashbin_title),
        message = stringResource(Res.string.empty_trashbin_message),
        confirmText = stringResource(Res.string.empty_trashbin),
        showCannotBeUndoneWarning = true,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Preview
@Composable
private fun EmptyTrashbinDialog_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            EmptyTrashbinDialog(
                onConfirm = {},
                onDismiss = {}
            )
        }
    }
}

