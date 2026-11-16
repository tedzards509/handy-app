package eu.edzards.handyapp.feature.notes.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.ScreenScaffold

@Composable
fun NotesScreen(onOpenDrawer: () -> Unit) {
    ScreenScaffold(title = stringResource(R.string.nav_notes), onOpenDrawer = onOpenDrawer)
}
