package com.isycat.compose.window

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.isycat.compose.actions.IconButton
import com.isycat.compose.actions.IconSize
import com.isycat.compose.actions.box
import com.isycat.compose.behaviour.Along
import com.isycat.compose.behaviour.Beside
import com.isycat.compose.behaviour.LocalEscapes
import com.isycat.compose.behaviour.Side
import com.isycat.compose.behaviour.carries
import com.isycat.compose.popups.Menu
import com.isycat.compose.popups.MenuBody
import com.isycat.compose.popups.MenuEntry
import com.isycat.compose.popups.MenuItem
import com.isycat.compose.popups.MenuLine
import com.isycat.compose.popups.Tooltip
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.DittoMotion
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.floating
import kotlin.math.roundToInt

/** A tool of an [ActionBar]: [on] while it is the one in hand. */
public class Tool(
    public val name: String,
    public val icon: ImageVector,
    public val keys: List<String> = emptyList(),
    public val on: Boolean = false,
    public val enabled: Boolean = true,
    /** Why it cannot be used now. */
    public val why: String = "",
    /**
     * More of the same kind under it, in order of use, this one among them: fillet and chamfer, the kinds of cut. At most
     * seven. The one chosen becomes the button, which the program sees to.
     */
    public val family: List<Tool> = emptyList(),
    /** An operation's own colour. */
    public val color: Color = Color.Unspecified,
    public val onPick: () -> Unit,
)

/** Where an [ActionBar] stands: docked at an edge of the view, or where it was let go. A program keeps [saved]. */
@Stable
public class BarPlace(saved: String? = null) {
    public enum class At { Bottom, Top, Left, Right, Free }

    public var at: At by mutableStateOf(At.Bottom)
        internal set
    internal var free: DpOffset by mutableStateOf(DpOffset.Zero)

    init {
        val parts = saved.orEmpty().split('|')
        At.entries.firstOrNull { it.name == parts[0] }?.let { at = it }
        val x = parts.getOrNull(1)?.toFloatOrNull()
        val y = parts.getOrNull(2)?.toFloatOrNull()
        if (x != null && y != null) free = DpOffset(x.dp, y.dp)
    }

    public val saved: String get() = "$at|${free.x.value}|${free.y.value}"

    internal val upright get() = at == At.Left || at == At.Right
}

/**
 * The tools of the current place, floating over the view that it fills: the only home of a tool, and only where a hand
 * switches between several. [groups] are parted by a rule. Its grip docks it at any edge within 48 of it, upright at
 * the sides, or leaves it anywhere. Where it is too long, whole groups go under More, from its end; it never scrolls or
 * wraps. [end] is what finishes the place, as a main button does a sketch.
 *
 * [margins] keep clear what lies along the view's edges.
 */
@Composable
public fun ActionBar(groups: List<List<Tool>>, place: BarPlace, modifier: Modifier = Modifier, margins: PaddingValues = PaddingValues(16.dp), end: (@Composable () -> Unit)? = null) {
    val shown = groups.filter { it.isNotEmpty() }
    if (shown.isEmpty()) return
    var by by remember { mutableStateOf<Offset?>(null) }
    var stood by remember { mutableStateOf(Offset.Zero) }
    var ending by remember { mutableStateOf(IntSize.Zero) }
    val button = IconSize.Tool.box()
    BoxWithConstraints(modifier) {
        val upright = place.upright
        val density = LocalDensity.current
        val room = if (upright) maxHeight - margins.calculateTopPadding() - margins.calculateBottomPadding() else maxWidth - margins.calculateLeftPadding(LayoutDirection.Ltr) - margins.calculateRightPadding(LayoutDirection.Ltr)
        val finish = if (end == null) 0.dp else RULE + GAP * 2 + with(density) { (if (upright) ending.height else ending.width).toDp() }
        // The length with the first [count] groups on it: every piece has a size of its own, so it needs no trying out.
        fun long(count: Int): Dp {
            val tools = shown.take(count).sumOf { it.size } + if (count < shown.size) 1 else 0
            val rules = count - if (count < shown.size) 0 else 1
            return PADDING * 2 + GRIP + (button + GAP) * tools + (RULE + GAP) * rules + finish
        }
        val count = (shown.size downTo 2).firstOrNull { long(it) <= room } ?: 1
        val view = constraints.maxWidth to constraints.maxHeight
        Layout({
            Bar(shown.take(count), shown.drop(count).flatMap { listOf<MenuEntry>(MenuLine) + it.flatMap(::entriesOf) }, upright, end?.let { { Box(Modifier.onSizeChanged { size -> ending = size }) { it() } } }, place, { stood }, { view }) { by = it }
        }) { (bar), constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val left = margins.calculateLeftPadding(LayoutDirection.Ltr).roundToPx()
            val top = margins.calculateTopPadding().roundToPx()
            val right = width - margins.calculateRightPadding(LayoutDirection.Ltr).roundToPx()
            val bottom = height - margins.calculateBottomPadding().roundToPx()
            val measured = bar.measure(Constraints())
            val docked = when (place.at) {
                BarPlace.At.Bottom -> IntOffset((left + right - measured.width) / 2, bottom - measured.height)
                BarPlace.At.Top -> IntOffset((left + right - measured.width) / 2, top)
                BarPlace.At.Left -> IntOffset(left, (top + bottom - measured.height) / 2)
                BarPlace.At.Right -> IntOffset(right - measured.width, (top + bottom - measured.height) / 2)
                BarPlace.At.Free -> IntOffset(place.free.x.roundToPx().coerceIn(0, (width - measured.width).coerceAtLeast(0)), place.free.y.roundToPx().coerceIn(0, (height - measured.height).coerceAtLeast(0)))
            }
            stood = Offset(docked.x.toFloat(), docked.y.toFloat())
            val shift = by ?: Offset.Zero
            layout(width, height) { measured.place(docked.x + shift.x.roundToInt(), docked.y + shift.y.roundToInt()) }
        }
    }
}

