package eu.edzards.handyapp.core.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import eu.edzards.handyapp.R

/** Top-level screen frame: top app bar with drawer button, optional actions and FAB. */
@Composable
fun ScreenScaffold(
    title: String,
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit = {},
) {
    BarScaffold({ Text(title) }, Icons.Filled.Menu, stringResource(R.string.open_navigation), onOpenDrawer, modifier, actions, floatingActionButton, content)
}

/** Pushed screen frame: top app bar with back button, optional actions and FAB. */
@Composable
fun SubScreenScaffold(
    title: @Composable () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit = {},
) {
    BarScaffold(title, Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack, modifier, actions, floatingActionButton, content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarScaffold(
    title: @Composable () -> Unit,
    navigationIcon: ImageVector,
    navigationLabel: String,
    onNavigate: () -> Unit,
    modifier: Modifier,
    actions: @Composable RowScope.() -> Unit,
    floatingActionButton: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = title,
                navigationIcon = {
                    IconButton(onClick = onNavigate) { Icon(navigationIcon, contentDescription = navigationLabel) }
                },
                actions = actions,
            )
        },
        floatingActionButton = floatingActionButton,
        content = content,
    )
}
