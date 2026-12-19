package at.techbee.spectacled.screens.details.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.domain.Priority
import at.techbee.spectacled.screens.core.domain.Status
import at.techbee.spectacled.screens.core.presentation.components.BottomSheetWithMenu
import at.techbee.spectacled.screens.core.presentation.components.StatusWithProgressIcon
import at.techbee.spectacled.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.done
import spectacled.shared.generated.resources.percent_complete
import spectacled.shared.generated.resources.priority
import spectacled.shared.generated.resources.status_no_status
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskStatusProgressPickerBottomSheet(
    status: Status?,
    percentComplete: Long?,
    priority: Long?,
    onProgressUpdated: (Long) -> Unit,
    onStatusUpdated: (Status?) -> Unit,
    onPriorityUpdated: (Long?) -> Unit,
    onDismiss: () -> Unit
) {

    BottomSheetWithMenu(
        onDismiss = { onDismiss() },
        menuActionRight = {
            TextButton(
                onClick = { onDismiss() }
            ) {
                Text(stringResource(Res.string.done))
            }
        }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {

            // A cancelled task keeps its progress until another status is picked below.
            val progressEnabled = status != Status.CANCELLED

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp, start = 16.dp)
            ) {
                Text(stringResource(Res.string.percent_complete, (percentComplete ?: 0).toInt()))

                val progress = percentComplete ?: 0L
                val progressSliderState = remember {
                    SliderState(value = progress.toFloat(), trackRange = 0f..100f)
                }
                // Follow changes made elsewhere (checkbox, status chips) without disturbing a drag,
                // whose fractional position already maps to the stored whole percent.
                LaunchedEffect(progress) {
                    if (progressSliderState.value.toLong() != progress)
                        progressSliderState.value = progress.toFloat()
                }

                Slider(
                    state = progressSliderState,
                    onValueChange = { newPercent ->
                        progressSliderState.value = newPercent
                        onProgressUpdated(newPercent.toLong())
                    },
                    enabled = progressEnabled,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                )

                TriStateCheckbox(
                    state = when(percentComplete) {
                        0L -> ToggleableState.Off
                        in 1L..99L -> ToggleableState.Indeterminate
                        100L -> ToggleableState.On
                        else -> ToggleableState.Indeterminate
                    },
                    onClick = { onProgressUpdated(if(percentComplete == 100L) 0L else 100L) },
                    enabled = progressEnabled
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {

                FilterChip(
                    leadingIcon = { StatusWithProgressIcon(null, null) },
                    selected = status == null,
                    onClick = { onStatusUpdated(null) },
                    label = { Text(stringResource(Res.string.status_no_status)) }
                )

                val statusSet = setOf(Status.NEEDS_ACTION, Status.IN_PROCESS, Status.COMPLETED, Status.CANCELLED)

                statusSet.forEach { selectableStatus ->
                    FilterChip(
                        leadingIcon = { selectableStatus.StatusIcon(null) },
                        selected = selectableStatus == status,
                        onClick = { onStatusUpdated(selectableStatus) },
                        label = { Text(stringResource(selectableStatus.stringRes)) }
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            ) {

                Text(stringResource(Res.string.priority))

                val currentPriority = Priority.fromIcsValue(priority)

                // Local slider state for smooth dragging; reset whenever the stored priority changes
                val sliderState = remember(priority) {
                    SliderState(
                        value = currentPriority.ordinal.toFloat(),
                        steps = Priority.entries.size - 2,
                        trackRange = 0f..(Priority.entries.size - 1).toFloat(),
                    )
                }

                Slider(
                    state = sliderState,
                    onValueChange = { sliderState.value = it },
                    onValueChangeFinished = {
                        val newPriority = Priority.fromSliderStep(sliderState.value.roundToInt())
                        if (newPriority != currentPriority)
                            onPriorityUpdated(newPriority.icsValue)
                    },
                    thumb = {
                        // Plain Box rather than a chip/Surface so the thumb stays non-interactive and
                        // every press reaches the Slider's own drag handling.
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surfaceContainerLow, AssistChipDefaults.shape)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, AssistChipDefaults.shape)
                        ) {
                            Text(
                                text = stringResource(Priority.fromSliderStep(sliderState.value.roundToInt()).stringRes),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .width(72.dp)
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}



@Preview(showBackground = true)
@Composable
private fun TaskStatusProgressPickerBottomSheet_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Surface {
            TaskStatusProgressPickerBottomSheet(
                status = null,
                percentComplete = 0L,
                priority = 5,
                onStatusUpdated = {},
                onProgressUpdated = {},
                onPriorityUpdated = {},
                onDismiss = {}
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TaskStatusProgressPickerBottomSheet_inprocess_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            TaskStatusProgressPickerBottomSheet(
                status = Status.IN_PROCESS,
                percentComplete = 33,
                priority = null,
                onStatusUpdated = {},
                onProgressUpdated = {},
                onPriorityUpdated = {},
                onDismiss = {}
            )
        }
    }
}




