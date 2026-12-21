package at.techbee.spectacled.screens.list.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.ElevatedFilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.IcsDateTimeFormat
import at.techbee.spectacled.screens.core.domain.CalendarComponent
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.domain.Status
import at.techbee.spectacled.screens.core.domain.SyncState
import at.techbee.spectacled.screens.core.formatLocalized
import at.techbee.spectacled.screens.core.getPlatform
import at.techbee.spectacled.screens.core.presentation.MarkdownTransformation
import at.techbee.spectacled.screens.core.presentation.components.rememberHighlightBorder
import at.techbee.spectacled.theme.AppTheme
import at.techbee.spectacled.theme.getColorSchemeForSeedColor
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.category
import spectacled.shared.generated.resources.date_due
import spectacled.shared.generated.resources.date_start
import spectacled.shared.generated.resources.delete
import spectacled.shared.generated.resources.sync_conflict_detected

@Composable
fun TaskListItem(
    icalEntry: IcalEntry,
    isSelected: Boolean,
    allowEditing: Boolean,
    deletePending: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleProgress: () -> Unit,
    onSwipeToDelete: () -> Unit,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    dragHandle: @Composable (() -> Unit) = { }
) {

    val hapticFeedback = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    val dismissState = rememberSwipeToDismissBoxState()

    val hasMetaInfo = icalEntry.dtStart != null ||
            icalEntry.due != null ||
            icalEntry.status in listOf(Status.CANCELLED, Status.DRAFT) ||
            icalEntry.categories.isNotEmpty() ||
            icalEntry.syncState.isConflictState()

    LaunchedEffect(deletePending) {
        if(!deletePending)
            dismissState.reset()
    }

    // SwipeToDismissBox re-runs onDismiss whenever the lambda instance changes while the box is still
    // dismissed. Keep the instance stable so a recomposition of the caller can't re-trigger the deletion.
    val currentOnSwipeToDelete by rememberUpdatedState(onSwipeToDelete)
    val onDismiss: (SwipeToDismissBoxValue) -> Unit = remember {
        { direction: SwipeToDismissBoxValue -> if (direction != SwipeToDismissBoxValue.Settled) currentOnSwipeToDelete() }
    }

    MaterialTheme(colorScheme = getColorSchemeForSeedColor(icalEntry.color)) {

        SwipeToDismissBox(
            state = dismissState,
            gesturesEnabled = allowEditing && getPlatform().platform.isMobile,
            backgroundContent = {
                // Background color or icon revealed during the swipe
                if(!icalEntry.syncState.isDeletedState()) {
                    Box(
                        modifier = modifier
                            .fillMaxSize()
                            .background(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 16.dp),
                        contentAlignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(Res.string.delete),
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            },
            content = {
                ElevatedFilterChip(
                    border = rememberHighlightBorder(isHighlighted),
                    modifier = modifier,
                    interactionSource = interactionSource,
                    leadingIcon = { dragHandle() },
                    trailingIcon = {
                        TriStateCheckbox(
                            enabled = allowEditing && !icalEntry.syncState.isDeletedState() && !icalEntry.isProgressLocked(),
                            state = icalEntry.getProgressTriState(),
                            onClick = {
                                onToggleProgress()
                            })
                    },
                    label = {

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(vertical = 4.dp)
                                .combinedClickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = onClick,
                                    onLongClick = {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongClick()
                                    }
                                )

                        ) {

                            if (icalEntry.summary?.isBlank() == false)
                                Text(
                                    text = MarkdownTransformation(LocalContentColor.current, scaleHeadings = false).formatAnnotatedString(icalEntry.summary),
                                    style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Content),
                                    textDecoration = if (icalEntry.status == Status.CANCELLED) TextDecoration.LineThrough else null,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )


                            if (icalEntry.description?.isBlank() == false)
                                Text(
                                    text = MarkdownTransformation(LocalContentColor.current, scaleHeadings = false).formatAnnotatedString(icalEntry.description),
                                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                                    textDecoration = if (icalEntry.status == Status.CANCELLED) TextDecoration.LineThrough else null,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )

                            if(hasMetaInfo) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                ) {

                                    icalEntry.dtStart?.let {
                                        MetaInfoCard(
                                            icon = Icons.Outlined.CalendarToday,
                                            iconContentDescription = stringResource(Res.string.date_start),
                                            text = stringResource(Res.string.date_start) + " " + it.formatLocalized(if (it.isDateOnly) IcsDateTimeFormat.DATE else IcsDateTimeFormat.DATE_TIME)
                                        )
                                    }

                                    icalEntry.due?.let {
                                        MetaInfoCard(
                                            icon = Icons.Outlined.CalendarToday,
                                            iconContentDescription = stringResource(Res.string.date_due),
                                            text = stringResource(Res.string.date_due) + " " + it.formatLocalized(if (it.isDateOnly) IcsDateTimeFormat.DATE else IcsDateTimeFormat.DATE_TIME)
                                        )
                                    }

                                    if (icalEntry.status in listOf(Status.CANCELLED, Status.DRAFT)) {
                                        MetaInfoCard(
                                            icon = null,
                                            iconContentDescription = null,
                                            text = stringResource(icalEntry.status?.stringRes ?: Status.FINAL.stringRes)
                                        )
                                    }

                                    icalEntry.categories.forEach { category ->
                                        MetaInfoCard(
                                            icon = Icons.AutoMirrored.Outlined.Label,
                                            iconContentDescription = stringResource(Res.string.category),
                                            text = category,
                                            modifier = Modifier.widthIn(max = 72.dp)
                                        )
                                    }

                                    AnimatedVisibility(icalEntry.syncState.isConflictState()) {
                                        MetaInfoCard(
                                            icon = Icons.Outlined.SyncProblem,
                                            iconContentDescription = stringResource(Res.string.sync_conflict_detected),
                                            text = null
                                        )
                                    }
                                }
                            }

                            val attachmentsWithPreviews = icalEntry.attachments.filter { it.isSVG() || it.isImage() }
                            if(attachmentsWithPreviews.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxWidth().padding(8.dp)
                                ) {
                                    attachmentsWithPreviews.forEach {
                                        AttachmentPreview(
                                            attachment = it,
                                            modifier = Modifier.height(150.dp).width(100.dp)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    selected = isSelected,
                    onClick = { /* Handled by internal Column */ }
                )
            },
            onDismiss = onDismiss
        )
    }
}


@Preview
@Composable
private fun TaskListItem_first_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {
        TaskListItem(
            icalEntry = IcalEntry.getSampleIcalEntry(),
            isSelected = false,
            allowEditing = true,
            deletePending = false,
            onClick = {},
            onLongClick = {},
            onToggleProgress = {},
            onSwipeToDelete = {}
        )
    }
}


@Preview
@Composable
private fun TaskListItem_colored_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {
        MaterialTheme(getColorSchemeForSeedColor(Color.Yellow)) {

            TaskListItem(
                icalEntry = IcalEntry.getSampleIcalEntry(),
                isSelected = false,
                allowEditing = true,
                deletePending = false,
                onClick = {},
                onLongClick = {},
                onToggleProgress = {},
                onSwipeToDelete = {}
            )
        }
    }
}


