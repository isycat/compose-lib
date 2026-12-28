package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * [content] in which something is picked only to see its details, as a rule on a page of settings is. While they are
 * [open], a press anywhere else in the window or Escape ends that ([onEnd]), and the press still does what it does there.
 * The picked piece of an [ItemList] belongs to it, as do the others there, which are picked in its place; and so does what is marked [lookedAt], as the panel of the details; and
 * what opens from them, as a menu.
 *
 * Not for a pick that is a setting, which ends only by choosing another, nor for a [OneOffPanel], which waits for its answer.
 */
@Composable
public fun Looking(open: Boolean, onEnd: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val ends by rememberUpdatedState(onEnd)
    val look = remember { Look() }
    val presses = LocalPresses.current
    val keys = remember { FocusRequester() }
    val within = remember { booleanArrayOf(false) }
    if (open) {
        DisposableEffect(presses) {
            val hears: (Offset) -> Unit = { if (!look.holds(it)) ends() }
            presses?.add(hears)
            onDispose { presses?.remove(hears) }
        }
        // Escape comes here from what has the keyboard in it, which a press on a piece gives to nothing.
        LaunchedEffect(Unit) { if (!within[0]) keys.requestFocus() }
    }
    Box(
        modifier.onFocusChanged { within[0] = it.hasFocus }.onKeyEvent {
            (open && it.type == KeyEventType.KeyDown && it.key == Key.Escape).also { mine -> if (mine) ends() }
        }.focusRequester(keys).focusProperties { canFocus = open }.focusTarget(),
        propagateMinConstraints = true,
    ) { CompositionLocalProvider(LocalLook provides look, content = content) }
}

/** Belongs to what is picked in the [Looking] round it: a press on it ends nothing. */
public fun Modifier.lookedAt(): Modifier = part { it.parts }

private fun Modifier.part(of: (Look) -> MutableList<Array<LayoutCoordinates?>>): Modifier = composed {
    val look = LocalLook.current ?: return@composed Modifier
    val part = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(look) {
        of(look) += part
        onDispose { of(look) -= part }
    }
    Modifier.onGloballyPositioned { part[0] = it }
}

/** Something with a use of its own on what is [lookedAt]: a press on it is a press elsewhere. */
internal fun Modifier.lookedPast(): Modifier = part { it.others }

/** Where what is looked at stands, and in it what is not. */
internal class Look {
    val parts = mutableListOf<Array<LayoutCoordinates?>>()
    val others = mutableListOf<Array<LayoutCoordinates?>>()

    private fun List<Array<LayoutCoordinates?>>.hold(inWindow: Offset) = any { part -> part[0]?.takeIf { it.isAttached }?.boundsInWindow()?.contains(inWindow) == true }

    fun holds(inWindow: Offset) = parts.hold(inWindow) && !others.hold(inWindow)
}

internal val LocalLook: ProvidableCompositionLocal<Look?> = staticCompositionLocalOf { null }
