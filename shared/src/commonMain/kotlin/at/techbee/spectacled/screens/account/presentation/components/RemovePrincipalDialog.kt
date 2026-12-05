package at.techbee.spectacled.screens.account.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NoAccounts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import at.techbee.spectacled.screens.core.domain.Principal
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.cancel
import spectacled.shared.generated.resources.remove
import spectacled.shared.generated.resources.remove_account_warning
import spectacled.shared.generated.resources.remove_account_x

@Composable
fun RemovePrincipalDialog(
    principal: Principal,
    onConfirm: (Principal) -> Unit,
    onDismiss: () -> Unit
) {

    AlertDialog(
        onDismissRequest = { onDismiss() },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(principal) }
            ) {
                Text(text = stringResource(Res.string.remove), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onDismiss() }
            ) {
                Text(stringResource(Res.string.cancel))
            }
        },
        icon = { Icon(Icons.Outlined.NoAccounts, null) },
        title = {
            Text(
                text = stringResource(Res.string.remove_account_x, principal.displayName?:principal.principalUrl),
                textAlign = TextAlign.Center
            )
        },
        text = {
            Text(stringResource(Res.string.remove_account_warning))

        }
    )
}

@Preview
@Composable
private fun RemoveAccountDialog_Preview() {
    Box(modifier = Modifier.fillMaxSize()) {
        RemovePrincipalDialog(
            principal = Principal.getPrincipalForPreview(),
            onConfirm = {},
            onDismiss = {}
        )
    }
}
