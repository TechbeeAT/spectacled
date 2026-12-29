package at.techbee.spectacled.screens.list.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.ArrowCircleDown
import androidx.compose.material.icons.outlined.ArrowCircleUp
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.Platforms
import at.techbee.spectacled.screens.core.domain.Calendar
import at.techbee.spectacled.screens.core.domain.CalendarSyncStatus
import at.techbee.spectacled.screens.core.domain.CalendarSyncStatusType
import at.techbee.spectacled.screens.core.getPlatform
import at.techbee.spectacled.screens.core.presentation.components.MoveOrCopyMode
import at.techbee.spectacled.screens.list.presentation.ListAction
import at.techbee.spectacled.screens.list.presentation.ListState
import at.techbee.spectacled.screens.list.presentation.datastructures.ListFilterCriteria
import at.techbee.spectacled.screens.list.presentation.datastructures.ListLayout
import at.techbee.spectacled.screens.list.presentation.datastructures.ListSortedBy
import at.techbee.spectacled.theme.AppTheme
import com.materialkolor.dynamicColorScheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.archive_action
import spectacled.shared.generated.resources.archive_restore
import spectacled.shared.generated.resources.clear_selection
import spectacled.shared.generated.resources.copy
import spectacled.shared.generated.resources.date_selector
import spectacled.shared.generated.resources.delete_selected
import spectacled.shared.generated.resources.filter
import spectacled.shared.generated.resources.folders
import spectacled.shared.generated.resources.ic_archive
import spectacled.shared.generated.resources.ic_gotodate
import spectacled.shared.generated.resources.ic_pin
import spectacled.shared.generated.resources.ic_unpin
import spectacled.shared.generated.resources.list_layout
import spectacled.shared.generated.resources.list_sorting
import spectacled.shared.generated.resources.more
import spectacled.shared.generated.resources.move
import spectacled.shared.generated.resources.pin
import spectacled.shared.generated.resources.refresh
import spectacled.shared.generated.resources.search
import spectacled.shared.generated.resources.select_all
import spectacled.shared.generated.resources.select_multiple
import spectacled.shared.generated.resources.sort_ascending
import spectacled.shared.generated.resources.sort_descending
import spectacled.shared.generated.resources.unpin
import spectacled.shared.generated.resources.update_category
import spectacled.shared.generated.resources.update_color
import spectacled.shared.generated.resources.x_selected

