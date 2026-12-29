package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** What the program holds that others made: its [name], and the [text] of its licence. */
@Stable
public class Licence(public val name: String, public val text: String)

/**
 * The [licences] of what others made and the program holds: their names at the left, the text of the chosen one at the right,
 * to read, scroll and copy. It opens from [About]. Escape and Enter close it, as Close does.
 */
@Composable
public fun Licences(licences: List<Licence>, onClose: () -> Unit, modifier: Modifier = Modifier, title: String = Ditto.words.licences) {
    var chosen by remember(licences) { mutableIntStateOf(0) }
    ListDialogFrame(
        title, onClose, modifier.widthIn(max = 960.dp).fillMaxWidth().heightIn(max = 656.dp).fillMaxHeight(), DialogKindsWidth, onEnter = onClose,
        answers = { Row(Modifier.fillMaxWidth(), Arrangement.End) { Button(Ditto.words.close, onClose) } },
        list = { DialogKinds(remember(licences) { licences.mapIndexed { at, licence -> DialogKind(at, licence.name, DittoIcons.Description) } }, chosen, { chosen = it }, Modifier, begins = true) },
    ) { licences.getOrNull(chosen)?.let { LicenceText(it) } }
}

/** A licence as it is written, line for line. The keys scroll it. */
@Composable
private fun LicenceText(licence: Licence) {
    // In pieces, as some are too long to be laid out as one.
    val pieces = remember(licence) { licence.text.trim('\n', '\r').lines().chunked(PIECE) { it.joinToString("\n") } }
    val state = remember(licence) { LazyListState() }
    val scope = rememberCoroutineScope()
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val ringed = focused && LocalInputModeManager.current.inputMode == InputMode.Keyboard
    ScrollHints(
        state,
        Modifier.fillMaxSize().then(if (ringed) Modifier.insideLine(1.dp, Ditto.colors.primary, RectangleShape) else Modifier).onKeyEvent { event ->
            if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return@onKeyEvent false
            val page = state.layoutInfo.viewportSize.height * 0.9f
            val by = when (event.key) {
                Key.DirectionUp -> -page / 10
                Key.DirectionDown -> page / 10
                Key.PageUp -> -page
                Key.PageDown -> page
                Key.Spacebar -> if (event.isShiftPressed) -page else page
                Key.MoveHome, Key.MoveEnd -> 0f
                else -> return@onKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown) scope.launch {
                when (event.key) {
                    Key.MoveHome -> state.scrollToItem(0)
                    Key.MoveEnd -> state.scrollToItem(pieces.lastIndex, Int.MAX_VALUE / 2)
                    else -> state.scrollBy(by)
                }
            }
            true
        }.focusable(interactionSource = source).semantics { contentDescription = licence.name },
    ) {
        SelectionContainer {
            LazyColumn(Modifier.fillMaxSize(), state, PaddingValues(20.dp)) {
                items(pieces) { Text(it, Modifier.fillMaxWidth(), Ditto.type.caption, Ditto.colors.onSurfaceVariant, lines = Int.MAX_VALUE) }
            }
        }
    }
}

/** How many lines of a licence are laid out as one. */
private const val PIECE = 100
