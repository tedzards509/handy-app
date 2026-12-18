package eu.edzards.handyapp.feature.notes.ui.editor

import android.content.ClipData
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.feature.notes.domain.markdown.InlineSpan
import eu.edzards.handyapp.feature.notes.domain.markdown.InlineType
import eu.edzards.handyapp.feature.notes.domain.markdown.LineKind
import eu.edzards.handyapp.feature.notes.domain.markdown.checklistAt
import eu.edzards.handyapp.feature.notes.domain.markdown.deleteChecked
import eu.edzards.handyapp.feature.notes.domain.markdown.deleteChecklist
import eu.edzards.handyapp.feature.notes.domain.markdown.indent
import eu.edzards.handyapp.feature.notes.domain.markdown.isLink
import eu.edzards.handyapp.feature.notes.domain.markdown.isList
import eu.edzards.handyapp.feature.notes.domain.markdown.lineIndexAt
import eu.edzards.handyapp.feature.notes.domain.markdown.outdent
import eu.edzards.handyapp.feature.notes.domain.markdown.removeLink
import eu.edzards.handyapp.feature.notes.domain.markdown.uncheckAll
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The note as one live-preview markdown field. Checkbox, ⋮ and link taps are handled here before the field sees them,
 * so they never move the cursor or focus the field. [onItemsDeleted] reports checklist deletions (for an undo snackbar).
 */
@Composable
fun MarkdownEditor(
    controller: EditorController,
    focusRequester: FocusRequester,
    onEditLink: (InlineSpan) -> Unit,
    onItemsDeleted: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val styles = remember(colors) { MarkdownStyles(colors) }
    val overlayColors = remember(colors) { OverlayColors(colors.outline, colors.primary, colors.onPrimary, colors.onSurfaceVariant, colors.surfaceContainerHigh) }
    val input = remember(controller) { SmartInputTransformation(controller) }
    val output = remember(controller, styles) { LivePreviewTransformation(controller, styles) }
    val more = rememberVectorPainter(Icons.Outlined.MoreVert)
    val haptics = rememberHaptics()
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var linkMenu by remember { mutableStateOf<Pair<InlineSpan, Offset>?>(null) }
    var checklistMenu by remember { mutableStateOf<Pair<Int, Offset>?>(null) }

    val onHit by rememberUpdatedState { hit: EditorHit, long: Boolean, at: Offset ->
        when (hit) {
            is EditorHit.Checkbox -> {
                haptics.toggle(!(controller.lines[hit.line].kind as LineKind.Task).checked)
                controller.toggle(hit.line)
            }
            is EditorHit.ChecklistMenu -> checklistMenu = hit.line to hit.anchor
            is EditorHit.Link -> when {
                long -> {
                    haptics.longPress()
                    linkMenu = hit.span to at
                }
                controller.editing -> controller.state.edit { selection = TextRange(hit.stored) }
                else -> uriHandler.openUri(hit.span.url!!)
            }
        }
    }

    LaunchedEffect(controller) {
        snapshotFlow { Triple(controller.editing, controller.state.text, controller.state.selection) }.collect { controller.onCursorChanged() }
    }

    Box(
        modifier
            .drawWithContent {
                val layout = controller.layout?.invoke()
                if (layout == null) {
                    drawContent()
                    return@drawWithContent
                }
                val lines = controller.lines
                val text = controller.state.text
                drawBackgrounds(layout, lines, overlayColors)
                drawContent()
                drawMarkers(layout, lines, text, if (controller.editing) controller.selection else null, overlayColors, more)
            }
            .pointerInput(controller) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val layout = controller.layout?.invoke() ?: return@awaitEachGesture
                    val hit = hitTest(layout, controller.lines, down.position) ?: return@awaitEachGesture
                    down.consume()
                    when (awaitGesture(down)) {
                        Gesture.Tap -> onHit(hit, false, down.position)
                        Gesture.LongPress -> {
                            // long-press on a checkbox stays free for dragging later
                            if (hit is EditorHit.Link) onHit(hit, true, down.position)
                            consumeUntilUp()
                        }
                        Gesture.Cancel -> Unit
                    }
                }
            },
    ) {
        BasicTextField(
            state = controller.state,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = TextStart, end = Gutter, top = TextTop, bottom = 96.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { controller.editing = it.isFocused }
                .onPreviewKeyEvent { event ->
                    val lines = controller.lines
                    val onList = lines[lines.lineIndexAt(controller.selection.min)].kind.isList
                    if (event.key != Key.Tab || !onList) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) {
                        val text = controller.state.text
                        controller.apply(if (event.isShiftPressed) outdent(lines, text, controller.selection) else indent(lines, controller.selection))
                    }
                    true
                },
            inputTransformation = input,
            outputTransformation = output,
            // line heights come from the characters (see MarkdownStyles), so no fixed line height
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface, lineHeight = TextUnit.Unspecified),
            cursorBrush = SolidColor(colors.primary),
            onTextLayout = { getResult -> if (controller.layout == null) controller.layout = getResult },
        )

        OpenLinkChip(controller, onOpen = { uriHandler.openUri(it) })

        linkMenu?.let { (span, at) ->
            AnchoredMenu(at, onDismiss = { linkMenu = null }) { close ->
                MenuItem(R.string.open) { close(); uriHandler.openUri(span.url!!) }
                MenuItem(R.string.copy_link) {
                    close()
                    scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(span.url, span.url))) }
                }
                MenuItem(R.string.edit_link) { close(); onEditLink(span) }
                if (span.type == InlineType.Link) {
                    MenuItem(R.string.remove_link) { close(); controller.apply(removeLink(controller.state.text, span)) }
                }
            }
        }

        checklistMenu?.let { (line, at) ->
            AnchoredMenu(at, onDismiss = { checklistMenu = null }) { close ->
                ChecklistActions(controller, line, onItemsDeleted, close)
            }
        }
    }
}

