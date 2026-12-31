package com.isycat.compose.ditto

import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.TraversableNode.Companion.TraverseDescendantsAction
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.node.traverseAncestors
import androidx.compose.ui.node.traverseDescendants
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider

/**
 * The buttons that open a menu in one layer of a window, and what floats there. While the menu of one is open the others
 * answer the pointer as ever, and one press closes that menu and opens theirs. All else waits until the menu is closed.
 */
internal class Openers {
    val all = mutableListOf<OpenerNode>()
    val covers = mutableListOf<CoverNode>()

    /** The one at [at] of the window that can be pressed there, but for the one the open menu belongs to, which stands at [anchor]. */
    fun at(at: Offset, anchor: Rect?): OpenerNode? = all.firstOrNull { it.stands(at) && !it.within(anchor) && !covered(it, at) && it.press() != null }

    /** Whether something that [opener] is no part of floats at [at]: it may lie over it. */
    private fun covered(opener: OpenerNode, at: Offset): Boolean {
        val here = covers.filter { it.stands(at) }
        if (here.isEmpty()) return false
        val round = mutableSetOf<CoverNode>()
        opener.traverseAncestors(COVER) { round += it as CoverNode; true }
        return here.any { it !in round }
    }
}

/** Those of the layer this is in; null where there are none to go to. */
internal val LocalOpeners = staticCompositionLocalOf<Openers?> { null }

private const val COVER = "com.isycat.compose.ditto.Cover"
private const val PRESS = "com.isycat.compose.ditto.Press"

/**
 * Knows where it stands. What is only measured, as a bar does with copies of its buttons to see which fit, is attached as well and
 * would say that it stands at its parent's corner, over those that show: it stands nowhere.
 */
internal abstract class StandingNode : Modifier.Node(), LayoutAwareModifierNode, UnplacedAwareModifierNode {
    private var placed = false

    override fun onPlaced(coordinates: LayoutCoordinates) {
        placed = true
    }

    override fun onUnplaced() {
        placed = false
    }

    override fun onReset() {
        placed = false
    }

    protected fun windowBounds(): Rect? = if (isAttached && placed) requireLayoutCoordinates().takeIf { it.isAttached }?.boundsInWindow() else null

    fun stands(at: Offset): Boolean = windowBounds()?.contains(at) == true
}

internal class OpenerNode : StandingNode(), CompositionLocalConsumerModifierNode {
    private var home: Openers? = null

    override fun onAttach() {
        home = currentValueOf(LocalOpeners)?.also { it.all += this }
    }

    override fun onDetach() {
        home?.all?.remove(this)
        home = null
    }

    fun within(anchor: Rect?): Boolean {
        val own = windowBounds() ?: return true
        return anchor != null && anchor.inflate(1f).let { own.left >= it.left && own.top >= it.top && own.right <= it.right && own.bottom <= it.bottom }
    }

    /** What is pressed in it, unless it cannot be now. */
    fun press(): PressNode? {
        var found: PressNode? = null
        traverseDescendants(PRESS) {
            found = it as PressNode
            TraverseDescendantsAction.CancelTraversal
        }
        return found?.takeIf { it.enabled }
    }
}

internal data object OpenerElement : ModifierNodeElement<OpenerNode>() {
    override fun create(): OpenerNode = OpenerNode()
    override fun update(node: OpenerNode) = Unit
    override fun InspectorInfo.inspectableProperties() {
        name = "opensMenu"
    }
}

/** The press of a part, for who presses it without the pointer being told. */
internal class PressNode(var source: MutableInteractionSource, var enabled: Boolean, var press: () -> Unit) : Modifier.Node(), TraversableNode {
    override val traverseKey: Any get() = PRESS
}

internal data class PressElement(val source: MutableInteractionSource, val enabled: Boolean, val press: () -> Unit) : ModifierNodeElement<PressNode>() {
    override fun create(): PressNode = PressNode(source, enabled, press)
    override fun update(node: PressNode) {
        node.source = source
        node.enabled = enabled
        node.press = press
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "press"
    }
}

/** Something that floats over the rest of its layer. */
internal class CoverNode : StandingNode(), TraversableNode, CompositionLocalConsumerModifierNode {
    private var home: Openers? = null
    override val traverseKey: Any get() = COVER

    override fun onAttach() {
        home = currentValueOf(LocalOpeners)?.also { it.covers += this }
    }

    override fun onDetach() {
        home?.covers?.remove(this)
        home = null
    }
}

internal data object CoverElement : ModifierNodeElement<CoverNode>() {
    override fun create(): CoverNode = CoverNode()
    override fun update(node: CoverNode) = Unit
    override fun InspectorInfo.inspectableProperties() {
        name = "floats"
    }
}

/** Keeps the popup over the whole window, and where it was opened from: its content is placed in it by [WideLayer]. */
internal class WholeWindow : PopupPositionProvider {
    var anchor: IntRect? by mutableStateOf(null)

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        anchor = anchorBounds
        return IntOffset.Zero
    }
}

/** A popup's [content] at its [place] in a layer as large as the window, which hears the presses beside it and passes on those for another of the [openers]. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun WideLayer(window: WholeWindow, place: PopupPositionProvider, openers: Openers, onClose: () -> Unit, content: @Composable () -> Unit) {
    val close by rememberUpdatedState(onClose)
    // A menu at the pointer belongs to no button, whatever it opens in.
    val free by rememberUpdatedState(place is AtPlace)
    var over by remember { mutableStateOf<PressNode?>(null) }
    val pointed = over
    if (pointed != null) DisposableEffect(pointed) {
        val source = pointed.source
        val enter = HoverInteraction.Enter()
        source.tryEmit(enter)
        onDispose { source.tryEmit(HoverInteraction.Exit(enter)) }
    }
    Layout({
        Box(
            Modifier.fillMaxSize().pointerHoverIcon(if (over == null) PointerIcon.Default else PointerIcon.Hand).pointerInput(openers, window) {
                fun opener(at: Offset): PressNode? = openers.at(at, window.anchor?.takeUnless { free }?.let { Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) })?.press()
                awaitPointerEventScope {
                    var pressed: PressNode? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.first()
                        val here = if (event.type == PointerEventType.Exit) null else opener(change.position)
                        over = here
                        if (change.pressed && !change.previousPressed) {
                            pressed = here.takeUnless { event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed }
                            if (pressed == null) close()
                        } else if (!change.pressed && change.previousPressed) {
                            val on = pressed ?: continue
                            pressed = null
                            close()
                            if (on === here) on.press()
                        }
                    }
                }
            },
        )
        Box { content() }
    }) { parts, constraints ->
        val (beside, shown) = parts
        val room = IntSize(constraints.maxWidth, constraints.maxHeight)
        val ground = beside.measure(constraints)
        val popup = shown.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(room.width, room.height) {
            ground.place(0, 0)
            window.anchor?.let { popup.place(place.calculatePosition(it, room, layoutDirection, IntSize(popup.width, popup.height))) }
        }
    }
}

/** A place that is a point, not a side of what it is opened from. */
internal interface AtPlace
