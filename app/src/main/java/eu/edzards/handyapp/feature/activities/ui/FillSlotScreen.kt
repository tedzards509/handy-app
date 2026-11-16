package eu.edzards.handyapp.feature.activities.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val slotFormat = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    .withZone(ZoneId.systemDefault())

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FillSlotScreen(listId: String, onBack: () -> Unit) {
    val vm = appViewModel(key = "fill$listId") { FillSlotViewModel(listId, activityRepository, calendarRepository, clock) }
    val state by vm.state.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fill_slot)) },
                navigationIcon = {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.slots.forEach {
                    FilterChip(
                        selected = it.id == state.slot?.id,
                        onClick = { vm.chooseSlot(it.id) },
                        label = { Text(slotFormat.format(it.start)) },
                    )
                }
            }
            val slot = state.slot
            val idea = state.suggestion
            if (slot != null && idea != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(idea.title, style = MaterialTheme.typography.titleLarge)
                        if (idea.description.isNotBlank()) Text(idea.description)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button({
                                vm.accept(slot, idea)
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            }) { Text(stringResource(R.string.accept)) }
                            OutlinedButton({
                                vm.reject(idea)
                                haptic.performHapticFeedback(HapticFeedbackType.Reject)
                            }) { Text(stringResource(R.string.reject)) }
                        }
                    }
                }
            } else if (slot != null || state.done) {
                Text(stringResource(if (state.done) R.string.slot_filled else R.string.no_more_suggestions))
            }
        }
    }
}
