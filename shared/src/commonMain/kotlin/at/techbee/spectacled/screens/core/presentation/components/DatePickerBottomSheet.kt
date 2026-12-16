package at.techbee.spectacled.screens.core.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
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
import at.techbee.spectacled.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.add_time
import spectacled.shared.generated.resources.done
import spectacled.shared.generated.resources.edit_time
import spectacled.shared.generated.resources.no_date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerBottomSheet(
    icsDateTime: IcsDateTime,
    allowNoDate: Boolean,
    onDateSelected: (IcsDateTime?) -> Unit,
    onDismiss: () -> Unit,
    onEditTime: () -> Unit,
    selectableDates: SelectableDates = DatePickerDefaults.AllDates,
    allowMoveToTime: Boolean = false,
    setDateOnOpen: Boolean = true
) {

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = icsDateTime.toDatePickerMillis(),
        selectableDates = selectableDates
    )

    // The picker starts with icsDateTime's day selected. Unless setDateOnOpen asks for it, only a
    // day the user picks is handed over: handing over the day it starts with could write back an
    // outdated value, e.g. a time that the time sheet saved just before switching to this sheet.
    var handledDateMillis by remember {
        mutableStateOf(if (setDateOnOpen) null else datePickerState.selectedDateMillis)
    }
    // The latest values, not those of the composition that opened the sheet: the time may have
    // changed since then.
    val currentIcsDateTime by rememberUpdatedState(icsDateTime)
    val currentOnDateSelected by rememberUpdatedState(onDateSelected)

    LaunchedEffect(datePickerState.selectedDateMillis) {
        val millis = datePickerState.selectedDateMillis ?: return@LaunchedEffect
        if (millis == handledDateMillis)
            return@LaunchedEffect
        handledDateMillis = millis
        currentOnDateSelected(currentIcsDateTime.updateWithDatePickerMillis(millis))
    }

    BottomSheetWithMenu(
        onDismiss = { onDismiss() },
        menuActionRight = {
            TextButton(
                onClick = { onDismiss() },
            ) {
                Text(stringResource(Res.string.done))
            }
        },
        menuActionLeft = {
            if(allowNoDate) {
                TextButton(
                    onClick = { onDateSelected(null) }
                ) {
                    Text(stringResource(Res.string.no_date))
                }
            }

        }
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.verticalScroll(rememberScrollState())
        ) {
            DatePicker(datePickerState)

            if(allowMoveToTime) {
                TextButton(
                    onClick = { onEditTime() },
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        Icon(Icons.Outlined.Schedule, null)
                        Text(stringResource(if(icsDateTime.isDateOnly) Res.string.add_time else Res.string.edit_time))
                        Icon(Icons.Outlined.ChevronRight, null)
                    }
                }
            }
        }

    }
}

@Preview(showBackground = true)
@Composable
private fun DatePickerBottomSheet_Preview() {

    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            DatePickerBottomSheet(
                icsDateTime = IcsDateTime.nowFloating(),
                allowNoDate = false,
                onDateSelected = {},
                onDismiss = {},
                onEditTime = {}
            )
        }
    }

}

@Preview(showBackground = true)
@Composable
private fun DatePickerBottomSheet_allow_no_date_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            DatePickerBottomSheet(
                icsDateTime = IcsDateTime.nowFloating(),
                allowNoDate = true,
                onDateSelected = {},
                onDismiss = {},
                onEditTime = {}
            )
        }
    }

}

@Preview(showBackground = true)
@Composable
private fun DatePickerBottomSheet_allow_time_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            DatePickerBottomSheet(
                icsDateTime = IcsDateTime.nowFloating(),
                allowNoDate = true,
                allowMoveToTime = true,
                onDateSelected = {},
                onDismiss = {},
                onEditTime = {}
            )
        }
    }

}