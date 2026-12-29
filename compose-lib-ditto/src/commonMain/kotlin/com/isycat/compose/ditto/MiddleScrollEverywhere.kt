// Compose tells what a view scrolls, and has the pointer shown, only among its own. Were that gone, this would not compile.
@file:Suppress("INVISIBLE_REFERENCE")

package com.isycat.compose.ditto

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.Nodes
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireLayoutNode
import androidx.compose.ui.platform.LocalPointerIconService
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.withContext

/**
 * Has everything that scrolls by Compose's own means scroll by the middle button too, a program's own lists as well as the
 * parts here. Compose asks for one of these at each such view and puts its node there, meant for what happens past the end
 * of what it scrolls: the one place that reaches them all, popups too. Past the end all stays as [inner] has it.
 */
internal data class MiddleScrollEverywhere(private val inner: OverscrollFactory?) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = MiddleScrollEffect(inner?.createOverscrollEffect())
}

private class MiddleScrollEffect(private val inner: OverscrollEffect?) : OverscrollEffect {
    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset =
        inner?.applyToScroll(delta, source, performScroll) ?: performScroll(delta)

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        if (inner != null) inner.applyToFling(velocity, performFling) else performFling(velocity)
    }

    override val isInProgress: Boolean get() = inner?.isInProgress == true

    override val node: DelegatableNode = MiddleScrollNode(inner?.node)
}

private class MiddleScrollNode(inner: DelegatableNode?) : DelegatingNode(), CompositionLocalConsumerModifierNode {
    init {
        if (inner != null) delegate(inner)
        delegate(SuspendingPointerInputModifierNode {
            val pointers = currentValueOf(LocalPointerIconService)
            var shown: PointerIcon? = null
            // What the view under the pointer last asked for, to show again.
            var under: PointerIcon? = null
            awaitPointerEventScope {
                middleScrolls(coroutineScope, currentValueOf(LocalPresses), ::way) { icon ->
                    if (pointers == null) return@middleScrolls
                    if (icon == null) pointers.setIcon(under) else {
                        pointers.getIcon().let { if (it != shown) under = it }
                        pointers.setIcon(icon)
                    }
                    shown = icon
                }
            }
        })
    }

    /** What this view scrolls, by what it tells a screen reader; null where all of it shows. */
    private fun way(): MiddleWay? {
        val view = requireLayoutNode()
        val told = view.semanticsConfiguration ?: return null
        val down = told.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.takeIf { it.maxValue() > 0f }
        val along = told.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)?.takeIf { it.maxValue() > 0f }
        if (down == null && along == null) return null
        // Each on its own: a view that scrolls both ways tells of only one of the two in its whole.
        val each = mutableListOf<suspend (Offset) -> Offset>()
        view.nodes.headToTail(Nodes.Semantics) { part ->
            SemanticsConfiguration().also { with(part) { it.applySemantics() } }.getOrNull(SemanticsActions.ScrollByOffset)?.let { each += it }
        }
        if (each.isEmpty()) return null
        val across = if (view.layoutDirection == LayoutDirection.Rtl) -1f else 1f
        return MiddleWay(vertical = down != null, horizontal = along != null) { by ->
            val offset = Offset(by.x * across * sign(along), by.y * sign(down))
            // What it has no more of goes on to the view around it, as the wheel does.
            withContext(AtOnce) { each.forEach { it(offset) } }
        }
    }

    private fun sign(range: ScrollAxisRange?) = if (range?.reverseScrolling == true) -1f else 1f
}

/** Compose scrolls by an animation where a screen reader asks. Here each frame's step is taken whole, in that frame. */
private val AtOnce = object : MotionDurationScale {
    override val scaleFactor: Float get() = 0f
} + object : MonotonicFrameClock {
    override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R = onFrame(0L)
}