@Composable
fun ListTopBar(
    state: ListState,
    onAction: (ListAction) -> Unit,
    modifier: Modifier = Modifier,
    spectacledVariant: SpectacledVariant = koinInject<SpectacledVariant>(),
    removeHorizontalWindowInsets: Boolean = false
) {

    var multiselectMoreDropdownExpanded by remember { mutableStateOf(false) }
    var generalMoreDropdownExpanded by remember { mutableStateOf(false) }

    val calendar = state.calendar
    val selectedEntries = state.multiselectItems?.mapNotNull { selectedId ->
        state.icalEntries.find { entry -> entry.id == selectedId } }

    val allSelectedPinned = selectedEntries?.all { it.isPinned() } == true
    val allSelectedArchived = selectedEntries?.all { it.isArchived() } == true
    val allowPinAndArchive = selectedEntries?.all { it.isNote() } == true

    CenterAlignedTopAppBar(
        windowInsets = if (removeHorizontalWindowInsets) TopAppBarDefaults.windowInsets.only(WindowInsetsSides.Vertical) else TopAppBarDefaults.windowInsets,
        //title = {},
        title = {

            Row(
                modifier = Modifier.fillMaxWidth()
            ) {
                Crossfade(state.showMultiselectBar) { multiselectEnabled ->

                    if (!multiselectEnabled) {
                        TextButton(
                            onClick = {
                                onAction(ListAction.OnNavigateUp(true))
                            },
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChevronLeft,
                                    contentDescription = stringResource(Res.string.folders)
                                )
                                Text(
                                    text = calendar.displayLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(end = 4.dp)
                                )

                                AnimatedVisibility(calendar.calendarSyncStatus?.type == CalendarSyncStatusType.IN_PROGRESS) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    } else {
                        Row {
                            TextButton(
                                onClick = { onAction(ListAction.OnClearMultiselectItems) },
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(Res.string.clear_selection)
                                    )
                                    val selectedCount = state.multiselectItems?.size ?: 0
                                    Text(
                                        text = pluralStringResource(Res.plurals.x_selected, selectedCount, selectedCount),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 120.dp)
                                    )
                                }
                            }

                            VerticalDivider(modifier = Modifier.padding(vertical = 8.dp).heightIn(max = 30.dp))

                            TextButton(
                                onClick = { onAction(ListAction.OnSelectAllMultiselectItems) },
                            ) {
                                Text(
                                    text = stringResource(Res.string.select_all),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 120.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        actions = {

            AnimatedVisibility(selectedEntries == null) {

                Row {
                    TextButton(
                        onClick = { onAction(ListAction.OnUpdateSearch(if(state.showSearchBar) null else "")) },
                        colors = if (state.showSearchBar) ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) else ButtonDefaults.textButtonColors(),
                    ) {
                        Icon(
                            imageVector = if (state.showSearchBar) Icons.Outlined.SearchOff else Icons.Outlined.Search,
                            contentDescription = stringResource(Res.string.search)
                        )
                    }

                    TextButton(
                        onClick = { onAction(ListAction.OnToggleFilterBar) },
                        //elevation = if (state.showListFilterRow) ButtonDefaults.buttonElevation(defaultElevation = 1.dp) else null,
                        colors = if (state.showListFilterRow) ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) else ButtonDefaults.textButtonColors(),
                        ) {
                        Icon(
                            imageVector = Icons.Outlined.FilterAlt,
                            contentDescription = stringResource(Res.string.filter)
                        )
                    }

                    if (spectacledVariant == SpectacledVariant.JOURNALS) {
                        TextButton(
                            onClick = { onAction(ListAction.OnShowDateSelectorBottomSheet(true)) },
                            colors = if (state.showDateSelectorBottomSheet) ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) else ButtonDefaults.textButtonColors(),
                            ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_gotodate),
                                contentDescription = stringResource(Res.string.date_selector)
                            )
                        }
                    }

                    if (getPlatform().platform == Platforms.DESKTOP || getPlatform().platform == Platforms.WASM) {

                        TextButton(
                            onClick = { onAction(ListAction.OnToggleMultiselectItem(null)) },
                            colors = if (state.showMultiselectBar) ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) else ButtonDefaults.textButtonColors(),
                            ) {
                            Icon(
                                imageVector = Icons.Outlined.Checklist,
                                contentDescription = stringResource(Res.string.select_multiple)
                            )
                        }

                        TextButton(
                            onClick = { onAction(ListAction.OnTriggerSync) }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(Res.string.refresh)
                            )
                        }
                    }

                    if (spectacledVariant != SpectacledVariant.JOURNALS) {
                        TextButton(
                            onClick = { generalMoreDropdownExpanded = !generalMoreDropdownExpanded }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = stringResource(Res.string.more)
                            )

                            DropdownMenu(
                                expanded = generalMoreDropdownExpanded,
                                onDismissRequest = { generalMoreDropdownExpanded = false }
                            ) {

                                // No staggered grid option for Journals and Tasks
                                if (spectacledVariant == SpectacledVariant.NOTES) {

                                    Text(
                                        text = stringResource(Res.string.list_layout),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )

                                    ListLayout.entries.forEach { listLayout ->
                                        DropdownMenuItem(
                                            text = { Text(text = stringResource(listLayout.displayName)) },
                                            onClick = { onAction(ListAction.OnViewModeChanged(listLayout)) },
                                            leadingIcon = {
                                                Icon(imageVector = listLayout.displayIcon, contentDescription = null)
                                            },
                                            colors = if (state.listLayout == listLayout)
                                                MenuDefaults.itemColors(
                                                    textColor = MaterialTheme.colorScheme.primary,
                                                    leadingIconColor = MaterialTheme.colorScheme.primary
                                                )
                                            else
                                                MenuDefaults.itemColors()
                                        )
                                    }

                                    HorizontalDivider(modifier = Modifier.padding(bottom = 16.dp))
                                }

                                // No sorting option for Journals
                                if (spectacledVariant != SpectacledVariant.JOURNALS) {

                                    Text(
                                        text = stringResource(Res.string.list_sorting),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )

                                    ListSortedBy.entriesFor(spectacledVariant).forEach { sortedByOption ->

                                        DropdownMenuItem(
                                            text = {
                                                Text(text = stringResource(sortedByOption.displayName))
                                            },
                                            onClick = {
                                                // toggle ascending if the same item is selected again
                                                if (state.listSortedBy.name == sortedByOption.name && state.listSortedBy != ListSortedBy.DRAGANDDROP)
                                                    onAction(ListAction.OnSortedByChanged(sortedByOption, !state.listSortedByAscending))
                                                else
                                                    onAction(ListAction.OnSortedByChanged(sortedByOption, true))
                                            },
                                            leadingIcon = {
                                                Icon(painterResource(sortedByOption.displayIcon), null)
                                            },
                                            trailingIcon = {
                                                if (state.listSortedBy.name == sortedByOption.name && state.listSortedByAscending)
                                                    Icon(
                                                        imageVector = Icons.Default.ArrowCircleDown,
                                                        contentDescription = stringResource(Res.string.sort_ascending)
                                                    )
                                                else if (state.listSortedBy.name == sortedByOption.name)
                                                    Icon(
                                                        imageVector = Icons.Outlined.ArrowCircleUp,
                                                        contentDescription = stringResource(Res.string.sort_descending)
                                                    )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }


            AnimatedVisibility(state.showMultiselectBar) {
                Row {

                    TextButton(
                        onClick = { multiselectMoreDropdownExpanded = !multiselectMoreDropdownExpanded },
                        enabled = !selectedEntries.isNullOrEmpty()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(Res.string.more)
                        )
                    }

                    DropdownMenu(
                        expanded = multiselectMoreDropdownExpanded,
                        onDismissRequest = { multiselectMoreDropdownExpanded = false }
                    ) {

                        if (allowPinAndArchive) {

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(if(allSelectedPinned) Res.string.unpin else Res.string.pin)
                                    )
                                },
                                enabled = selectedEntries.isNotEmpty() && calendar.canWriteContent(),
                                onClick = { onAction(ListAction.OnTogglePinEntry(!allSelectedPinned)) },
                                leadingIcon = {
                                    if (allSelectedPinned)
                                        Icon(
                                            painter = painterResource(Res.drawable.ic_unpin),
                                            contentDescription = stringResource(Res.string.unpin)
                                        )
                                    else
                                        Icon(
                                            painter = painterResource(Res.drawable.ic_pin),
                                            contentDescription = stringResource(Res.string.pin),
                                            modifier = Modifier.rotate(45f)
                                        )
                                }
                            )

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(if(allSelectedArchived) Res.string.archive_restore else Res.string.archive_action)
                                    )
                                },
                                enabled = selectedEntries.isNotEmpty() && calendar.canWriteContent(),
                                onClick = { onAction(ListAction.OnToggleArchiveEntry(!allSelectedArchived)) },
                                leadingIcon = {
                                    if (allSelectedArchived)
                                        Icon(
                                            painter = painterResource(Res.drawable.ic_archive),
                                            contentDescription = stringResource(Res.string.archive_restore)
                                        )
                                    else
                                        Icon(
                                            painter = painterResource(Res.drawable.ic_archive),
                                            contentDescription = stringResource(Res.string.archive_action),
                                        )
                                }
                            )

                            HorizontalDivider(modifier = Modifier.padding(8.dp))
                        }

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(Res.string.update_color)
                                )
                            },
                            enabled = !selectedEntries.isNullOrEmpty() && calendar.canWriteContent(),
                            onClick = { onAction(ListAction.OnShowUpdateColorOfSelectedBottomSheet(true)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Palette,
                                    contentDescription = stringResource(Res.string.update_color)
                                )
                            }
                        )

                        DropdownMenuItem(
                            text = {
                                Text(text = stringResource(Res.string.update_category))
                            },
                            enabled = !selectedEntries.isNullOrEmpty() && calendar.canWriteContent(),
                            onClick = { onAction(ListAction.OnShowUpdateCategoryOfSelectedBottomSheet(true)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Label,
                                    contentDescription = stringResource(Res.string.update_category)
                                )
                            }
                        )

                        HorizontalDivider(modifier = Modifier.padding(8.dp))

                        DropdownMenuItem(
                            text = {
                                Text(text = stringResource(Res.string.move))
                            },
                            enabled = !selectedEntries.isNullOrEmpty() && calendar.canWriteContent(),
                            onClick = { onAction(ListAction.OnShowMoveOrCopySelectedItemsDialog(MoveOrCopyMode.MOVE)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                                    contentDescription = stringResource(Res.string.move)
                                )
                            }
                        )

                        DropdownMenuItem(
                            text = {
                                Text(text = stringResource(Res.string.copy))
                            },
                            // no write access needed: copying out of a read-only collection is allowed
                            enabled = !selectedEntries.isNullOrEmpty(),
                            onClick = { onAction(ListAction.OnShowMoveOrCopySelectedItemsDialog(MoveOrCopyMode.COPY)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.FileCopy,
                                    contentDescription = stringResource(Res.string.copy)
                                )
                            }
                        )

                        HorizontalDivider(modifier = Modifier.padding(8.dp))

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(Res.string.delete_selected),
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            enabled = !selectedEntries.isNullOrEmpty() && calendar.canWriteContent(),
                            onClick = { onAction(ListAction.OnShowDeleteSelectedItemsDialog(true)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(Res.string.delete_selected),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        )
                    }
                }
            }
        },
        modifier = modifier
    )
}


