package com.isycat.compose.ditto

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf

/** What has the keyboard in a theme, so that a dialog can give it back. */
internal class KeysPlace {
    /** Null too where something of a program's own has it. */
    var at: KeysNode? = null

    /** A dialog that had the keyboard has closed: to where it then goes, if nothing took it since. */
    var back: KeysNode? by mutableStateOf(null)
}

/** Null in a popup, whose keyboard is its own. */
internal val LocalKeysPlace = staticCompositionLocalOf<KeysPlace?> { null }

/**
 * Before what takes the keyboard: a dialog opened while it has it gives it back there as it closes. Where something else may
 * stand in its place by then, [asked] says where to ask.
 */
internal fun Modifier.getsKeysBack(asked: FocusRequester? = null): Modifier = this then KeysElement(asked)

private data class KeysElement(val asked: FocusRequester?) : ModifierNodeElement<KeysNode>() {
    override fun create() = KeysNode(asked)
    override fun update(node: KeysNode) {
        node.asked = asked
    }
}

internal class KeysNode(var asked: FocusRequester?) : Modifier.Node(), FocusEventModifierNode, FocusRequesterModifierNode, CompositionLocalConsumerModifierNode {
    private var place: KeysPlace? = null

    override fun onFocusEvent(focusState: FocusState) {
        if (focusState.isFocused) place = currentValueOf(LocalKeysPlace)?.also { it.at = this } else leave()
    }

    override fun onDetach() = leave()

    private fun leave() {
        place?.let { if (it.at === this) it.at = null }
        place = null
    }

    fun take() {
        if (isAttached) requestFocus() else asked?.requestFocus()
    }
}
