package eu.edzards.handyapp.feature.calendar.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import eu.edzards.handyapp.core.ui.ConfirmDialog
import eu.edzards.handyapp.core.ui.NameColorDialog
import eu.edzards.handyapp.core.ui.SectionHeader
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.Category

/** Color of a device [calendar], or name and color of a [category] (null when adding one). */
private data class ColorEdit(val calendar: Calendar? = null, val category: Category? = null)

/**
 * Visibility and colors of device calendars, birthdays and deadlines, device sources, and category visibility and
 * editing. Own calendars are implicit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarsSheet(vm: CalendarViewModel, onDismiss: () -> Unit) {
    val allCalendars by vm.calendars.collectAsStateWithLifecycle()
    val calendars = allCalendars.filter { it.source != CalendarSource.LOCAL }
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
            item { SectionHeader(stringResource(R.string.calendars), Modifier.padding(top = 8.dp)) }
            items(calendars, key = { it.id }) { calendar ->
                CheckRow(calendar.name, calendar.visible, { vm.setVisible(calendar, it) }, color = Color(calendar.color)) {
                    IconButton(onClick = { editing = ColorEdit(calendar = calendar) }) {
                        Icon(Icons.Outlined.Edit, stringResource(R.string.edit))
                    }
                    Spacer(Modifier.size(48.dp))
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

            item { SectionHeader(stringResource(R.string.categories), Modifier.padding(top = 8.dp)) { editing = ColorEdit() } }
            items(categories, key = { it.id }) { category ->
                CheckRow(category.name, category.visible, { vm.saveCategory(category.copy(visible = it)) }, color = Color(category.color)) {
                    IconButton(onClick = { editing = ColorEdit(category = category) }) {
                        Icon(Icons.Outlined.Edit, stringResource(R.string.edit))
                    }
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
            title = stringResource(if (adding) R.string.add_category else R.string.edit),
            initialName = edit.calendar?.name ?: edit.category?.name.orEmpty(),
            initialColor = edit.calendar?.color ?: edit.category?.color ?: COLOR_PRESETS.first(),
            showName = edit.calendar == null,
            onDismiss = { editing = null },
            onConfirm = { name, color ->
                when {
                    edit.calendar != null -> vm.saveCalendar(edit.calendar.copy(name = name, color = color))
                    edit.category != null -> vm.saveCategory(edit.category.copy(name = name, color = color))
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
