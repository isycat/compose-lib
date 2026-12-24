package com.isycat.compose.behaviour

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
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

internal class Beside(private val side: Side, private val along: Along, private val gap: Int, private val margin: Int = 0) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset =
        placeBeside(anchorBounds, popupContentSize, windowSize, side, along, gap, margin)
}
