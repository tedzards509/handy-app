package eu.edzards.handyapp.feature.diary.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.ScreenScaffold

@Composable
fun DiaryScreen(onOpenDrawer: () -> Unit) {
    ScreenScaffold(title = stringResource(R.string.nav_diary), onOpenDrawer = onOpenDrawer)
}