@Preview
@Composable
private fun ListTopBar_Journal_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {

        ListTopBar(
            state = ListState(
                calendar = Calendar.getCalendarForPreview().copy(displayName = "Personal Journals"),
                listSortedBy = ListSortedBy.CREATED,
                listSortedByAscending = true,
                listLayout = ListLayout.LIST,
                multiselectItems = null,
                listFilterCriteria = ListFilterCriteria(hideCompletedTasks = true)
            ),
            onAction = {},
            spectacledVariant = SpectacledVariant.JOURNALS,
        )
    }
}


@Preview
@Composable
private fun ListTopBar_Notes_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.NOTES) {

        ListTopBar(
            state = ListState(
                calendar = Calendar.getCalendarForPreview().copy(displayName = "Personal Notes"),
                listSortedBy = ListSortedBy.CREATED,
                listSortedByAscending = true,
                listLayout = ListLayout.STAGGERED_GRID,
                multiselectItems = null,
                listFilterCriteria = ListFilterCriteria()
            ),
            onAction = {},
            spectacledVariant = SpectacledVariant.NOTES
        )
    }
}

@Preview
@Composable
private fun ListTopBar_Tasks_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {

        ListTopBar(
            state = ListState(
                calendar = Calendar.getCalendarForPreview().copy(displayName = "Personal Tasks"),
                listSortedBy = ListSortedBy.DRAGANDDROP,
                listSortedByAscending = true,
                listLayout = ListLayout.LIST,
                multiselectItems = null,
                listFilterCriteria = ListFilterCriteria()
            ),
            onAction = {},
            spectacledVariant = SpectacledVariant.TASKS
        )
    }
}


