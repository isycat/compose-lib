package com.isycat.compose.ditto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/** What a program does with every popup of the parts: menus, tooltips, lists under a field. */
@Immutable
public class Layers(
    /**
     * Sees each key before a popup that has the keyboard, which takes the window's keys: for what a program does with
     * one whatever has the keyboard. True where it was used.
     */
    public val onKey: (KeyEvent) -> Boolean = { false },
    /** Shows a popup's content, as a program does that has to know where its popups stand. */
    public val frame: @Composable (content: @Composable () -> Unit) -> Unit = { it() },
    /** [onKey] as it is where a popup opens, for a program whose own differs from one part of its window to another. */
    public val keysThere: @Composable () -> (KeyEvent) -> Boolean = { onKey },
)

public val LocalLayers: ProvidableCompositionLocal<Layers> = staticCompositionLocalOf { Layers() }

/** Every popup of the parts, over the window where [place] says; one that takes the keys closes on a press beside it, which does no more than that but on another button that opens a menu ([Openers]). It is compact, whatever it opens from. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Layer(place: PopupPositionProvider, onClose: (() -> Unit)? = null, focusable: Boolean = false, content: @Composable () -> Unit) {
    val layers = LocalLayers.current
    val there = if (focusable) layers.keysThere() else null
    val bar = LocalBarKeys.current
    val keys: ((KeyEvent) -> Boolean)? = if (there == null || bar == null) there else ({ bar.swallows(it) || there(it) })
    val openers = LocalOpeners.current
    // Only where there is another menu to go to, and never for a submenu, which its own menu holds.
    val window = remember(focusable) { WholeWindow().takeIf { focusable && onClose != null && place !is BesideRow && openers != null && openers.all.size > if (place is AtPlace) 0 else 1 } }
    val shown: @Composable () -> Unit = { layers.frame { CompositionLocalProvider(LocalRowValues provides null) { CompositionLocalProvider(LocalRings provides null, LocalDialogStart provides null, LocalKeysPlace provides null, LocalQuestions provides null, LocalOpeners provides remember { Openers() }) { DittoSized(DittoSizes.Compact, content) } } } }
    Popup(
        window ?: place, onClose, PopupProperties(focusable = focusable, clippingEnabled = false),
        onPreviewKeyEvent = keys,
    ) { if (window != null && openers != null && onClose != null) WideLayer(window, place, openers, onClose, shown) else shown() }
}
