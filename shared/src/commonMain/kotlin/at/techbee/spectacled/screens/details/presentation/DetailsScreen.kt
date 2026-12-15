package at.techbee.spectacled.screens.details.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import at.techbee.spectacled.screens.core.data.ics.RawIcsProperty
import at.techbee.spectacled.screens.core.domain.Attachment
import at.techbee.spectacled.screens.core.domain.CalendarComponent
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.domain.Status
import at.techbee.spectacled.screens.core.presentation.MarkdownListContinuation
import at.techbee.spectacled.screens.core.presentation.MarkdownTransformation
import at.techbee.spectacled.screens.core.presentation.applyMarkdownFormat
import at.techbee.spectacled.screens.core.presentation.applyMarkdownLineFormat
import at.techbee.spectacled.screens.core.presentation.components.WavyHorizontalDivider
import at.techbee.spectacled.screens.details.presentation.components.AlarmCard
import at.techbee.spectacled.screens.details.presentation.components.AlarmPermissionHint
import at.techbee.spectacled.screens.details.presentation.components.AttachmentCard
import at.techbee.spectacled.screens.details.presentation.components.DateTimeCard
import at.techbee.spectacled.screens.details.presentation.components.FormattingBar
import at.techbee.spectacled.screens.details.presentation.components.LocationCard
import at.techbee.spectacled.screens.details.presentation.components.UrlCard
import at.techbee.spectacled.screens.list.presentation.components.MetaInfoCard
import at.techbee.spectacled.screens.list.presentation.components.TaskListItem
import io.ktor.http.Url
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableColumn
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.alarm_exact_alarms_blocked
import spectacled.shared.generated.resources.alarm_notifications_blocked
import spectacled.shared.generated.resources.category
import spectacled.shared.generated.resources.date_due
import spectacled.shared.generated.resources.date_start
import spectacled.shared.generated.resources.description
import spectacled.shared.generated.resources.drag_handle
import spectacled.shared.generated.resources.recurring_entry_read_only_message
import spectacled.shared.generated.resources.recurring_entry_read_only_title
import spectacled.shared.generated.resources.show_deleted_subtasks
import spectacled.shared.generated.resources.summary