@Preview
@Composable
private fun ListTopBar_blue_Preview() {
    MaterialTheme(colorScheme = dynamicColorScheme(Color.Blue, false)) {

        ListTopBar(
            state = ListState(
                calendar = Calendar.getCalendarForPreview()
                    .copy(displayName = "This is a very long folder name that shouldn't cause troubles"),
                listSortedBy = ListSortedBy.CREATED,
                listSortedByAscending = true,
                listLayout = ListLayout.STAGGERED_GRID,
                multiselectItems = null,
                listFilterCriteria = ListFilterCriteria(searchQuery = "")
            ),
            onAction = {},
            spectacledVariant = SpectacledVariant.NOTES
        )
    }
}


@Preview
@Composable
private fun ListTopBar_Journals_Multiselect_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {

        ListTopBar(
            state = ListState(
                calendar = Calendar.getCalendarForPreview().copy(displayName = "Personal Notes"),
                listSortedBy = ListSortedBy.CREATED,
                listSortedByAscending = true,
                listLayout = ListLayout.LIST,
                multiselectItems = listOf(1, 2, 3),
                listFilterCriteria = ListFilterCriteria()
            ),
            onAction = {},
            spectacledVariant = SpectacledVariant.JOURNALS
        )
    }
}

@Preview
@Composable
private fun ListTopBar_Notes_Multiselect_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.NOTES) {

        ListTopBar(
            state = ListState(
                calendar = Calendar.getCalendarForPreview().copy(displayName = "Personal Notes"),
                listSortedBy = ListSortedBy.CREATED,
                listSortedByAscending = true,
                listLayout = ListLayout.LIST,
                multiselectItems = listOf(1, 2, 3),
                listFilterCriteria = ListFilterCriteria()
            ),
            onAction = {},
            spectacledVariant = SpectacledVariant.NOTES
        )
    }
}

@Preview
@Composable
private fun ListTopBar_Tasks_Multiselect_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {

        ListTopBar(
            state = ListState(
                calendar = Calendar.getCalendarForPreview().copy(displayName = "Personal Notes"),
                listSortedBy = ListSortedBy.CREATED,
                listSortedByAscending = true,
                listLayout = ListLayout.LIST,
                multiselectItems = listOf(1, 2, 3),
                listFilterCriteria = ListFilterCriteria()
            ),
            onAction = {},
            spectacledVariant = SpectacledVariant.TASKS
        )
    }
}


@Preview
@Composable
private fun ListTopBar_sync_in_progress_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {

        ListTopBar(
            state = ListState(
                calendar = Calendar.getCalendarForPreview().copy(
                    displayName = "This is a very long folder name that shouldn't cause troubles",
                    calendarSyncStatus = CalendarSyncStatus(CalendarSyncStatusType.IN_PROGRESS)
                ),
                listSortedBy = ListSortedBy.CREATED,
                listSortedByAscending = true,
                listLayout = ListLayout.STAGGERED_GRID,
                multiselectItems = null,
                listFilterCriteria = ListFilterCriteria()
            ),
            onAction = {},
            spectacledVariant = SpectacledVariant.TASKS
        )
    }
}

