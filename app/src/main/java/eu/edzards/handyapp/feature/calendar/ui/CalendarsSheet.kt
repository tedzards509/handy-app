package eu.edzards.handyapp.feature.calendar.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource

private enum class AddTarget { CALENDAR, CATEGORY }

/** Calendar visibility toggles, device sources and categories. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarsSheet(vm: CalendarViewModel, onDismiss: () -> Unit) {
    val calendars by vm.calendars.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var adding by remember { mutableStateOf<AddTarget?>(null) }
    var confirmDelete by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.refreshExternalCalendars()
    }
    fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.navigationBarsPadding()) {
            item { SectionHeader(stringResource(R.string.calendars)) { adding = AddTarget.CALENDAR } }
            items(calendars, key = { it.id }) { calendar ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { vm.setVisible(calendar, !calendar.visible) }
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = calendar.visible,
                        onCheckedChange = { vm.setVisible(calendar, it) },
                        colors = CheckboxDefaults.colors(checkedColor = Color(calendar.color), uncheckedColor = Color(calendar.color)),
                    )
                    Text(calendar.name, Modifier.weight(1f))
                    if (calendar.source == CalendarSource.LOCAL) {
                        IconButton(onClick = { confirmDelete = calendar.name to { vm.deleteCalendar(calendar.id) } }) {
                            Icon(Icons.Outlined.Delete, stringResource(R.string.delete))
                        }
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }
                }
            }
            if (!granted(Manifest.permission.READ_CALENDAR)) {
                item {
                    SourceButton(Icons.Outlined.PhoneAndroid, stringResource(R.string.show_device_calendars)) {
                        permissions.launch(Manifest.permission.READ_CALENDAR)
                    }
                }
            }
            if (!granted(Manifest.permission.READ_CONTACTS)) {
                item {
                    SourceButton(Icons.Outlined.Cake, stringResource(R.string.show_birthdays)) {
                        permissions.launch(Manifest.permission.READ_CONTACTS)
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.categories)) { adding = AddTarget.CATEGORY } }
            items(categories, key = { it.id }) { category ->
                Row(Modifier.padding(start = 24.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    ColorDot(Color(category.color))
                    Text(category.name, Modifier.weight(1f).padding(start = 20.dp))
                    IconButton(onClick = { confirmDelete = category.name to { vm.deleteCategory(category.id) } }) {
                        Icon(Icons.Outlined.Delete, stringResource(R.string.delete))
                    }
                }
            }
        }
    }

    adding?.let { target ->
        NameColorDialog(
            title = stringResource(if (target == AddTarget.CALENDAR) R.string.add_calendar else R.string.add_category),
            onDismiss = { adding = null },
            onConfirm = { name, color ->
                if (target == AddTarget.CALENDAR) vm.addCalendar(name, color) else vm.addCategory(name, color)
                adding = null
            },
        )
    }
    confirmDelete?.let { (name, action) ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.delete_named, name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        action()
                        confirmDelete = null
                    },
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SectionHeader(title: String, onAdd: () -> Unit) {
    Row(Modifier.padding(start = 24.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        IconButton(onClick = onAdd) { Icon(Icons.Outlined.Add, stringResource(R.string.add)) }
    }
}

@Composable
private fun SourceButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.padding(start = 12.dp)) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(12.dp))
        Text(label)
    }
}

@Composable
private fun NameColorDialog(title: String, onDismiss: () -> Unit, onConfirm: (String, Int) -> Unit) {
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(CALENDAR_COLORS.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CALENDAR_COLORS.forEach { option ->
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { color = option },
                            contentAlignment = Alignment.Center,
                        ) {
                            ColorDot(Color(option), Modifier.size(28.dp))
                            if (option == color) Icon(Icons.Outlined.Check, null, tint = contentColorFor(Color(option)))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim(), color) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
