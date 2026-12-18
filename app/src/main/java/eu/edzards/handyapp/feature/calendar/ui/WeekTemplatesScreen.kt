package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.AddFab
import eu.edzards.handyapp.core.ui.NameDialog
import eu.edzards.handyapp.core.ui.SubScreenScaffold
import eu.edzards.handyapp.feature.calendar.domain.ScheduleTemplate

/** Week templates; tapping one edits it, its trailing button assigns it to weeks. */
@Composable
fun WeekTemplatesScreen(onOpen: (String) -> Unit, onBack: () -> Unit) {
    val vm = weeksViewModel()
    val templates by vm.templates.collectAsStateWithLifecycle()
    var naming by rememberSaveable { mutableStateOf(false) }
    var assigningId by rememberSaveable { mutableStateOf<String?>(null) }

    SubScreenScaffold(
        title = { Text(stringResource(R.string.week_templates)) },
        onBack = onBack,
        floatingActionButton = { AddFab(stringResource(R.string.new_template), { naming = true }) },
    ) { padding ->
        TemplateList(templates, onOpen, onAssign = { assigningId = it }, Modifier.padding(padding))
    }

    if (naming) {
        NameDialog(
            title = stringResource(R.string.new_template),
            onDismiss = { naming = false },
            onConfirm = { name ->
                naming = false
                onOpen(vm.createTemplate(name))
            },
        )
    }
    templates.firstOrNull { it.id == assigningId }?.let { AssignWeeksSheet(vm, it) { assigningId = null } }
}

@Composable
fun TemplateList(templates: List<ScheduleTemplate>, onOpen: (String) -> Unit, onAssign: (String) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier) {
        items(templates, key = { it.id }) { template ->
            ListItem(
                headlineContent = { Text(template.name) },
                trailingContent = {
                    IconButton(onClick = { onAssign(template.id) }) {
                        Icon(Icons.Outlined.EventRepeat, stringResource(R.string.assign_weeks))
                    }
                },
                modifier = Modifier.clickable { onOpen(template.id) },
            )
        }
    }
}