/** Uncheck all, Delete checked items, Delete checklist for the checklist on [line]. */
@Composable
fun ChecklistActions(controller: EditorController, line: Int, onItemsDeleted: (Int) -> Unit, close: () -> Unit) {
    val haptics = rememberHaptics()
    MenuItem(R.string.uncheck_all) {
        close()
        controller.apply(uncheckAll(controller.lines, controller.state.text, line, controller.selection))
    }
    MenuItem(R.string.delete_checked) {
        close()
        haptics.reject()
        val count = checklistAt(controller.lines, line)?.count { it.checked } ?: 0
        controller.apply(deleteChecked(controller.lines, controller.state.text, line, controller.selection))
        if (count > 0) onItemsDeleted(count)
    }
    MenuItem(R.string.delete_checklist) {
        close()
        haptics.reject()
        val count = checklistAt(controller.lines, line)?.size ?: 0
        controller.apply(deleteChecklist(controller.lines, controller.state.text, line, controller.selection))
        if (count > 0) onItemsDeleted(count)
    }
}

@Composable
private fun OpenLinkChip(controller: EditorController, onOpen: (String) -> Unit) {
    if (!controller.editing || !controller.selection.collapsed) return
    val layout = controller.layout?.invoke() ?: return
    val cursor = controller.selection.start
    val lines = controller.lines
    val span = lines[lines.lineIndexAt(cursor)].spans.firstOrNull { it.type.isLink && cursor > it.start && cursor < it.end } ?: return
    val rect = layout.getCursorRect(cursor.coerceIn(0, layout.layoutInput.text.length))
    AssistChip(
        onClick = { onOpen(span.url!!) },
        label = { Text(stringResource(R.string.open)) },
        modifier = Modifier.offset { IntOffset((rect.left + TextStart.toPx()).roundToInt(), (rect.top + TextTop.toPx() - 44.dp.toPx()).roundToInt()) },
    )
}

@Composable
private fun AnchoredMenu(at: Offset, onDismiss: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    Box(Modifier.offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }) {
        DropdownMenu(expanded = true, onDismissRequest = onDismiss) { content(onDismiss) }
    }
}

@Composable
private fun MenuItem(label: Int, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = onClick)
}

private enum class Gesture { Tap, LongPress, Cancel }

/** Consumes the pointer until it lifts (tap), stays down past the long-press timeout, or moves away (cancel). */
private suspend fun AwaitPointerEventScope.awaitGesture(down: PointerInputChange): Gesture {
    val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        var gesture: Gesture? = null
        while (gesture == null) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
            gesture = when {
                change == null -> Gesture.Cancel
                !change.pressed -> Gesture.Tap.also { change.consume() }
                (change.position - down.position).getDistance() > viewConfiguration.touchSlop -> Gesture.Cancel
                else -> null.also { change.consume() }
            }
        }
        gesture
    }
    return ended ?: Gesture.LongPress
}

private suspend fun AwaitPointerEventScope.consumeUntilUp() {
    do {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.forEach { it.consume() }
    } while (event.changes.any { it.pressed })
}
