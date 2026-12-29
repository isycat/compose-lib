package com.isycat.compose.ditto

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.IntSize

/**
 * A press that begins here is this control's to the end, whether it does anything with it or not: the row, tab or panel it
 * stands in is not carried off by it. An empty field has no text to choose by a drag, and so would leave it to the row.
 * What is carried within it still is.
 */
internal fun Modifier.keepsPress(): Modifier = this then KeepsPressElement

/** Whether something within what asks has [down] for itself. To be asked as the press comes, in the main pass. */
internal fun keptWithin(down: PointerInputChange): Boolean = kept.let { it != null && it.id == down.id && it.at == down.uptimeMillis }

private class KeptPress(val id: PointerId, val at: Long)

// Only for as long as one press goes from the innermost part to the window: every part hears that in one go.
private var kept: KeptPress? = null

private data object KeepsPressElement : ModifierNodeElement<KeepsPressNode>() {
    override fun create() = KeepsPressNode()
    override fun update(node: KeepsPressNode) {}
}

private class KeepsPressNode : Modifier.Node(), PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pointerEvent.type != PointerEventType.Press) return
        if (pass == PointerEventPass.Main) pointerEvent.changes.firstOrNull { it.pressed && !it.previousPressed }?.let { kept = KeptPress(it.id, it.uptimeMillis) }
        else if (pass == PointerEventPass.Final) kept = null
    }

    override fun onCancelPointerInput() {}
}
