package com.isycat.compose.ditto

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.unit.IntSize

/** Tells what stands open of each press in the window, before what is pressed hears it: also of one on a thing that takes no keyboard. */
internal class Presses {
    private val hearing = mutableListOf<(Offset) -> Unit>()

    fun add(onPress: (inWindow: Offset) -> Unit) {
        hearing += onPress
    }

    fun remove(onPress: (inWindow: Offset) -> Unit) {
        hearing -= onPress
    }

    internal fun tell(at: Offset) = hearing.toList().forEach { it(at) }
}

/** Null where no theme stands round it. */
internal val LocalPresses: ProvidableCompositionLocal<Presses?> = staticCompositionLocalOf { null }

internal fun Modifier.tellsPresses(presses: Presses): Modifier = this then PressesElement(presses)

private data class PressesElement(private val presses: Presses) : ModifierNodeElement<PressesNode>() {
    override fun create() = PressesNode(presses)
    override fun update(node: PressesNode) {
        node.presses = presses
    }
}

private class PressesNode(var presses: Presses) : Modifier.Node(), PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass == PointerEventPass.Initial && pointerEvent.type == PointerEventType.Press) presses.tell(requireLayoutCoordinates().localToWindow(pointerEvent.changes.first().position))
    }

    override fun onCancelPointerInput() {}

    // What a theme's window lies over still hears the pointer.
    override fun sharePointerInputWithSiblings() = true
}