@Preview
@Composable
private fun TaskListItem_drag_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {
        TaskListItem(
            icalEntry = IcalEntry.getSampleIcalEntry(),
            isSelected = false,
            allowEditing = true,
            deletePending = false,
            onClick = {},
            onLongClick = {},
            dragHandle = {
                IconButton(
                    onClick = {}
                ) {
                    Icon(Icons.Outlined.DragIndicator, null)
                }
            },
            onToggleProgress = {},
            onSwipeToDelete = {}
        )
    }
}

@Preview
@Composable
private fun TaskListItem_drag_short_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {
        TaskListItem(
            icalEntry = IcalEntry(
                calendarComponent = CalendarComponent.VTODO,
                summary = "short summary",
                status = Status.CANCELLED,
                syncState = SyncState.LOCAL_DELETED
            ),
            isSelected = false,
            allowEditing = false,
            deletePending = false,
            onClick = {},
            onLongClick = {},
            dragHandle = {
                IconButton(
                    onClick = {}
                ) {
                    Icon(Icons.Outlined.DragIndicator, null)
                }
            },
            onToggleProgress = {},
            onSwipeToDelete = {}
        )
    }
}

@Preview
@Composable
private fun TaskListItem_single_line_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {
        TaskListItem(
            icalEntry = IcalEntry(
                calendarComponent = CalendarComponent.VTODO,
                summary = "short line",
            ),
            isSelected = false,
            allowEditing = false,
            deletePending = false,
            onClick = {},
            onLongClick = {},
            dragHandle = {
                IconButton(
                    onClick = {}
                ) {
                    Icon(Icons.Outlined.DragIndicator, null)
                }
            },
            onToggleProgress = {},
            onSwipeToDelete = {}
        )
    }
}
