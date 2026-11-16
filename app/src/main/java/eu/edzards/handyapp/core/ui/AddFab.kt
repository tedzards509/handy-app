package eu.edzards.handyapp.core.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Plus FAB with a confirm haptic. */
@Composable
fun AddFab(contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    FloatingActionButton(onClick = { haptics.confirm(); onClick() }, modifier = modifier) {
        Icon(Icons.Filled.Add, contentDescription = contentDescription)
    }
}
