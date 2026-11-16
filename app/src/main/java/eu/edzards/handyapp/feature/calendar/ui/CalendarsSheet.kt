package eu.edzards.handyapp.feature.calendar.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.COLOR_PRESETS
import eu.edzards.handyapp.core.ui.CheckRow
import eu.edzards.handyapp.core.ui.ColorDot
import eu.edzards.handyapp.core.ui.ColorPicker
import eu.edzards.handyapp.core.ui.ConfirmDialog
import eu.edzards.handyapp.core.ui.EditorDialog
import eu.edzards.handyapp.core.ui.SectionHeader
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.Category

/** Name and color being edited; [calendar] and [category] are null when adding, [showName] is false for device calendars. */
private data class ColorEdit(
    val isCalendar: Boolean,
    val calendar: Calendar? = null,
    val category: Category? = null,
    val showName: Boolean = true,
)

/** Calendar visibility toggles, device sources and categories. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarsSheet(vm: CalendarViewModel, onDismiss: () -> Unit) {
    val calendars by vm.calendars.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editing by remember { mutableStateOf<ColorEdit?>(null) }
    var confirmDelete by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.refreshExternalCalendars()
    }
    fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.navigationBarsPadding()) {
            item { SectionHeader(stringResource(R.string.calendars), Modifier.padding(top = 8.dp)) { editing = ColorEdit(isCalendar = true) } }
            items(calendars, key = { it.id }) { calendar ->
                CheckRow(calendar.name, calendar.visible, { vm.setVisible(calendar, it) }, color = Color(calendar.color)) {
                    val local = calendar.source == CalendarSource.LOCAL
                    IconButton(onClick = { editing = ColorEdit(isCalendar = true, calendar = calendar, showName = local) }) {
                        Icon(Icons.Outlined.Edit, stringResource(R.string.edit))
                    }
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

            item { SectionHeader(stringResource(R.string.categories), Modifier.padding(top = 8.dp)) { editing = ColorEdit(isCalendar = false) } }
            items(categories, key = { it.id }) { category ->
                Row(
                    Modifier.clickable { editing = ColorEdit(isCalendar = false, category = category) }.padding(start = 24.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ColorDot(Color(category.color))
                    Text(category.name, Modifier.weight(1f).padding(start = 20.dp))
                    IconButton(onClick = { confirmDelete = category.name to { vm.deleteCategory(category.id) } }) {
                        Icon(Icons.Outlined.Delete, stringResource(R.string.delete))
                    }
                }
            }
        }
    }

    editing?.let { edit ->
        val adding = edit.calendar == null && edit.category == null
        NameColorDialog(
            title = stringResource(
                when {
                    !adding -> R.string.edit
                    edit.isCalendar -> R.string.add_calendar
                    else -> R.string.add_category
                },
            ),
            initialName = edit.calendar?.name ?: edit.category?.name.orEmpty(),
            initialColor = edit.calendar?.color ?: edit.category?.color ?: COLOR_PRESETS.first(),
            showName = edit.showName,
            onDismiss = { editing = null },
            onConfirm = { name, color ->
                when {
                    edit.calendar != null -> vm.saveCalendar(edit.calendar.copy(name = name, color = color))
                    edit.category != null -> vm.saveCategory(edit.category.copy(name = name, color = color))
                    edit.isCalendar -> vm.saveCalendar(Calendar(name = name, color = color))
                    else -> vm.saveCategory(Category(name = name, color = color))
                }
                editing = null
            },
        )
    }
    confirmDelete?.let { (name, action) ->
        ConfirmDialog(
            title = stringResource(R.string.delete_named, name),
            onConfirm = {
                action()
                confirmDelete = null
            },
            onDismiss = { confirmDelete = null },
        )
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
private fun NameColorDialog(
    title: String,
    initialName: String,
    initialColor: Int,
    showName: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Int) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var color by remember { mutableStateOf(initialColor) }
    EditorDialog(
        onDismiss = onDismiss,
        onSave = { onConfirm(name.trim(), color) },
        title = title,
        saveEnabled = name.isNotBlank(),
    ) {
        if (showName) {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
        }
        ColorPicker(color, { color = it })
    }
}
