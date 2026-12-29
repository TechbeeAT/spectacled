package at.techbee.spectacled.screens.details.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import at.techbee.spectacled.screens.core.presentation.components.BottomSheetWithMenu
import at.techbee.spectacled.theme.AppTheme
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.done
import spectacled.shared.generated.resources.edit_date
import spectacled.shared.generated.resources.no_time
import spectacled.shared.generated.resources.no_timezone
import spectacled.shared.generated.resources.timezone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerBottomSheet(
    icsDateTime: IcsDateTime,
    suggestedTimezones: List<TimeZone> = emptyList(),
    onTimeUpdated: (IcsDateTime) -> Unit,
    onDismiss: () -> Unit,
    onEditDate: () -> Unit
) {

    val localDateTime = icsDateTime.toLocalDateTime()

    val timePickerState = rememberTimePickerState(
        localDateTime.hour,
        localDateTime.minute
    )
    var showTimezoneDropdown by mutableStateOf(false)

    // rememberTimePickerState() seeds hour/minute from the entry's current time, and
    // LaunchedEffect runs immediately on first composition - without this guard, just opening
    // the sheet (without touching the picker) would fire onTimeUpdated with that seeded value.
    var hasHandledInitialTime by remember { mutableStateOf(false) }

    // The picker reports every value on the way (dragging the dial, typing the hour digit by
    // digit). Handing each of them over would let a value passed on the way move the other date of
    // a task (see keepStartBeforeDue), so the time is kept here and handed over once, when the
    // sheet closes.
    var pendingTime by remember { mutableStateOf<IcsDateTime?>(null) }
    val currentOnTimeUpdated by rememberUpdatedState(onTimeUpdated)
    val commitPendingTime = {
        pendingTime?.let {
            pendingTime = null
            currentOnTimeUpdated(it)
        }
    }
    // also when the sheet leaves the screen without being dismissed (e.g. navigating away)
    DisposableEffect(Unit) { onDispose { commitPendingTime() } }

    LaunchedEffect(timePickerState.minute, timePickerState.hour) {
        if (!hasHandledInitialTime) {
            hasHandledInitialTime = true
            return@LaunchedEffect
        }
        val newLocalDateTime = LocalDateTime(
            year = localDateTime.year,
            month = localDateTime.month,
            day = localDateTime.day,
            hour = timePickerState.hour,
            minute = timePickerState.minute
        )
        val newInstant = newLocalDateTime.toInstant(icsDateTime.timeZone ?: TimeZone.UTC)
        pendingTime = icsDateTime.copy(instant = newInstant, isDateOnly = false)
    }

    BottomSheetWithMenu(
        onDismiss = {
            commitPendingTime()
            onDismiss()
        },
        menuActionRight = {
            TextButton(
                onClick = {
                    commitPendingTime()
                    onDismiss()
                }
            ) {
                Text(stringResource(Res.string.done))
            }
        },
        menuActionLeft = { TextButton(onClick = {
            val newInstant = localDateTime.date.atStartOfDayIn(TimeZone.UTC)

            pendingTime = null   // the time is removed, a time picked before doesn't matter anymore
            onTimeUpdated(
                icsDateTime.copy(
                    instant = newInstant,
                    isDateOnly = true,
                    timeZone = null
                )
            )
            onDismiss()
        }) { Text(stringResource(Res.string.no_time)) } }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        ) {
            TimePicker(timePickerState)

            AssistChip(
                onClick = { showTimezoneDropdown = true },
                label = { Text(icsDateTime.timeZone?.id?: stringResource(Res.string.no_timezone)) },
                leadingIcon = { Icon(Icons.Outlined.Language, stringResource(Res.string.timezone)) },
                trailingIcon = {
                    DropdownMenu(
                        expanded =  showTimezoneDropdown,
                        onDismissRequest = { showTimezoneDropdown = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.no_timezone)) },
                            onClick = {
                                onTimeUpdated((pendingTime ?: icsDateTime).withZone(null)).also { pendingTime = null }
                                showTimezoneDropdown = false
                            },
                            trailingIcon = {
                                if(icsDateTime.timeZone == null)
                                    Icon(Icons.Outlined.Check, null)
                            }
                        )

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 4.dp))

                        if(suggestedTimezones.isNotEmpty()) {
                            suggestedTimezones.forEach { timezone ->
                                DropdownMenuItem(
                                    text = { Text(timezone.id) },
                                    onClick = {
                                        onTimeUpdated((pendingTime ?: icsDateTime).withZone(timezone)).also { pendingTime = null }
                                        showTimezoneDropdown = false
                                    },
                                    trailingIcon = {
                                        if(icsDateTime.timeZone == timezone)
                                            Icon(Icons.Outlined.Check, null)
                                    }
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 4.dp))
                        }

                        TimeZoneContext.System.availableZoneIds().toList().sorted().forEach { timezone ->
                            DropdownMenuItem(
                                text = { Text(timezone) },
                                onClick = {
                                    onTimeUpdated((pendingTime ?: icsDateTime).withZone(TimeZoneContext.System.get(timezone))).also { pendingTime = null }
                                    showTimezoneDropdown = false
                                },
                                trailingIcon = {
                                    if(icsDateTime.timeZone?.id == timezone)
                                        Icon(Icons.Outlined.Check, null)
                                }
                            )
                        }
                    }
                }
            )

            TextButton(
                onClick = {
                    commitPendingTime()   // before the date sheet opens, so it works on the new time
                    onEditDate()
                },
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(8.dp)
                ) {
                    Icon(Icons.Outlined.ChevronLeft, null)
                    Text(stringResource(Res.string.edit_date))
                    Icon(Icons.Outlined.CalendarToday, null)
                }
            }
        }
    }
}



@Preview(showBackground = true)
@Composable
private fun TimePickerBottomSheet_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            TimePickerBottomSheet(
                icsDateTime = IcsDateTime.nowFloating(),
                onTimeUpdated = {},
                onDismiss = {},
                onEditDate = {}
            )
        }
    }
}


