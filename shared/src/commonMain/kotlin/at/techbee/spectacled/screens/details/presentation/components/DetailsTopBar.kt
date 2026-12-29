package at.techbee.spectacled.screens.details.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.EditOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.details.presentation.DetailsAction
import at.techbee.spectacled.theme.AppTheme
import com.materialkolor.dynamicColorScheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.archive_action
import spectacled.shared.generated.resources.archive_restore
import spectacled.shared.generated.resources.back
import spectacled.shared.generated.resources.ic_pin
import spectacled.shared.generated.resources.pin
import spectacled.shared.generated.resources.read_only
import spectacled.shared.generated.resources.unpin

@Composable
fun DetailsTopBar(
    onAction: (DetailsAction) -> Unit,
    canWriteContent: Boolean,
    isLoading: Boolean,
    isPinned: Boolean,
    isArchived: Boolean,
    canArchive: Boolean,
    modifier: Modifier = Modifier,
    spectacledVariant: SpectacledVariant = koinInject<SpectacledVariant>(),
    removeHorizontalWindowInsets: Boolean = false
) {

    TopAppBar(
        windowInsets = if (removeHorizontalWindowInsets) TopAppBarDefaults.windowInsets.only(WindowInsetsSides.Vertical) else TopAppBarDefaults.windowInsets,
        navigationIcon = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { onAction(DetailsAction.OnNavigateUp(true)) },
                    enabled = !isLoading
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronLeft,
                            contentDescription = stringResource(Res.string.back)
                        )
                        Text(
                            text = stringResource(Res.string.back),
                            overflow = TextOverflow.Ellipsis
                            )
                    }
                }
                AnimatedVisibility(isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                }
            }
        },
        actions = {
            if (!canWriteContent) {
                TextButton(
                    onClick = {},
                    enabled = false
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditOff,
                        contentDescription = stringResource(Res.string.read_only)
                    )
                }
            } else {

                when (spectacledVariant) {
                    SpectacledVariant.JOURNALS, SpectacledVariant.TASKS -> {}
                    SpectacledVariant.NOTES -> {

                        if (canArchive) {
                            TextButton(
                                onClick = { onAction(DetailsAction.OnArchive(!isArchived)) },
                                colors = if (isArchived) ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) else ButtonDefaults.textButtonColors(),
                            ) {
                                Crossfade(isArchived) { archived ->
                                    if (!archived)
                                        Icon(
                                            imageVector = Icons.Outlined.Archive,
                                            contentDescription = stringResource(Res.string.archive_action)
                                        )
                                    else
                                        Icon(
                                            imageVector = Icons.Outlined.Archive,
                                            contentDescription = stringResource(Res.string.archive_restore)
                                        )
                                }
                            }
                        }

                        TextButton(
                            onClick = { onAction(DetailsAction.OnPin(!isPinned)) },
                            colors = if (isPinned) ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) else ButtonDefaults.textButtonColors(),
                            ) {
                            Crossfade(isPinned) { pinned ->
                                if (!pinned)
                                    Icon(
                                        painter = painterResource(Res.drawable.ic_pin),
                                        contentDescription = stringResource(Res.string.pin),
                                        modifier = Modifier.rotate(45f)
                                    )
                                else
                                    Icon(
                                        painter = painterResource(Res.drawable.ic_pin),
                                        contentDescription = stringResource(Res.string.unpin)
                                    )
                            }
                        }
                    }
                }
            }
        },
        modifier = modifier,
        title = {},
    )

}


@Preview
@Composable
private fun DetailsTopBar_Journals_Preview() {

    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        DetailsTopBar(
            canWriteContent = true,
            isLoading = false,
            isPinned = false,
            isArchived = false,
            canArchive = true,
            onAction = {},
            spectacledVariant = SpectacledVariant.JOURNALS
        )
    }
}


@Preview
@Composable
private fun DetailsTopBar_Notes_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.NOTES) {

        DetailsTopBar(
            canWriteContent = true,
            isLoading = false,
            isPinned = false,
            isArchived = false,
            canArchive = true,
            onAction = {},
            spectacledVariant = SpectacledVariant.NOTES
        )
    }
}

@Preview
@Composable
private fun DetailsTopBar_Notes_pinned_archived_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.NOTES) {

        DetailsTopBar(
            canWriteContent = true,
            isLoading = false,
            isPinned = true,
            isArchived = true,
            canArchive = true,
            onAction = {},
            spectacledVariant = SpectacledVariant.NOTES
        )
    }
}

@Preview
@Composable
private fun DetailsTopBar_readonly_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {

        DetailsTopBar(
            canWriteContent = false,
            isLoading = true,
            isPinned = true,
            isArchived = false,
            canArchive = true,
            onAction = {},
            spectacledVariant = SpectacledVariant.TASKS
        )
    }
}

@Preview
@Composable
private fun DetailsTopBar_TASKS_with_color_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {

        MaterialTheme(dynamicColorScheme(Color.Yellow, false)) {

            DetailsTopBar(
                canWriteContent = false,
                isLoading = true,
                isPinned = true,
                isArchived = false,
                canArchive = true,
                onAction = {},
                spectacledVariant = SpectacledVariant.TASKS
            )
        }
    }
}
