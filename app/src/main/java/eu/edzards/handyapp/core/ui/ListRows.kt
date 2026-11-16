package eu.edzards.handyapp.core.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R

/** Section title, with an add button when [onAdd] is given. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, onAdd: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 24.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        if (onAdd != null) IconButton(onClick = onAdd) { Icon(Icons.Outlined.Add, stringResource(R.string.add)) }
    }
}

/** Whole-row checkbox toggle, optionally tinted with [color] (calendar or category), with [trailing] actions. */
@Composable
fun CheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    color: Color? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val haptics = rememberHaptics()
    Row(
        modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Checkbox) { haptics.toggle(it); onCheckedChange(it) }
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors = color?.let { CheckboxDefaults.colors(checkedColor = it, uncheckedColor = it) } ?: CheckboxDefaults.colors(),
            modifier = Modifier.padding(12.dp),
        )
        Text(label, Modifier.weight(1f))
        trailing()
    }
}
