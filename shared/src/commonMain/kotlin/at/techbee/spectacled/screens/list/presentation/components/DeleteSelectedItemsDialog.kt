package at.techbee.spectacled.screens.list.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.presentation.components.DestructiveConfirmDialog
import at.techbee.spectacled.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.delete
import spectacled.shared.generated.resources.delete_selected
import spectacled.shared.generated.resources.delete_selected_warning

@Composable
fun DeleteSelectedItemsDialog(
    multiselectItems: List<Long>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {

    DestructiveConfirmDialog(
        icon = Icons.Outlined.DeleteOutline,
        title = stringResource(Res.string.delete_selected),
        message = pluralStringResource(Res.plurals.delete_selected_warning, multiselectItems.size, multiselectItems.size),
        confirmText = stringResource(Res.string.delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Preview
@Composable
private fun DeleteSelectedItemsDialog_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            DeleteSelectedItemsDialog(
                multiselectItems = listOf(1,2,3),
                onConfirm = {},
                onDismiss = {}
            )
        }
    }

}

