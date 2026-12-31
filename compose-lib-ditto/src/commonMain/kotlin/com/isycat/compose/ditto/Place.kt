package com.isycat.compose.ditto

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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

/** How wide the inside of a floating panel is whose list scrolls itself, in pixels. */
internal class PanelInside {
    var width: Int by mutableIntStateOf(0)
}

/** The panel at whose foot a list that scrolls itself lies; null for any other list. */
internal val LocalPanelInside = compositionLocalOf<PanelInside?> { null }

/**
 * The room under the last row of a list that scrolls itself in a floating panel: as much as it has at its sides, so that the light on
 * that row stands as far from the panel's foot as from its edges. It scrolls with the rows, which are cut nowhere but at the panel's own edge.
 */
@Stable
internal class ListFoot(private val inside: PanelInside?) : PaddingValues {
    private var room by mutableStateOf(0.dp)

    /** Goes on the list inside of all padding it is given: what it is narrower than the panel stands at its two sides. */
    val measured: Modifier = if (inside == null) Modifier else Modifier.layout { list, given ->
        // Known before the rows are measured, which is what reads it.
        room = if (given.hasBoundedWidth) ((inside.width - given.maxWidth) / 2).coerceAtLeast(0).toDp() else 0.dp
        list.measure(given).run { layout(width, height) { place(0, 0) } }
    }

    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = 0.dp
    override fun calculateTopPadding(): Dp = 0.dp
    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = 0.dp
    override fun calculateBottomPadding(): Dp = room
}

/** The [ListFoot] of a list of [count] rows. One without any has none, or an empty strip would hang under the panel's heading. */
@Composable
internal fun rememberListFoot(count: Int): ListFoot {
    val inside = LocalPanelInside.current.takeIf { count > 0 }
    return remember(inside) { ListFoot(inside) }
}

internal val LocalPanelAround = staticCompositionLocalOf<PanelAround?> { null }

/** Tells what is in a panel where that panel is, for what opens [clear] of it. */
internal fun Modifier.tellsWhere(around: PanelAround): Modifier = onGloballyPositioned { around.at = IntRect(it.positionInWindow().round(), it.size) }

/** Opens at [side] of its owner, or, with [clear], of the whole panel that its owner is in, so that the panel's other values stay in sight. */
internal class Beside(private val side: Side, private val along: Along, private val gap: Int, private val margin: Int = 0, private val clear: PanelAround? = null, /** One too wide to stand from its owner's start ends where its owner does. */ private val turns: Boolean = false) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val end = turns && along == Along.Start && anchorBounds.left + popupContentSize.width > windowSize.width - margin && anchorBounds.right - popupContentSize.width >= margin
        val owner = clear?.at?.let { IntRect(it.left, anchorBounds.top, it.right, anchorBounds.bottom) } ?: anchorBounds
        return placeBeside(owner, popupContentSize, windowSize, side, if (end) Along.End else along, gap, margin)
    }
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

/** How tall the list may be that a field opens, so that it never lies over that field; unspecified where nothing asks for that. */
internal val LocalListRoom = compositionLocalOf { Dp.Unspecified }

/** The list a field that stands at [around] opens under it, or over it where only there is room: as tall as the roomier of the two has place for. */
@Composable
internal fun FieldList(around: PanelAround, onClose: () -> Unit, keys: Boolean = true, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val away = with(density) { 4.dp.roundToPx() }
    val window = LocalWindowInfo.current.containerSize.height
    val room = around.at?.takeIf { window > 0 }?.let { with(density) { (maxOf(window - it.bottom, it.top) - away).toDp() } }
    Layer(remember(away) { Beside(Side.Below, Along.Start, away, turns = true) }, onClose, focusable = keys) {
        CompositionLocalProvider(LocalListRoom provides (room?.coerceAtLeast(LEAST_ROOM) ?: Dp.Unspecified), content = content)
    }
}

/** A search and three rows. In a window with less than that the list lies over its field after all. */
private val LEAST_ROOM = 144.dp
