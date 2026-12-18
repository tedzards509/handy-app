package eu.edzards.handyapp.feature.notes.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.feature.notes.domain.markdown.Format
import eu.edzards.handyapp.feature.notes.domain.markdown.Inline
import eu.edzards.handyapp.feature.notes.domain.markdown.LineFormat
import eu.edzards.handyapp.feature.notes.domain.markdown.activeFormats
import eu.edzards.handyapp.feature.notes.domain.markdown.checklistAt
import eu.edzards.handyapp.feature.notes.domain.markdown.codeBlock
import eu.edzards.handyapp.feature.notes.domain.markdown.cycleHeading
import eu.edzards.handyapp.feature.notes.domain.markdown.indent
import eu.edzards.handyapp.feature.notes.domain.markdown.lineIndexAt
import eu.edzards.handyapp.feature.notes.domain.markdown.outdent
import eu.edzards.handyapp.feature.notes.domain.markdown.toggleInline
import eu.edzards.handyapp.feature.notes.domain.markdown.toggleLine

/** Markdown formatting buttons; each produces the markdown a user could type, as one undo step. */
@Composable
fun FormattingToolbar(controller: EditorController, onLink: () -> Unit, onItemsDeleted: (Int) -> Unit, modifier: Modifier = Modifier) {
    val lines = controller.lines
    val selection = controller.selection
    val active = activeFormats(lines, selection)

    @Composable
    fun button(icon: ImageVector, label: Int, format: Format?, onClick: () -> Unit) = IconToggleButton(
        checked = format != null && format in active,
        onCheckedChange = { onClick() },
        colors = IconButtonDefaults.iconToggleButtonColors(
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) { Icon(icon, contentDescription = stringResource(label)) }

    fun line(format: LineFormat) = controller.apply(toggleLine(controller.lines, controller.selection, format))
    fun inline(format: Inline) = controller.apply(toggleInline(controller.lines, controller.selection, format))

    Row(modifier.height(48.dp).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        button(Icons.Outlined.FormatSize, R.string.format_heading, Format.Heading) { controller.apply(cycleHeading(controller.lines, controller.selection)) }
        button(Icons.Outlined.Checklist, R.string.format_checklist, Format.Task) { line(LineFormat.Task) }
        button(Icons.AutoMirrored.Outlined.FormatListBulleted, R.string.format_bullets, Format.Bullet) { line(LineFormat.Bullet) }
        button(Icons.Outlined.FormatListNumbered, R.string.format_numbers, Format.Numbered) { line(LineFormat.Numbered) }
        button(Icons.Outlined.FormatQuote, R.string.format_quote, Format.Quote) { line(LineFormat.Quote) }
        button(Icons.AutoMirrored.Outlined.FormatIndentIncrease, R.string.format_indent, null) { controller.apply(indent(controller.lines, controller.selection)) }
        button(Icons.AutoMirrored.Outlined.FormatIndentDecrease, R.string.format_outdent, null) {
            controller.apply(outdent(controller.lines, controller.state.text, controller.selection))
        }
        button(Icons.Outlined.FormatBold, R.string.format_bold, Format.Bold) { inline(Inline.Bold) }
        button(Icons.Outlined.FormatItalic, R.string.format_italic, Format.Italic) { inline(Inline.Italic) }
        button(Icons.Outlined.FormatStrikethrough, R.string.format_strikethrough, Format.Strike) { inline(Inline.Strike) }
        button(Icons.Outlined.Code, R.string.format_code, Format.Code) { inline(Inline.Code) }
        button(Icons.Outlined.Link, R.string.format_link, null, onLink)
        Box {
            var open by remember { mutableStateOf(false) }
            IconButton(onClick = { open = true }) { Icon(Icons.Outlined.MoreHoriz, contentDescription = stringResource(R.string.more_options)) }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                val cursorLine = lines.lineIndexAt(selection.min)
                if (checklistAt(lines, cursorLine) != null) ChecklistActions(controller, cursorLine, onItemsDeleted) { open = false }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.format_code_block)) },
                    onClick = {
                        open = false
                        controller.apply(codeBlock(controller.lines, controller.selection))
                    },
                )
            }
        }
    }
}