@Composable
fun DetailsScreen(
    state: DetailsState,
    onAction: (DetailsAction) -> Unit,
    modifier: Modifier = Modifier,
    onEditorFocusChanged: (Boolean) -> Unit = {},
    notificationsBlocked: Boolean = false,
    onAllowNotifications: () -> Unit = {},
    exactAlarmsBlocked: Boolean = false,
    onAllowExactAlarms: () -> Unit = {}
) {
    // Deliberately not rememberSaveable: focus itself is not restored after process death, so a
    // saved `true` would show the formatting bar and hide the FAB with no keyboard up.
    var summaryIsFocused by remember { mutableStateOf(false) }
    var descriptionIsFocused by remember { mutableStateOf(false) }

    // hide deleted subtasks by default
    var showDeletedSubtasks by remember { mutableStateOf(false) }
    val isEditorFocused = summaryIsFocused || descriptionIsFocused

    // Report whether a text field is being edited so the caller can hide the FAB (if space is short), which would
    // otherwise sit right above the keyboard and cover the field (SwiftUI resizes the view on iOS).
    LaunchedEffect(isEditorFocused) { onEditorFocusChanged(isEditorFocused) }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Take the first back press ourselves while an editor is focused. Letting the system swallow it
    // hides the keyboard without clearing focus, which leaves imeAwarePadding reserving space for a
    // keyboard that is no longer there. Ending the editing session is what the formatting bar's
    // release button and the pull-down gesture already do.
    val editorBackState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(state = editorBackState, isBackEnabled = isEditorFocused) {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val uriHandler = LocalUriHandler.current
    val scrollState = rememberScrollState()

    var summaryLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var descriptionLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    // The editors are driven by TextFieldState (not a plain String) so we know the cursor/selection,
    // which the formatting bar needs. The domain state stays a String. Each effect restarts whenever
    // the domain text changes: it re-seeds the field only if the incoming text actually differs
    // (external loads, AI processing, copy, undo) — never on our own keystrokes, so the caret is not
    // reset mid-typing — and then forwards every edit (typing and the formatting bar) to the domain.
    // Text equal to the domain value (the initial value, or the re-seed itself) is not sent back.
    // Known race (accepted for now): a keystroke landing between a domain update and this effect's
    // restart is undone by the re-seed. If "characters vanish when typing fast" is ever reported, let
    // the ViewModel signal explicit text replacements (load, undo/redo, AI, copy) instead of comparing.
    val summaryState = rememberTextFieldState(state.icalEntry.summary ?: "")
    LaunchedEffect(state.icalEntry.summary) {
        val incoming = state.icalEntry.summary ?: ""
        if (incoming != summaryState.text.toString()) summaryState.setTextAndPlaceCursorAtEnd(incoming)
        snapshotFlow { summaryState.text.toString() }.collect { text ->
            if (text != incoming) onAction(DetailsAction.OnUpdateSummary(text))
        }
    }
    val descriptionState = rememberTextFieldState(state.icalEntry.description ?: "")
    LaunchedEffect(state.icalEntry.description) {
        val incoming = state.icalEntry.description ?: ""
        if (incoming != descriptionState.text.toString()) descriptionState.setTextAndPlaceCursorAtEnd(incoming)
        snapshotFlow { descriptionState.text.toString() }.collect { text ->
            if (text != incoming) onAction(DetailsAction.OnUpdateDescription(text))
        }
    }

    // Keep the editors' cursors visible while editing (see rememberCursorInViewRequester).
    var viewportHeight by remember { mutableIntStateOf(0) }
    val summaryBringIntoViewRequester = rememberCursorInViewRequester(
        isFocused = summaryIsFocused,
        state = summaryState,
        layoutResult = { summaryLayoutResult },
        viewportHeight = { viewportHeight }
    )
    val descriptionBringIntoViewRequester = rememberCursorInViewRequester(
        isFocused = descriptionIsFocused,
        state = descriptionState,
        layoutResult = { descriptionLayoutResult },
        viewportHeight = { viewportHeight }
    )

    val contentColor = LocalContentColor.current
    val linkColor = MaterialTheme.colorScheme.primary
    val markdownTransformation = remember(contentColor, linkColor) {
        MarkdownTransformation(localContentColor = contentColor, linkColor = linkColor)
    }

    // Which editor a formatting-bar tap should act on: the one that was last focused.
    val summaryFocusRequester = remember { FocusRequester() }
    val descriptionFocusRequester = remember { FocusRequester() }
    var lastFocusedField by remember { mutableStateOf<EditorField?>(null) }

    // removes the keyboard when user scrolls to the top
    val nestedScrollConnection = remember(scrollState, focusManager, keyboardController) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // available.y > 0 means pulling DOWN.
                // If we are at the top (scrollState.value <= 0) and pulling more down
                if (available.y > 0 && scrollState.value <= 0) {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
                return Offset.Zero
            }
        }
    }


    // The formatting bar sits below the scrolling content rather than on top of it, so the scroll
    // viewport ends at the bar's top edge and anything brought into view lands above the bar.
    Column(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                // Measured before verticalScroll, so this is the viewport height.
                .onSizeChanged { viewportHeight = it.height }
                .nestedScroll(nestedScrollConnection)
                .verticalScroll(scrollState)
        ) {

            AnimatedVisibility(state.icalEntry.isRecurring()) {
                RecurringReadOnlyBanner(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            }

            if (state.icalEntry.isTask() || state.icalEntry.isJournal()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (state.icalEntry.isJournal()) {
                        DateTimeCard(
                            icsDateTime = state.icalEntry.dtStart,
                            enabled = state.allowEditing(),
                            allowNoDate = false,
                            initializeWithDateOnly = true,
                            suggestedTimezones = state.latestUsedTimezones,
                            onIcsDateTimeUpdated = { onAction(DetailsAction.OnUpdateDtStart(it)) }
                        )

                    } else if (state.icalEntry.isTask()) {
                        DateTimeCard(
                            icsDateTime = state.icalEntry.dtStart,
                            enabled = state.allowEditing(),
                            allowNoDate = true,
                            initializeWithDateOnly = state.icalEntry.due?.isDateOnly != false,  // only when due is NOT date only we initialize with time
                            suggestedTimezones = state.latestUsedTimezones,
                            onIcsDateTimeUpdated = { onAction(DetailsAction.OnUpdateDtStart(it)) },
                            headerText = stringResource(Res.string.date_start),
                            selectableDates = if (state.icalEntry.due == null) DatePickerDefaults.AllDates else object : SelectableDates {
                                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                                    return utcTimeMillis < state.icalEntry.due.toDatePickerMillis()
                                }
                            }
                        )

                        DateTimeCard(
                            icsDateTime = state.icalEntry.due,
                            enabled = state.allowEditing(),
                            allowNoDate = true,
                            initializeWithDateOnly = state.icalEntry.dtStart?.isDateOnly != false,  // only when dtStart is NOT date only we initialize with time
                            suggestedTimezones = state.latestUsedTimezones,
                            onIcsDateTimeUpdated = { onAction(DetailsAction.OnUpdateDue(it)) },
                            headerText = stringResource(Res.string.date_due),
                            selectableDates = if (state.icalEntry.dtStart == null) DatePickerDefaults.AllDates else object :
                                SelectableDates {
                                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                                    return utcTimeMillis > state.icalEntry.dtStart.toDatePickerMillis()
                                }
                            }
                        )
                    }

                    //HorizontalDivider(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 8.dp, end = 8.dp))
                    WavyHorizontalDivider(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                }
            }

            AnimatedVisibility(
                state.icalEntry.categoriesWithoutPinned.isNotEmpty() || state.icalEntry.status in listOf(
                    Status.DRAFT,
                    Status.CANCELLED
                )
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {

                    AnimatedVisibility(state.icalEntry.status in listOf(Status.DRAFT, Status.CANCELLED)) {
                        MetaInfoCard(
                            icon = null,
                            iconContentDescription = null,
                            text = stringResource(state.icalEntry.status?.stringRes ?: Status.DRAFT.stringRes)
                        )
                    }

                    state.icalEntry.categoriesWithoutPinned.sorted().forEach { category ->

                        MetaInfoCard(
                            icon = Icons.AutoMirrored.Outlined.Label,
                            iconContentDescription = stringResource(Res.string.category),
                            text = category,
                            onClick = {
                                if(state.allowEditing())
                                    onAction(DetailsAction.OnShowSheetOrDialog(DetailsSheetOrDialog.CATEGORY_SELECTOR)) }
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth()
            ) {

                BasicTextField(
                    state = summaryState,
                    inputTransformation = MarkdownListContinuation,
                    textStyle = MaterialTheme.typography.headlineMedium.copy(color = LocalContentColor.current, textDirection = TextDirection.Content),
                    enabled = state.allowEditing(),
                    onTextLayout = { getResult -> summaryLayoutResult = getResult() },
                    outputTransformation = markdownTransformation,
                    cursorBrush = SolidColor(LocalContentColor.current),
                    decorator = { innerTextField ->
                        Box {
                            if (summaryState.text.isEmpty()) {
                                Text(
                                    text = stringResource(Res.string.summary),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = LocalContentColor.current.copy(alpha = 0.5f)
                                )
                            }
                            innerTextField()
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = true,
                        keyboardType = KeyboardType.LongMessage,
                        showKeyboardOnFocus = true
                    ),
                    modifier = Modifier
                        .bringIntoViewRequester(summaryBringIntoViewRequester)
                        .focusRequester(summaryFocusRequester)
                        .onFocusChanged {
                            summaryIsFocused = it.isFocused
                            if (it.isFocused) lastFocusedField = EditorField.SUMMARY
                        }
                        .weight(1f)
                        .openLinkOnTap(uriHandler) { summaryLayoutResult }
                )

                if (state.icalEntry.isTask()) {
                    val entryTriState = state.icalEntry.getProgressTriState()
                    TriStateCheckbox(
                        state = entryTriState,
                        enabled = state.allowEditing() && !state.icalEntry.isProgressLocked(),
                        onClick = { onAction(DetailsAction.OnUpdateProgress(if (entryTriState == ToggleableState.On) 0 else 100)) }
                    )
                }
            }

            BasicTextField(
                state = descriptionState,
                inputTransformation = MarkdownListContinuation,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalContentColor.current, textDirection = TextDirection.Content),
                enabled = state.allowEditing(),
                onTextLayout = { getResult -> descriptionLayoutResult = getResult() },
                outputTransformation = markdownTransformation,
                cursorBrush = SolidColor(LocalContentColor.current),
                decorator = { innerTextField ->
                    Box {
                        if (descriptionState.text.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.description),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LocalContentColor.current.copy(alpha = 0.5f)
                            )
                        }
                        innerTextField()
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    autoCorrectEnabled = true,
                    keyboardType = KeyboardType.LongMessage,
                    showKeyboardOnFocus = true
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp)
                    .bringIntoViewRequester(descriptionBringIntoViewRequester)
                    .focusRequester(descriptionFocusRequester)
                    .onFocusChanged {
                        descriptionIsFocused = it.isFocused
                        if (it.isFocused) lastFocusedField = EditorField.DESCRIPTION
                    }
                    .openLinkOnTap(uriHandler) { descriptionLayoutResult }
            )

            AnimatedVisibility(state.icalEntry.url != null) {
                UrlCard(
                    url = state.icalEntry.url ?: Url(""),
                    allowEditing = state.allowEditing(),
                    onClick = onAction,
                    modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth()
                )
            }

            AnimatedVisibility(state.icalEntry.location != null) {
                LocationCard(
                    location = state.icalEntry.location?:"",
                    allowEditing = state.allowEditing(),
                    onClick = onAction,
                    modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth()
                )
            }

            AnimatedVisibility(state.icalEntry.alarms.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    // Without notifications nothing shows at all, so that one comes first; the
                    // exact alarm hint only matters once notifications are allowed.
                    if (state.icalEntry.alarms.any { it.isNotifying() }) {
                        when {
                            notificationsBlocked -> AlarmPermissionHint(
                                text = stringResource(Res.string.alarm_notifications_blocked),
                                onAllow = onAllowNotifications
                            )
                            exactAlarmsBlocked -> AlarmPermissionHint(
                                text = stringResource(Res.string.alarm_exact_alarms_blocked),
                                onAllow = onAllowExactAlarms
                            )
                        }
                    }

                    state.icalEntry.alarms.forEach { alarm ->
                        AlarmCard(
                            alarm = alarm,
                            icalEntry = state.icalEntry,
                            allowEditing = state.allowEditing(),
                            onAction = onAction
                        )
                    }
                }
            }

            AnimatedVisibility(state.icalEntry.attachments.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    state.icalEntry.attachments.forEach { attachment ->
                        AttachmentCard(
                            attachment = attachment,
                            allowEditing = state.allowEditing(),
                            onAction = onAction,
                            isDownloading = state.downloadingAttachmentUids.contains(attachment.uid)
                        )
                    }
                }
            }

            WavyHorizontalDivider(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))

            val sortedSubtasks = state.subtasks.sortedWith(
                compareBy<IcalEntry> { if(it.syncState.isDeletedState()) 1 else 0 }
                    .thenBy { it.orderNo ?: it.created.instant.toEpochMilliseconds() }
            )

            val [deletedSubtasks, activeSortedSubtasks] = sortedSubtasks.partition { it.syncState.isDeletedState() }

            AnimatedVisibility(activeSortedSubtasks.isNotEmpty()) {
                ReorderableColumn(
                    list = activeSortedSubtasks,
                    onSettle = { fromIndex, toIndex ->
                        onAction(
                            DetailsAction.OnPersistOrderNo(
                                activeSortedSubtasks.toMutableList().apply {
                                    add(toIndex, removeAt(fromIndex))
                                }.map { it.id }
                            ))
                    },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) { _, subtask, isDragging ->

                    key(subtask.id) {
                        ReorderableItem {
                            TaskListItem(
                                icalEntry = subtask,
                                isSelected = isDragging,
                                allowEditing = state.allowEditing() && !subtask.isRecurring(),
                                deletePending = state.deleteSubtaskId == subtask.id,
                                onClick = { onAction(DetailsAction.OnNavigateToIcalEntryId(subtask.id)) },
                                onLongClick = {},
                                onToggleProgress = {
                                    onAction(
                                        DetailsAction.OnUpdateSubtaskProgress(
                                            if (subtask.getProgressTriState() == ToggleableState.On) 0L else 100L,
                                            subtask.id
                                        )
                                    )
                                },
                                onSwipeToDelete = {
                                    if(state.allowEditing())
                                        onAction(DetailsAction.OnShowDeleteSubtaskDialog(subtask.id))
                                },
                                dragHandle = {
                                    if(state.allowEditing()) {
                                        IconButton(
                                            onClick = {},
                                            modifier = with(this) {
                                                Modifier.draggableHandle()
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DragIndicator,
                                                contentDescription = stringResource(Res.string.drag_handle)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }


            AnimatedVisibility(!showDeletedSubtasks && deletedSubtasks.isNotEmpty()) {
                TextButton(onClick = { showDeletedSubtasks = true }) {
                    Text(stringResource(Res.string.show_deleted_subtasks))
                }
            }

            AnimatedVisibility(showDeletedSubtasks && deletedSubtasks.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    deletedSubtasks.forEach { deletedSubtask ->
                        TaskListItem(
                            icalEntry = deletedSubtask,
                            isSelected = false,
                            allowEditing = false,
                            deletePending = false,
                            onClick = { onAction(DetailsAction.OnNavigateToIcalEntryId(deletedSubtask.id)) },
                            onLongClick = {},
                            onToggleProgress = {},
                            onSwipeToDelete = {},
                            dragHandle = {
                                IconButton(
                                    onClick = {},
                                    enabled = false
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.RestoreFromTrash,
                                        contentDescription = null
                                    )
                                }
                            }
                        )
                    }
                }
            }

            // Leave room to scroll everything above the FAB.
            Spacer(modifier = Modifier.height(112.dp))
        }

        // Formatting toolbar below the scrolling content, at the bottom of the (IME-inset) area, i.e.
        // just above the software keyboard. Shown only while an editor is focused; a tap applies the
        // format to whichever editor was focused last and hands focus straight back so the
        // keyboard/selection stay. It expands/shrinks (rather than slides) because it takes layout
        // space: the scroll viewport resizes along with it instead of jumping.
        AnimatedVisibility(
            visible = isEditorFocused  && state.allowEditing(),
            enter = expandVertically(expandFrom = Alignment.Top),
            exit = shrinkVertically(shrinkTowards = Alignment.Top)
        ) {
            fun formatFocusedEditor(transform: TextFieldBuffer.() -> Unit) {
                when (lastFocusedField) {
                    EditorField.SUMMARY -> {
                        summaryState.edit(transform)
                        summaryFocusRequester.requestFocus()
                    }
                    EditorField.DESCRIPTION -> {
                        descriptionState.edit(transform)
                        descriptionFocusRequester.requestFocus()
                    }
                    null -> {}
                }
            }

            FormattingBar(
                onFormat = { format -> formatFocusedEditor { applyMarkdownFormat(format) } },
                onLineFormat = { lineFormat -> formatFocusedEditor { applyMarkdownLineFormat(lineFormat) } },
                onReleaseFocus = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                },
                onUndo = { onAction(DetailsAction.OnUndo) },
                allowUndo = state.changeBackstack.size > 1,
                onRedo = { onAction(DetailsAction.OnRedo) },
                allowRedo = state.allowRedo(),
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/**
 * A read-only notice shown at the top of the details screen for entries that belong to a
 * recurring series. The app has no recurrence support, so these entries can't be edited; this
 * banner tells the user why the editing controls are disabled.
 */
@Composable
private fun RecurringReadOnlyBanner(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.EventRepeat,
                contentDescription = null
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(Res.string.recurring_entry_read_only_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(Res.string.recurring_entry_read_only_message),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

/** The two rich-text editors on the details screen; used to route formatting-bar taps. */
private enum class EditorField { SUMMARY, DESCRIPTION }

/**
 * Keeps an editor's cursor visible while it is focused. Apply the returned requester to the text
 * field with [bringIntoViewRequester].
 *
 * The text field scrolls its cursor into view only when the cursor, the selection or the field's
 * own size changes. Tapping a long text does that while the screen is still full height; the
 * keyboard and the formatting bar then shrink the viewport from below, and the scroll container
 * only keeps the field's whole bounds in view, which does nothing for a field taller than the
 * viewport. So the cursor is brought into view whenever it moves, the text is laid out again or the
 * viewport changes size.
 */
@Composable
private fun rememberCursorInViewRequester(
    isFocused: Boolean,
    state: TextFieldState,
    layoutResult: () -> TextLayoutResult?,
    viewportHeight: () -> Int
): BringIntoViewRequester {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(isFocused, state) {
        if (!isFocused) return@LaunchedEffect
        snapshotFlow { Triple(state.selection, layoutResult(), viewportHeight()) }
            .collectLatest { (selection, result, _) ->
                if (result == null) return@collectLatest
                // MarkdownTransformation only adds styles, so text offsets equal layout offsets.
                val cursorOffset = selection.end.coerceIn(0, result.layoutInput.text.length)
                requester.bringIntoView(result.getCursorRect(cursorOffset))
            }
    }
    return requester
}

/**
 * Opens a URL (as found by [MarkdownTransformation.findUrls]) when the user taps directly on it.
 *
 * The tap position is validated against the laid-out text before the link is resolved:
 * [TextLayoutResult.getOffsetForPosition] clamps out-of-bounds positions to the nearest character,
 * so without these guards a tap in the empty area of a tall editor (the description box is at least
 * 200.dp high) would resolve to the trailing character and open the browser instead of just placing
 * the caret — which on iOS sends the app to the background and takes the keyboard with it.
 */
private fun Modifier.openLinkOnTap(
    uriHandler: UriHandler,
    layoutResult: () -> TextLayoutResult?
): Modifier = this.pointerInput(uriHandler) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val position = event.changes.firstOrNull { it.changedToUp() && !it.isConsumed }?.position
                ?: continue
            val result = layoutResult() ?: continue
            val text = result.layoutInput.text
            if (text.isEmpty()) continue

            // The tap has to land inside the text block, and inside the glyph box of the character
            // it resolves to — otherwise it is a tap on empty space, not on a link.
            if (!Rect(Offset.Zero, result.size.toSize()).contains(position)) continue
            val offset = result.getOffsetForPosition(position)
            if (offset !in text.indices) continue
            if (!result.getBoundingBox(offset).contains(position)) continue

            // The state-based editor's OutputTransformation can only add styles, not link
            // annotations, so the URL is resolved from the text itself.
            val url = MarkdownTransformation.findUrls(text.text)
                .firstOrNull { [range, _] -> offset in range }
                ?.second ?: continue

            try {
                uriHandler.openUri(url)
                event.changes.forEach { it.consume() }
            } catch (_: Throwable) {
                // ignore
            }
        }
    }
}


@Preview
@Composable
private fun ListScreen_Preview() {
    DetailsScreen(
        state = DetailsState(
            icalEntry = IcalEntry.getSampleIcalEntry(),
            originalIcalEntry = IcalEntry.getSampleIcalEntry()
        ),
        onAction = {}
    )
}

@Preview
@Composable
private fun ListScreen_recurring_readonly_Preview() {
    DetailsScreen(
        state = DetailsState(
            icalEntry = IcalEntry.getSampleJournal().copy(
                extraProperties = listOf(RawIcsProperty(name = "RRULE", unfoldedLine = "RRULE:FREQ=WEEKLY"))
            ),
            originalIcalEntry = IcalEntry.getSampleIcalEntry()
        ),
        onAction = {},
        modifier = Modifier.fillMaxHeight()
    )
}

@Preview
@Composable
private fun ListScreen_with_dtstart_Preview() {
    DetailsScreen(
        state = DetailsState(
            icalEntry = IcalEntry.getSampleIcalEntry().copy(
                dtStart = IcsDateTime.nowFloating(),
                url = Url("https://spectacled.techbee.at"),
                attachments = listOf(Attachment(fileName = "test.pdf", size = 128000))
            ),
            originalIcalEntry = IcalEntry.getSampleIcalEntry()
        ),
        onAction = {}
    )
}

@Preview
@Composable
private fun ListScreen_with_dtstart_and_timezone_Preview() {
    DetailsScreen(
        state = DetailsState(
            icalEntry = IcalEntry.getSampleJournal().copy(
                dtStart = IcsDateTime.nowInZone(TimeZone.of("Europe/Vienna")),
                status = Status.DRAFT
            ),
            originalIcalEntry = IcalEntry.getSampleIcalEntry()
        ),
        onAction = {},
        modifier = Modifier.fillMaxHeight()
    )
}

@Preview
@Composable
private fun ListScreen_task_Preview() {
    DetailsScreen(
        state = DetailsState(
            icalEntry = IcalEntry.getSampleIcalEntry().copy(
                calendarComponent = CalendarComponent.VTODO,
                dtStart = IcsDateTime.nowInZone(TimeZone.of("Europe/Vienna")),
                status = Status.IN_PROCESS,
                percentComplete = 50
            ),
            originalIcalEntry = IcalEntry.getSampleIcalEntry(),
            subtasks = listOf(
                IcalEntry.getSampleTask(),
                IcalEntry.getSampleTask(),
                IcalEntry.getSampleTask()
            )
        ),
        onAction = {},
        modifier = Modifier.fillMaxHeight()
    )
}


