package com.isycat.compose.ditto

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.round
import androidx.compose.ui.window.PopupPositionProvider

/** The side of its owner a popup opens on; where the window has no room there it takes the other. */
public enum class Side { Below, Above, Right, Left }

/** How a popup stands along that side: at its owner's start, middle or end. */
public enum class Along { Start, Middle, End }

/**
 * Where a popup of [size] opens: [gap] from [owner] on [side], turned to the other side where the window ends, and moved
 * along only as far as the window's end asks for, [margin] clear of it. All in pixels.
 */
internal fun placeBeside(owner: IntRect, size: IntSize, window: IntSize, side: Side, along: Along, gap: Int, margin: Int = 0): IntOffset {
    fun fits(s: Side) = when (s) {
        Side.Below -> owner.bottom + gap + size.height <= window.height - margin
        Side.Above -> owner.top - gap - size.height >= margin
        Side.Right -> owner.right + gap + size.width <= window.width - margin
        Side.Left -> owner.left - gap - size.width >= margin
    }
    val other = when (side) {
        Side.Below -> Side.Above
        Side.Above -> Side.Below
        Side.Right -> Side.Left
        Side.Left -> Side.Right
    }
    val on = if (!fits(side) && fits(other)) other else side
    fun along(from: Int, to: Int, length: Int) = when (along) {
        Along.Start -> from
        Along.Middle -> (from + to - length) / 2
        Along.End -> to - length
    }
    val x = when (on) {
        Side.Right -> owner.right + gap
        Side.Left -> owner.left - gap - size.width
        else -> along(owner.left, owner.right, size.width)
    }
    val y = when (on) {
        Side.Below -> owner.bottom + gap
        Side.Above -> owner.top - gap - size.height
        else -> along(owner.top, owner.bottom, size.height)
    }
    return IntOffset(within(x, size.width, window.width, margin), within(y, size.height, window.height, margin))
}

/** [at] moved so that [length] from it lies within [room], its start kept in where both ends cannot be. */
internal fun within(at: Int, length: Int, room: Int, margin: Int = 0): Int = at.coerceAtMost(room - margin - length).coerceAtLeast(margin)

/** Where the panel stands that a part is in. */
internal class PanelAround {
    var at: IntRect? = null
}

/** Whether the panel round this was dragged to a height of its own, and so may have room under what it holds. */
internal val LocalPanelSized = compositionLocalOf { false }

internal val LocalPanelAround = staticCompositionLocalOf<PanelAround?> { null }

/** Tells what is in a panel where that panel is, for what opens [clear] of it. */
internal fun Modifier.tellsWhere(around: PanelAround): Modifier = onGloballyPositioned { around.at = IntRect(it.positionInWindow().round(), it.size) }

/** Opens at [side] of its owner, or, with [clear], of the whole panel that its owner is in, so that the panel's other values stay in sight. */
internal class Beside(private val side: Side, private val along: Along, private val gap: Int, private val margin: Int = 0, private val clear: PanelAround? = null) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset =
        placeBeside(clear?.at?.let { IntRect(it.left, anchorBounds.top, it.right, anchorBounds.bottom) } ?: anchorBounds, popupContentSize, windowSize, side, along, gap, margin)
}

/**
 * Opens where [first] says and keeps its top there while it is open, so that rows that come and go below the pointer move none
 * above them. It moves only as far as it must to stay in the window, or as its owner moves.
 */
internal class KeepsTop(private val first: PopupPositionProvider) : PopupPositionProvider {
    private var owner: IntRect? = null
    private var room: IntSize? = null
    private var top = 0

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val at = first.calculatePosition(anchorBounds, windowSize, layoutDirection, popupContentSize)
        if (popupContentSize.height == 0) return at
        if (owner != anchorBounds || room != windowSize) {
            owner = anchorBounds
            room = windowSize
            top = at.y
        }
        return IntOffset(at.x, within(top, popupContentSize.height, windowSize.height))
    }
}
