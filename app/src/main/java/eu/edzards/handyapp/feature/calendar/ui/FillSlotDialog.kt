package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.edzards.handyapp.R
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea

/** Accept/reject one activity suggestion for a slot; [suggestion] null means none are left. */
@Composable
internal fun FillSlotDialog(
    suggestion: ActivityIdea?,
    onAccept: (ActivityIdea) -> Unit,
    onReject: (ActivityIdea) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(suggestion?.title ?: stringResource(R.string.no_more_suggestions)) },
        text = suggestion?.ideas?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
        confirmButton = {
            if (suggestion != null) {
                Button(onClick = { onAccept(suggestion) }) { Text(stringResource(R.string.accept)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            }
        },
        dismissButton = suggestion?.let { { TextButton(onClick = { onReject(it) }) { Text(stringResource(R.string.reject)) } } },
    )
}
