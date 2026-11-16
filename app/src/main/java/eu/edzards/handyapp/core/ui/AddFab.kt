package eu.edzards.handyapp.core.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/** Plus FAB with a confirm haptic. */
@Composable
fun AddFab(contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    FloatingActionButton(onClick = { haptics.confirm(); onClick() }, modifier = modifier) {
        Icon(Icons.Filled.Add, contentDescription = contentDescription)
    }
}

data class FabAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** Plus FAB that unfolds labelled [actions] above itself; back or a second tap folds them. */
@Composable
fun ExpandableFab(contentDescription: String, actions: List<FabAction>, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (expanded) 45f else 0f, label = "fabRotation")
    BackHandler(expanded) { expanded = false }
    Column(modifier, Arrangement.spacedBy(16.dp), Alignment.End) {
        AnimatedVisibility(
            expanded,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.End) {
                actions.forEach { action ->
                    val run = {
                        haptics.confirm()
                        expanded = false
                        action.onClick()
                    }
                    Row(Modifier.padding(end = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        // The small FAB carries the label for accessibility; the visible label is a second touch target.
                        Surface(
                            onClick = run,
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 2.dp,
                            modifier = Modifier.clearAndSetSemantics {},
                        ) {
                            Text(action.label, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
                        }
                        SmallFloatingActionButton(onClick = run) { Icon(action.icon, contentDescription = action.label) }
                    }
                }
            }
        }
        FloatingActionButton(onClick = { haptics.tick(); expanded = !expanded }) {
            Icon(Icons.Filled.Add, contentDescription = contentDescription, modifier = Modifier.rotate(rotation))
        }
    }
}
