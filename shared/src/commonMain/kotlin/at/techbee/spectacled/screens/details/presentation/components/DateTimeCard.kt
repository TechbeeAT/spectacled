package at.techbee.spectacled.screens.details.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.MoreTime
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.screens.core.IcsDateTimeFormat
import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import at.techbee.spectacled.screens.core.formatLocalized
import at.techbee.spectacled.screens.core.presentation.components.DatePickerBottomSheet
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.add_date
import spectacled.shared.generated.resources.add_time
import spectacled.shared.generated.resources.date
import spectacled.shared.generated.resources.time
import kotlin.time.Instant

@Composable
fun DateTimeCard(
    icsDateTime: IcsDateTime?,
    enabled: Boolean,
    allowNoDate: Boolean,
    initializeWithDateOnly: Boolean,
    suggestedTimezones: List<TimeZone>,
    onIcsDateTimeUpdated: (IcsDateTime?) -> Unit,
    modifier: Modifier = Modifier,
    headerText: String? = null,
    selectableDates: SelectableDates = DatePickerDefaults.AllDates,
    initialIcsDateTime: IcsDateTime? = null   // what the date picker starts with when there is no date yet
) {

    var showDatePickerBottomSheet by remember { mutableStateOf(false) }
    var showTimePickerBottomSheet by remember { mutableStateOf(false) }
    val deviceTimeZone = remember { TimeZoneContext.System.currentTimeZone() }

    val buttonColors = ButtonDefaults.textButtonColors()

    if (showDatePickerBottomSheet) {
        DatePickerBottomSheet(
            icsDateTime = icsDateTime
                ?: initialIcsDateTime
                ?: if (initializeWithDateOnly) IcsDateTime.today() else IcsDateTime.todayAtStartOfDay(),
            allowNoDate = allowNoDate,
            selectableDates = selectableDates,
            allowMoveToTime = true,
            setDateOnOpen = icsDateTime == null,   // a new date is set right away, an existing one only when another day is picked
            onDateSelected = {
                if (it == null || selectableDates.isSelectableDate(it.toDatePickerMillis()))
                    onIcsDateTimeUpdated(it)
            },
            onDismiss = { showDatePickerBottomSheet = false },
            onEditTime = {
                // the time sheet needs a date; if none could be set (e.g. today isn't selectable),
                // stay here rather than leaving a time sheet pending that pops up later
                if (icsDateTime != null) {
                    showDatePickerBottomSheet = false
                    showTimePickerBottomSheet = true
                }
            }
        )
    }

    if (showTimePickerBottomSheet && icsDateTime != null) {
        TimePickerBottomSheet(
            icsDateTime = icsDateTime,
            suggestedTimezones = suggestedTimezones,
            onTimeUpdated = { onIcsDateTimeUpdated(it) },
            onDismiss = { showTimePickerBottomSheet = false },
            onEditDate = {
                showTimePickerBottomSheet = false
                showDatePickerBottomSheet = true
            }
        )
    }

    ElevatedCard(
        modifier = modifier
    ) {

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {

            Button(
                onClick = { showDatePickerBottomSheet = true },
                enabled = enabled,
                colors = buttonColors
            ) {
                Text(
                    text = headerText ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.rotate(270f)
                )
                Crossfade(icsDateTime != null) { datePresent ->
                    if (datePresent) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = stringResource(Res.string.date)
                            )
                            icsDateTime?.let { Text(it.formatLocalized(IcsDateTimeFormat.DATE)) }
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.EditCalendar,
                            contentDescription = stringResource(Res.string.add_date)
                        )
                    }
                }
            }

            AnimatedVisibility(icsDateTime != null) {
                VerticalDivider(modifier = Modifier.height(24.dp).padding(horizontal = 2.dp))
            }

            AnimatedVisibility(icsDateTime != null) {

                TextButton(
                    onClick = { showTimePickerBottomSheet = true },
                    enabled = enabled,
                    colors = buttonColors
                ) {

                    Crossfade(icsDateTime?.isDateOnly == false) { timePresent ->

                        if (timePresent) {

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = stringResource(Res.string.time)
                                )

                                Column {
                                    AnimatedVisibility(icsDateTime?.timeZone != null) {
                                        Text(
                                            text = icsDateTime?.timeZone?.id ?: "",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.StartEllipsis
                                        )
                                    }
                                    icsDateTime?.let {
                                        Text(icsDateTime.formatLocalized(IcsDateTimeFormat.TIME))
                                    }

                                    AnimatedVisibility(icsDateTime?.timeZone != null && icsDateTime.timeZone != deviceTimeZone) {

                                        Row(verticalAlignment = Alignment.CenterVertically) {

                                            val localIcsDateTime = icsDateTime?.copy(timeZone = deviceTimeZone) ?: return@AnimatedVisibility
                                            val dayShift =
                                                icsDateTime.toLocalDateTime().date.daysUntil(localIcsDateTime.toLocalDateTime().date)

                                            Text(
                                                text = "Local: " + localIcsDateTime.formatLocalized(IcsDateTimeFormat.TIME),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Text(
                                                text = when {
                                                    dayShift > 0 -> " (+$dayShift)"
                                                    dayShift < 0 -> " ($dayShift)"   // Int already carries the minus sign
                                                    else -> ""
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }

                        } else {
                            Icon(
                                imageVector = Icons.Outlined.MoreTime,
                                contentDescription = stringResource(Res.string.add_time)
                            )
                        }
                    }
                }
            }
        }
    }
}


@Preview
@Composable
private fun DateTimeCard_no_date_Preview() {
    DateTimeCard(
        icsDateTime = null,
        enabled = true,
        allowNoDate = true,
        initializeWithDateOnly = false,
        suggestedTimezones = emptyList(),
        onIcsDateTimeUpdated = {}
    )
}

@Preview
@Composable
private fun DateTimeCard_date_only_Preview() {
    DateTimeCard(
        icsDateTime = IcsDateTime.today(),
        enabled = true,
        allowNoDate = true,
        initializeWithDateOnly = false,
        suggestedTimezones = emptyList(),
        onIcsDateTimeUpdated = {}
    )
}

@Preview
@Composable
private fun DDateTimeCard_date_time_Preview() {
    DateTimeCard(
        icsDateTime = IcsDateTime.nowFloating(),
        enabled = true,
        allowNoDate = true,
        initializeWithDateOnly = false,
        suggestedTimezones = emptyList(),
        onIcsDateTimeUpdated = {},
        headerText = "Due"
    )
}

@Preview
@Composable
private fun DateTimeCard_with_timezone_Preview() {
    DateTimeCard(
        icsDateTime = IcsDateTime.nowInZone(TimeZoneContext.System.get(TimeZoneContext.System.availableZoneIds().first())),
        enabled = true,
        allowNoDate = true,
        initializeWithDateOnly = false,
        suggestedTimezones = emptyList(),
        onIcsDateTimeUpdated = {}
    )
}

@Preview
@Composable
private fun DateTimeCard_with_dayshift_Preview() { // dayshift depends on local timezone, works for Vienna
    DateTimeCard(
        icsDateTime = IcsDateTime(Instant.fromEpochMilliseconds(1789174800000), false, TimeZoneContext.System.get("Pacific/Honolulu")),
        enabled = true,
        allowNoDate = true,
        initializeWithDateOnly = false,
        suggestedTimezones = emptyList(),
        onIcsDateTimeUpdated = {}
    )
}



