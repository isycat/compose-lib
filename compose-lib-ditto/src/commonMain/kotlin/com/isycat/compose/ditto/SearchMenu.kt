package com.isycat.compose.ditto

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider

/**
 * A [Menu] with a search over its entries, for a long list that is typed into rather than read, as the nodes a graph can
 * have. The search has the keyboard as it opens, and the first entry is lit: arrows and Enter act on the entries under it, and
 * Escape clears it, then closes the menu. The program does the finding: [entries] are those for what is typed, all of them for nothing, with a
 * [MenuNote] where there are none. Every row is as wide as [width]. A list longer than [most] rows scrolls, and of a very
 * long one only the rows in sight are built.
 */
@Composable
public fun SearchMenu(
    placeholder: String,
    onClose: () -> Unit,
    width: Dp,
    /** Where it opens, as at the pointer; under the place it is called from where null. */
    place: PopupPositionProvider? = null,
    most: Int = 12,
    tag: String? = null,
    entries: (typed: String) -> List<MenuEntry>,
) {
    val away = with(LocalDensity.current) { 4.dp.roundToPx() }
    val under = remember(away) { Beside(Side.Below, Along.Start, away) }
    Layer(place ?: under, onClose, focusable = true) {
        var typed by remember { mutableStateOf("") }
        val find by rememberUpdatedState(entries)
        val asked = typed
        val found = entries(asked)
        fun runs(entry: MenuEntry) = entry is MenuItem && entry.enabled
        MenuBody(
            found, onClose, Modifier.width(width), least = width, most = most, lit = found.indexOfFirst { runs(it) }, onLeave = onClose, tag = tag, asked = asked,
            head = { taken ->
                fun hears(event: KeyEvent): Boolean {
                    if (event.type != KeyEventType.KeyDown) return false
                    // The field clears itself first.
                    if (event.key == Key.Escape && typed.isNotEmpty()) return false
                    if (typed == asked || event.key != Key.Enter && event.key != Key.NumPadEnter) return taken(event)
                    // Enter may come before what was typed is drawn: it takes what the words find now.
                    (find(typed).firstOrNull { runs(it) } as? MenuItem)?.takeIf { it.submenu == null }?.let {
                        onClose()
                        it.onClick()
                    }
                    return true
                }
                SearchField(typed, { typed = it }, placeholder, Modifier.fillMaxWidth().padding(bottom = 4.dp), onKey = { hears(it) }, focused = true)
            },
        )
    }
}