private fun entriesOf(tool: Tool): List<MenuEntry> = (tool.family.ifEmpty { listOf(tool) }).map { MenuItem(it.name, it.icon, it.keys.joinToString("+"), it.on, it.enabled, it.why, iconColor = it.color, onClick = it.onPick) }

@Composable
private fun Bar(groups: List<List<Tool>>, more: List<MenuEntry>, upright: Boolean, end: (@Composable () -> Unit)?, place: BarPlace, stood: () -> Offset, view: () -> Pair<Int, Int>, onCarry: (Offset?) -> Unit) {
    // A bar's menus open into the view, away from the edge it stands at.
    val side = when (place.at) {
        BarPlace.At.Bottom -> Side.Above
        BarPlace.At.Top, BarPlace.At.Free -> Side.Below
        BarPlace.At.Left -> Side.Right
        BarPlace.At.Right -> Side.Left
    }
    val tools: @Composable () -> Unit = {
        Grip(upright, place, stood, view, onCarry)
        groups.forEachIndexed { at, group ->
            if (at > 0) Rule(upright)
            group.forEach { ToolButton(it, side = side) }
        }
        if (more.isNotEmpty()) {
            var open by remember { mutableStateOf(false) }
            Rule(upright)
            Box {
                IconButton(DittoIcons.MoreHoriz, Ditto.words.more, { open = !open }, size = IconSize.Tool, opensMenu = true, tipSide = side)
                if (open) Menu({ open = false }, side, Along.Middle, 10.dp) { more }
            }
        }
        if (end != null) {
            Rule(upright)
            end()
        }
    }
    FloatingContent {
        val long = if (Ditto.touch) 58.dp else 46.dp
        if (upright) Column(Modifier.floating(Floating.Bar).width(long).padding(vertical = PADDING), Arrangement.spacedBy(GAP), Alignment.CenterHorizontally) { tools() }
        else Row(Modifier.floating(Floating.Bar).height(long).padding(horizontal = PADDING), Arrangement.spacedBy(GAP), Alignment.CenterVertically) { tools() }
    }
}

@Composable
private fun Rule(upright: Boolean) {
    Spacer((if (upright) Modifier.padding(vertical = 4.dp).size(20.dp, 1.dp) else Modifier.padding(horizontal = 4.dp).size(1.dp, 20.dp)).background(Ditto.colors.outlineVariant))
}

@Composable
private fun Grip(upright: Boolean, place: BarPlace, stood: () -> Offset, view: () -> Pair<Int, Int>, onCarry: (Offset?) -> Unit) {
    val escapes = LocalEscapes.current
    val carry by rememberUpdatedState(onCarry)
    val density = LocalDensity.current
    var bar by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Tooltip(Ditto.words.move) {
        Box(
            (if (upright) Modifier.size(36.dp, GRIP) else Modifier.size(GRIP, 36.dp)).onGloballyPositioned { bar = it.parentLayoutCoordinates }.pointerHoverIcon(PointerIcon.Hand).pointerInput(place) {
                var gone = Offset.Zero
                carries(escapes, false, { by, _ -> gone = by; carry(by) }) { kept ->
                    if (kept) {
                        val size = bar?.size
                        val at = stood() + gone
                        val (width, height) = view()
                        val near = NEAR.toPx()
                        val away = mapOf(
                            BarPlace.At.Left to at.x, BarPlace.At.Top to at.y, BarPlace.At.Right to width - at.x - (size?.width ?: 0), BarPlace.At.Bottom to height - at.y - (size?.height ?: 0),
                        ).minBy { it.value }
                        place.at = if (away.value <= near) away.key else BarPlace.At.Free
                        place.free = with(density) { DpOffset(at.x.toDp(), at.y.toDp()) }
                    }
                    carry(null)
                }
            },
            Alignment.Center,
        ) { Icon(DittoIcons.DragIndicator, null, if (upright) Modifier.rotate(90f) else Modifier, 18.dp, Ditto.colors.outline) }
    }
}

