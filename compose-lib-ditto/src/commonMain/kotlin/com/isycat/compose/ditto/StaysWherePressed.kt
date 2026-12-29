package com.isycat.compose.ditto

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.toSize

/** Which row of a list the keys are on, in a list that lies in what scrolls and doesn't scroll itself: it is kept in view. */
@Stable
internal class SeenRow<K : Any> {
    /** Where its rows are. */
    val placed: MutableMap<K, LayoutCoordinates> = mutableMapOf()

    /** The row the keyboard comes to with the list. */
    var on: () -> K? = { null }
    internal var node: StaysNode? = null

    /** Scrolls until [row] is in view, as the arrows go to it. */
    suspend fun show(row: K) {
        val at = placed[row]?.takeIf { it.isAttached } ?: return
        node?.show(at) { at.size.toSize().toRect() }
    }

    internal fun placeOn(): LayoutCoordinates? = on()?.let(placed::get)?.takeIf { it.isAttached }
}

/**
 * Before the `focusable` of a list that has the keyboard for all its rows. Whatever takes the keyboard is scrolled into view, the
 * whole of it: a press on one row would so move that row away from under the pointer. Reached by the keys, a list too long for
 * its panel shows the row they are on ([seen]). What is in the list still comes into view.
 */
internal fun Modifier.staysWherePressed(seen: SeenRow<*>? = null): Modifier = this then StaysElement(seen)

private data class StaysElement(val seen: SeenRow<*>?) : ModifierNodeElement<StaysNode>() {
    override fun create() = StaysNode(seen)
    override fun update(node: StaysNode) = node.sees(seen)
}

internal class StaysNode(private var seen: SeenRow<*>?) : Modifier.Node(), BringIntoViewModifierNode, CompositionLocalConsumerModifierNode {
    override fun onAttach() {
        seen?.node = this
    }

    override fun onDetach() = leave()

    fun sees(row: SeenRow<*>?) {
        leave()
        seen = row
        row?.node = this
    }

    private fun leave() {
        seen?.let { if (it.node === this) it.node = null }
    }

    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        if (!isAttached) return
        val own = requireLayoutCoordinates()
        val whole = boundsProvider()?.let { it.width >= own.size.width && it.height >= own.size.height } == true
        if (whole) {
            if (currentValueOf(LocalInputModeManager).inputMode != InputMode.Keyboard && !own.boundsInWindow().isEmpty) return
            val room = (currentValueOf(LocalScroll) as? ScrollState)?.viewportSize
            val row = if (room != null && own.size.height > room) seen?.placeOn() else null
            if (row != null) return show(row) { row.size.toSize().toRect() }
        }
        show(childCoordinates, boundsProvider)
    }

    suspend fun show(of: LayoutCoordinates, bounds: () -> Rect?) {
        if (isAttached) bringIntoView { if (isAttached && of.isAttached) bounds()?.translate(requireLayoutCoordinates().localPositionOf(of, Offset.Zero)) else null }
    }
}
