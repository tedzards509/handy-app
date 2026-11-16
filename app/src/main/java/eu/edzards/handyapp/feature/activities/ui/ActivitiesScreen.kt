package eu.edzards.handyapp.feature.activities.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.ScreenScaffold

@Composable
fun ActivitiesScreen(onOpenDrawer: () -> Unit, onOpenList: (String) -> Unit) {
    val vm = appViewModel { ActivitiesViewModel(activityRepository, calendarRepository) }
    val lists by vm.lists.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }
    var newList by remember { mutableStateOf(false) }
    var newIdea by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    ScreenScaffold(
        title = stringResource(R.string.nav_activities),
        onOpenDrawer = onOpenDrawer,
        floatingActionButton = {
            FloatingActionButton({ choosing = true }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add))
            }
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 8.dp, 16.dp, padding.calculateBottomPadding() + 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(lists, key = { it.list.id }) { (list, ideas) ->
                Card(Modifier.clickable { onOpenList(list.id) }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(list.name, style = MaterialTheme.typography.titleMedium)
                        categories.firstOrNull { it.id == list.categoryId }?.let {
                            Text(it.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        ideas.sortedByDescending { it.motivation }.take(4).forEach {
                            Text(it.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            confirmButton = {},
            dismissButton = { TextButton({ choosing = false }) { Text(stringResource(R.string.cancel)) } },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    TextButton({ choosing = false; newList = true }) { Text(stringResource(R.string.new_activity_list)) }
                    if (lists.isNotEmpty()) {
                        TextButton({ choosing = false; newIdea = true }) { Text(stringResource(R.string.new_activity_idea)) }
                    }
                }
            },
        )
    }
    if (newList) {
        ListDialog(null, categories, onDismiss = { newList = false }) { vm.saveList(it); newList = false }
    }
    if (newIdea) {
        IdeaDialog(null, lists.map { it.list }, onDismiss = { newIdea = false }, onSave = {
            vm.saveIdea(it)
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            newIdea = false
        })
    }
}
