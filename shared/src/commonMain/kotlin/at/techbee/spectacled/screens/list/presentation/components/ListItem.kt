package at.techbee.spectacled.screens.list.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.screens.core.IcsDateTimeFormat
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.domain.Status
import at.techbee.spectacled.screens.core.domain.SyncState
import at.techbee.spectacled.screens.core.formatLocalized
import at.techbee.spectacled.screens.core.getPlatform
import at.techbee.spectacled.screens.core.presentation.MarkdownTransformation
import at.techbee.spectacled.screens.core.presentation.components.SpecialRoundedCard
import at.techbee.spectacled.theme.getColorSchemeForSeedColor
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.category
import spectacled.shared.generated.resources.delete
import spectacled.shared.generated.resources.sync_conflict_detected
import spectacled.shared.generated.resources.time

@Composable
fun ListItem(
    icalEntry: IcalEntry,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSwipeToDelete: () -> Unit,
    deletePending: Boolean,
    allowEditing: Boolean,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource? = null,
    isFirst: Boolean = true,
    isLast: Boolean = true,
    overrideTopRoundedCornerSize: Dp? = null,
    overrideBottomRoundedCornerSize: Dp? = null,
    showDayBlock: Boolean = false,
    isHighlighted: Boolean = false,
    dragHandle: @Composable (() -> Unit) = { }

) {

    val hapticFeedback = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState()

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

        Row(modifier = modifier) {
            if (icalEntry.isJournal()) {
                if (icalEntry.dtStart != null && showDayBlock)
                    DayBlock(
                        icsDateTime = icalEntry.dtStart,
                        modifier = Modifier.padding(8.dp).width(28.dp)
                    )
                else
                    Spacer(modifier = Modifier.padding(8.dp).width(28.dp))
            }

            SwipeToDismissBox(
                state = dismissState,
                gesturesEnabled = allowEditing && getPlatform().platform.isMobile,
                backgroundContent = {
                    // Background color or icon revealed during the swipe
                    if(!icalEntry.syncState.isDeletedState()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 16.dp),
                            contentAlignment = if(dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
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

                    SpecialRoundedCard(
                        isFirst = isFirst,
                        isLast = isLast,
                        isSelected = isSelected,
                        isHighlighted = isHighlighted,
                        interactionSource = interactionSource,
                        onClick = {},
                        overrideTopRoundedCornerSize = overrideTopRoundedCornerSize,
                        overrideBottomRoundedCornerSize = overrideBottomRoundedCornerSize
                    ) {

                        Box(
                            modifier = Modifier
                                .combinedClickable(
                                    onClick = { onClick() },
                                    onLongClick = {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongClick()
                                    }
                                )
                                .padding(8.dp)
                                .fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // workaround to ensure minimum height while having a proper ripple effect on click but also to have the same height as when the drag handle is visible
                                Spacer(modifier = Modifier.width(0.dp).height(48.dp))
                                dragHandle()

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {

                                    if (icalEntry.summary?.isBlank() == false)
                                        Text(
                                            text = MarkdownTransformation(LocalContentColor.current, scaleHeadings = false).formatAnnotatedString(icalEntry.summary),
                                            style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Content),
                                            textDecoration = if (icalEntry.status == Status.CANCELLED) TextDecoration.LineThrough else null,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )


                                    if (icalEntry.description?.isBlank() == false)
                                        Text(
                                            text = MarkdownTransformation(LocalContentColor.current, scaleHeadings = false).formatAnnotatedString(icalEntry.description),
                                            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                                            textDecoration = if (icalEntry.status == Status.CANCELLED) TextDecoration.LineThrough else null,
                                            maxLines = 5,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.fillMaxWidth()//.padding(top = 8.dp)
                                    ) {

                                        icalEntry.dtStart?.let {
                                            if (it.isDateOnly)
                                                return@let

                                            MetaInfoCard(
                                                icon = Icons.Outlined.Schedule,
                                                iconContentDescription = stringResource(Res.string.time),
                                                text = it.formatLocalized(IcsDateTimeFormat.TIME)
                                            )
                                        }

                                        if (icalEntry.status in listOf(Status.CANCELLED, Status.DRAFT)) {
                                            MetaInfoCard(
                                                icon = null,
                                                iconContentDescription = null,
                                                text = stringResource(icalEntry.status?.stringRes ?: Status.FINAL.stringRes)
                                            )
                                        }

                                        icalEntry.categoriesWithoutPinned.forEach { category ->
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
                            }
                        }
                    }
                },
                onDismiss = onDismiss
            )
        }
    }
}


@Preview
@Composable
private fun ListItem_first_Preview() {
    ListItem(
        icalEntry = IcalEntry.getSampleIcalEntry(),
        isFirst = true,
        isLast = false,
        isSelected = false,
        onClick = {},
        onLongClick = {},
        onSwipeToDelete = {},
        deletePending = false,
        allowEditing = true
    )
}

@Preview
@Composable
private fun ListItem_last_Preview_with_color() {
    ListItem(
        icalEntry = IcalEntry.getSampleIcalEntry().copy(color = Color.Green),
        isFirst = false,
        isLast = true,
        isSelected = true,
        onClick = {},
        onLongClick = {},
        onSwipeToDelete = {},
        deletePending = false,
        allowEditing = true
    )
}


@Preview
@Composable
private fun ListItem_first_and_last_Preview_with_color() {
    ListItem(
        icalEntry = IcalEntry.getSampleIcalEntry(),
        isFirst = true,
        isLast = true,
        isSelected = false,
        onClick = {},
        onLongClick = {},
        onSwipeToDelete = {},
        deletePending = false,
        allowEditing = true
    )
}

@Preview
@Composable
private fun ListItem_middle_Preview_with_color() {
    ListItem(
        icalEntry = IcalEntry.getSampleIcalEntry().copy(syncState = SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_DELETED),
        isFirst = false,
        isLast = false,
        isSelected = false,
        onClick = {},
        onLongClick = {},
        onSwipeToDelete = {},
        deletePending = false,
        allowEditing = true
    )
}

@Preview
@Composable
private fun ListItem_middle_Preview_no_summary_and_description() {
    ListItem(
        icalEntry = IcalEntry.getSampleIcalEntry().copy(summary = null, description = null),
        isFirst = false,
        isLast = false,
        isSelected = true,
        onClick = {},
        onLongClick = {},
        onSwipeToDelete = {},
        dragHandle = {
            IconButton(
                onClick = {}
            ) {
                Icon(Icons.Outlined.DragIndicator, null)
            }
        },
        deletePending = false,
        allowEditing = true
    )
}

@Preview
@Composable
private fun ListItem_withTime_Preview() {
    ListItem(
        icalEntry = IcalEntry.getSampleJournal(),
        isFirst = true,
        isLast = false,
        isSelected = false,
        onClick = {},
        onLongClick = {},
        onSwipeToDelete = {},
        showDayBlock = true,
        deletePending = false,
        allowEditing = true
    )
}

@Preview
@Composable
private fun ListItem_Task_with_dtstart_Preview() {
    ListItem(
        icalEntry = IcalEntry.getSampleTask().copy(status = Status.CANCELLED),
        isFirst = true,
        isLast = false,
        isSelected = false,
        onClick = {},
        onLongClick = {},
        onSwipeToDelete = {},
        showDayBlock = false,
        deletePending = false,
        allowEditing = true
    )
}

@Preview
@Composable
private fun ListItem_RTL_Mix_Preview() {
    ListItem(
        icalEntry = IcalEntry.getSampleIcalEntry().copy(
            summary = "This is latin\n" +
                    "عندما يريد العالم أن يتكلّم ، فهو يتحدّث بلغة يونيكود\n" +
                    "and latin again\n",
            description = "This is latin\n" +
                    "عندما يريد العالم أن يتكلّم ، فهو يتحدّث بلغة يونيكود\n" +
                    "and latin again\n",
        ),
        isFirst = false,
        isLast = false,
        isSelected = false,
        onClick = {},
        onLongClick = {},
        onSwipeToDelete = {},
        deletePending = false,
        allowEditing = true
    )
}