/**
 * A tool's button. A press picks it; with a [Tool.family] it has the corner triangle, and holding it 280 ms, a right
 * press, its corner, or Alt with Down opens the family [side] of it. A hold may slide to one of them and let go there.
 */
@Composable
public fun ToolButton(tool: Tool, modifier: Modifier = Modifier, side: Side = Side.Above) {
    val held = tool.family.size > 1
    var open by remember { mutableStateOf(false) }
    var under by remember { mutableStateOf(-1) }
    var button by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var menu by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val now by rememberUpdatedState(tool)
    val row = with(LocalDensity.current) { Ditto.sizes.menuRow.toPx() }
    val edge = with(LocalDensity.current) { 4.dp.toPx() }
    // The row of the open family the pointer is over, found from where both lie in the window.
    fun rowAt(local: Offset): Int {
        val from = button?.takeIf { it.isAttached } ?: return -1
        val list = menu?.takeIf { it.isAttached } ?: return -1
        val at = from.positionInWindow() + local - list.positionInWindow()
        return if (at.x < 0 || at.x > list.size.width) -1 else ((at.y - edge) / row).let { if (it < 0) -1 else it.toInt() }.takeIf { it in now.family.indices } ?: -1
    }
    val holds = if (!held) Modifier else Modifier.onGloballyPositioned { button = it }.pointerInput(Unit) {
        awaitEachGesture {
            // Before the button itself: what opens the family must not press it too.
            // Whichever button it is, which awaitFirstDown would not tell.
            var down: PointerInputChange
            do down = awaitPointerEvent(PointerEventPass.Initial).changes.first() while (!down.changedToDownIgnoreConsumed())
            if (!now.enabled) return@awaitEachGesture
            val corner = down.position.x > size.width - CORNER.toPx() && down.position.y > size.height - CORNER.toPx()
            if (currentEvent.buttons.isSecondaryPressed || corner) {
                down.consume()
                open = true
            } else {
                val still = try {
                    withTimeout(DittoMotion.HOLD) {
                        while (true) if (awaitPointerEvent(PointerEventPass.Initial).changes.none { it.pressed }) break
                        false
                    }
                } catch (_: PointerEventTimeoutCancellationException) {
                    true
                }
                if (!still) return@awaitEachGesture
                open = true
            }
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.first()
                change.consume()
                under = rowAt(change.position)
                if (!change.pressed) break
            }
            now.family.getOrNull(under)?.takeIf { it.enabled }?.let {
                open = false
                it.onPick()
            }
            under = -1
        }
    }.onPreviewKeyEvent {
        val opens = it.type == KeyEventType.KeyDown && it.key == Key.DirectionDown && it.isAltPressed
        if (opens) open = true
        opens
    }
    Box(modifier.then(holds)) {
        IconButton(
            tool.icon, if (tool.enabled || tool.why.isEmpty()) tool.name else "${tool.name}: ${tool.why}", tool.onPick, size = IconSize.Tool, keys = tool.keys, on = tool.on || open, enabled = tool.enabled, opensMenu = held, tint = tool.color, tipSide = side,
        )
        if (open) {
            val gap = with(LocalDensity.current) { 10.dp.roundToPx() }
            Popup(remember(side, gap) { Beside(side, Along.Start, gap) }, { open = false }, PopupProperties(focusable = true, clippingEnabled = false)) {
                HoldMenu(tool, Modifier.onGloballyPositioned { menu = it }, under) { open = false }
            }
        }
    }
}

/** The family under a [Tool], the one the button shows lit. */
@Composable
internal fun HoldMenu(tool: Tool, modifier: Modifier = Modifier, under: Int = -1, onClose: () -> Unit) {
    MenuBody(
        tool.family.map { MenuItem(it.name, it.icon, it.keys.joinToString("+"), enabled = it.enabled, why = it.why, iconColor = it.color, onClick = it.onPick) }, onClose, modifier, least = 230.dp,
        lit = if (under >= 0) under else tool.family.indexOfFirst { it.icon == tool.icon && it.name == tool.name },
    )
}

private val PADDING = 6.dp
private val GAP = 2.dp
private val GRIP = 16.dp

/** A rule with the room at its sides. */
private val RULE = 9.dp

/** How far into a button its corner triangle takes a press. */
private val CORNER = 14.dp
