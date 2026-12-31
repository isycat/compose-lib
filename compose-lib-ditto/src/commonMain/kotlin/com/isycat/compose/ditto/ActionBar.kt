package com.isycat.compose.ditto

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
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
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * A tool of an [ActionBar]: [on] while it is the one in hand. [menu] is what a hold opens where that is more than a
 * [family]: what the tool can be set to, or do besides.
 */
public class Tool(
    public val name: String,
    public val icon: ImageVector,
    public val menu: (() -> List<MenuEntry>)?,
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
) {
    public constructor(
        name: String, icon: ImageVector, keys: List<String> = emptyList(), on: Boolean = false, enabled: Boolean = true, why: String = "", family: List<Tool> = emptyList(), color: Color = Color.Unspecified, onPick: () -> Unit,
    ) : this(name, icon, null, keys, on, enabled, why, family, color, onPick)
}

/** Where an [ActionBar] stands: docked at an edge of the view, or where it was let go. A program keeps [saved]. */
@Stable
public class BarPlace(saved: String? = null) {
    public enum class At { Bottom, Top, Left, Right, Free, TopLeft, TopRight, BottomLeft, BottomRight }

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

    /** Where its bar stands in the window, while there is one. */
    internal var covers: Rect? by mutableStateOf(null)

    public val saved: String get() = "$at|${free.x.value}|${free.y.value}"

    internal val upright get() = at.upright

    internal val keys = BarKeys()

    /**
     * Lets the tools of its bar hear [event], pressed or let go, in the view the bar is over: call it before what else the
     * view does with keys, never while a field is typed in. The key of a tool that has a [Tool.family] or a [Tool.menu]
     * then works as its button does: held 280 ms it opens that, and let go before it does what it always did, which is
     * [onTap] with the press as it came. All else is left alone. True where it was used, and then the view does nothing with it.
     *
     * [can] is asked as a key goes down and again as it opens the menu: false while the pointer draws or drags in the view.
     */
    public fun hears(event: KeyEvent, can: () -> Boolean = { true }, onTap: (KeyEvent) -> Unit): Boolean = keys.hears(event, can, onTap)
}

internal val BarPlace.At.upright get() = this == BarPlace.At.Left || this == BarPlace.At.Right

/** Where a bar of this [size] stands at a corner or the middle of an edge of [room]; null for one that floats free. */
private fun BarPlace.At.stands(room: IntRect, size: IntSize): IntOffset? {
    val (left, middle, right) = Triple(room.left, (room.left + room.right - size.width) / 2, room.right - size.width)
    val (top, half, bottom) = Triple(room.top, (room.top + room.bottom - size.height) / 2, room.bottom - size.height)
    return when (this) {
        BarPlace.At.Bottom -> IntOffset(middle, bottom)
        BarPlace.At.Top -> IntOffset(middle, top)
        BarPlace.At.Left -> IntOffset(left, half)
        BarPlace.At.Right -> IntOffset(right, half)
        BarPlace.At.TopLeft -> IntOffset(left, top)
        BarPlace.At.TopRight -> IntOffset(right, top)
        BarPlace.At.BottomLeft -> IntOffset(left, bottom)
        BarPlace.At.BottomRight -> IntOffset(right, bottom)
        BarPlace.At.Free -> null
    }
}

/**
 * Where a bar of this [size] docks when it is let go [at] a place of [view]: within [near] of the top or the bottom edge at that
 * edge's middle or its nearer corner, by thirds of the way it can go along it; within that of a side alone, upright at its middle.
 */
internal fun barLanding(at: Offset, size: IntSize, view: IntSize, near: Float): BarPlace.At {
    val far = Offset(view.width - at.x - size.width, view.height - at.y - size.height)
    val way = (view.width - size.width).coerceAtLeast(1)
    val along = if (at.x < way / 3f) -1 else if (at.x > way * 2 / 3f) 1 else 0
    val (down, up) = (far.y <= near) to (at.y <= near)
    return when {
        down && (!up || far.y <= at.y) -> if (along < 0) BarPlace.At.BottomLeft else if (along > 0) BarPlace.At.BottomRight else BarPlace.At.Bottom
        up -> if (along < 0) BarPlace.At.TopLeft else if (along > 0) BarPlace.At.TopRight else BarPlace.At.Top
        minOf(at.x, far.x) > near -> BarPlace.At.Free
        else -> if (at.x <= far.x) BarPlace.At.Left else BarPlace.At.Right
    }
}

/**
 * Tools that are a person's to arrange, too many for a bar to hold them all: the first group of an [ActionBar] has those
 * on it, and [rest] are under [name] at that group's end. A tool is dragged along the group, onto [name] to go under it, and
 * out of it to where it is to stand. [onPlace] hears it once, as it is let go: before how many of the group's tools it
 * comes, itself not counted, or null under [name]. The last one stays on the bar. [ToolStock]s tell tools apart by name.
 */
@Stable
public class ToolStock(
    /** What the button for [rest] is called: "More brushes". It is lit while one of them is in hand. */
    public val name: String,
    public val rest: List<Tool>,
    /** Said while a tool is held over it: "Drop to move to More brushes". */
    public val drop: String,
    /** Said in it while [rest] has none. */
    public val none: String,
    /** What a right press on a tool offers that has no [Tool.menu] of its own. */
    public val toolMenu: (Tool) -> List<MenuEntry> = { emptyList() },
    /** Stands under [rest], as putting back the first arrangement does. */
    public val menu: () -> List<MenuEntry> = { emptyList() },
    public val onPlace: (tool: Tool, before: Int?) -> Unit,
)

/**
 * The tools of the current place, floating over the view that it fills: the only home of a tool, and only where a hand
 * switches between several. [groups] are parted by a rule. Its grip docks it at the middle or a corner of the top
 * and bottom edges, or upright at the sides, within 48 of them, and leaves it anywhere else; while it is carried an outline shows where it would dock. Where it is too long, whole groups go under More, from its end, then the last tools of a first group too long by itself; it never scrolls or
 * wraps. [end] is what finishes the place, as a main button does a sketch.
 *
 * [margins] keep clear what lies along the view's edges.
 */
@Composable
public fun ActionBar(groups: List<List<Tool>>, place: BarPlace, modifier: Modifier = Modifier, margins: PaddingValues = PaddingValues(10.dp), end: (@Composable () -> Unit)? = null): Unit =
    StockedBar(groups, emptyList(), place, null, modifier, margins, end)

/**
 * An [ActionBar] that ends in [last], what a person came for, as what a sketch is made into: with too little room the
 * other groups go under More before these, whole and from the right, then the first group's tools one by one.
 */
@Composable
public fun ActionBar(groups: List<List<Tool>>, last: List<List<Tool>>, place: BarPlace, modifier: Modifier = Modifier, margins: PaddingValues = PaddingValues(10.dp), end: (@Composable () -> Unit)? = null): Unit =
    StockedBar(groups, last, place, null, modifier, margins, end)

/** An [ActionBar] whose first group a person arranges, from and into [stock]. */
@Composable
public fun ActionBar(groups: List<List<Tool>>, place: BarPlace, stock: ToolStock, modifier: Modifier = Modifier, margins: PaddingValues = PaddingValues(10.dp), end: (@Composable () -> Unit)? = null): Unit =
    StockedBar(groups, emptyList(), place, stock, modifier, margins, end)

@Composable
private fun StockedBar(groups: List<List<Tool>>, last: List<List<Tool>>, place: BarPlace, stock: ToolStock?, modifier: Modifier, margins: PaddingValues, end: (@Composable () -> Unit)?) {
    val fits = BarFit(groups.filter { it.isNotEmpty() }, last.filter { it.isNotEmpty() }, whole = stock != null)
    if (fits.all.isEmpty()) return
    DisposableEffect(place) { onDispose { place.covers = null } }
    place.keys.Runs()
    var by by remember { mutableStateOf<Offset?>(null) }
    var stood by remember { mutableStateOf(Offset.Zero) }
    var ending by remember { mutableStateOf(IntSize.Zero) }
    val button = IconSize.Tool.box()
    val carrying = remember { ToolCarrying() }
    var view by remember { mutableStateOf<LayoutCoordinates?>(null) }
    BoxWithConstraints(modifier.then(if (stock != null) Modifier.onGloballyPositioned { view = it } else Modifier)) {
        val upright = place.upright
        val density = LocalDensity.current
        val room = if (upright) maxHeight - margins.calculateTopPadding() - margins.calculateBottomPadding() else maxWidth - margins.calculateLeftPadding(LayoutDirection.Ltr) - margins.calculateRightPadding(LayoutDirection.Ltr)
        val finish = if (end == null) 0.dp else RULE + GAP * 2 + with(density) { (if (upright) ending.height else ending.width).toDp() }
        // Every piece has a size of its own, so it needs no trying out.
        val (out, under) = fits.within { out, more ->
            val tools = out.sumOf { it.size } + (if (more) 1 else 0) + if (stock != null) 1 else 0
            val rules = out.size - if (more) 0 else 1
            PADDING * 2 + GRIP + (button + GAP) * tools + (RULE + GAP) * rules + finish <= room
        }
        val extent = constraints.maxWidth to constraints.maxHeight
        Layout({
            Box(Modifier.onGloballyPositioned { place.covers = it.boundsInWindow() }) {
                CompositionLocalProvider(LocalBarKeys provides place.keys) { Bar(out, underMore(under), upright, end?.let { { Box(Modifier.onSizeChanged { size -> ending = size }) { it() } } }, place, stock, carrying, { stood }, { extent }) { by = it } }
            }
            if (by != null) Box(Modifier.landing(RoundedCornerShape(12.dp)))
        }) { parts, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val left = margins.calculateLeftPadding(LayoutDirection.Ltr).roundToPx()
            val top = margins.calculateTopPadding().roundToPx()
            val right = width - margins.calculateRightPadding(LayoutDirection.Ltr).roundToPx()
            val bottom = height - margins.calculateBottomPadding().roundToPx()
            val measured = parts[0].measure(Constraints())
            val clear = IntRect(left, top, right, bottom)
            val size = IntSize(measured.width, measured.height)
            val docked = place.at.stands(clear, size) ?: IntOffset(place.free.x.roundToPx().coerceIn(0, (width - measured.width).coerceAtLeast(0)), place.free.y.roundToPx().coerceIn(0, (height - measured.height).coerceAtLeast(0)))
            stood = Offset(docked.x.toFloat(), docked.y.toFloat())
            val shift = by ?: Offset.Zero
            val lands = parts.getOrNull(1)?.let { slot ->
                val at = barLanding(stood + shift, size, IntSize(width, height), NEAR.toPx())
                // Upright it is as long as it is wide lying down.
                val then = if (at.upright == upright) size else IntSize(size.height, size.width)
                at.stands(clear, then)?.let { slot.measure(Constraints.fixed(then.width, then.height)) to it }
            }
            layout(width, height) {
                lands?.let { (slot, to) -> slot.place(to) }
                measured.place(docked.x + shift.x.roundToInt(), docked.y + shift.y.roundToInt())
            }
        }
        if (stock != null) CarriedTool(carrying, view)
    }
}

/** What of a bar's [groups] and its [last] is out and what is under More. The first group stays [whole] where a person arranges it. */
private class BarFit(groups: List<List<Tool>>, last: List<List<Tool>>, private val whole: Boolean) {
    private val rest = groups.ifEmpty { last }
    private val last = if (groups.isEmpty()) emptyList() else last
    val all = rest + this.last

    /** The most that [fits], the second under More: whole groups go first, then the first one's tools, then the last groups. */
    fun within(fits: (out: List<List<Tool>>, more: Boolean) -> Boolean): Pair<List<List<Tool>>, List<List<Tool>>> {
        val first = rest.first()
        val fewer = if (whole) emptySequence() else (first.size - 1 downTo 1).asSequence()
        val beside = (rest.size downTo 1).asSequence().map { rest.take(it) + last } + fewer.map { listOf(first.take(it)) + last }
        val alone = if (last.isEmpty()) emptySequence() else sequenceOf(listOf(first)) + fewer.map { listOf(first.take(it)) }
        val ways = beside + alone
        val out = ways.firstOrNull { fits(it, it != all) } ?: ways.last()
        val ended = out.size > 1 && last.isNotEmpty() && out.last() === last.last()
        val from = if (ended) out.size - last.size else out.size
        val under = listOf(first.drop(out.first().size)) + rest.drop(from) + if (ended) emptyList() else last
        return out to under.filter { it.isNotEmpty() }
    }
}

private fun underMore(groups: List<List<Tool>>): List<MenuEntry> = groups.flatMap { listOf<MenuEntry>(MenuLine) + it.flatMap(::entriesOf) }

private fun entriesOf(tool: Tool): List<MenuEntry> = (tool.family.ifEmpty { listOf(tool) }).map { MenuItem(it.name, it.icon, written(it.keys), it.on, it.enabled, it.why, submenu = it.menu, iconColor = it.color, onClick = it.onPick) }

/** The bar itself. With no [place] a person cannot move it, so it has no grip. */
@Composable
private fun Bar(groups: List<List<Tool>>, more: List<MenuEntry>, upright: Boolean, end: (@Composable () -> Unit)?, place: BarPlace?, stock: ToolStock?, carrying: ToolCarrying?, stood: () -> Offset, view: () -> Pair<Int, Int>, moreOn: Boolean = false, onCarry: (Offset?) -> Unit) {
    // A bar's menus open into the view, away from the edge it stands at.
    val side = when (place?.at) {
        BarPlace.At.Bottom, BarPlace.At.BottomLeft, BarPlace.At.BottomRight -> Side.Above
        BarPlace.At.Top, BarPlace.At.TopLeft, BarPlace.At.TopRight, BarPlace.At.Free -> Side.Below
        BarPlace.At.Left, null -> Side.Right
        BarPlace.At.Right -> Side.Left
    }
    val tools: @Composable () -> Unit = {
        if (place != null) Grip(upright, place, stood, view, onCarry)
        groups.forEachIndexed { at, group ->
            if (at > 0) Rule(upright)
            if (at == 0 && stock != null && carrying != null) StockedGroup(group, stock, carrying, upright, side) else group.forEach { ToolButton(it, side = side) }
        }
        if (more.isNotEmpty()) {
            var open by remember { mutableStateOf(false) }
            Rule(upright)
            Box(Modifier.leavesKeyboard()) {
                IconButton(DittoIcons.MoreHoriz, Ditto.words.more, { open = !open }, size = IconSize.Tool, on = moreOn, opensMenu = true, tipSide = side)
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
        val held = if (stock != null && carrying != null) Modifier.onGloballyPositioned { carrying.bar = it.boundsInWindow() } else Modifier
        if (upright) Column(held.oneStop(arrows = true).floating(Floating.Bar).width(long).padding(vertical = PADDING), Arrangement.spacedBy(GAP), Alignment.CenterHorizontally) { tools() }
        else Row(held.oneStop(arrows = true).floating(Floating.Bar).height(long).padding(horizontal = PADDING), Arrangement.spacedBy(GAP), Alignment.CenterVertically) { tools() }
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
    Tooltip(Ditto.words.move) {
        Box(
            (if (upright) Modifier.size(36.dp, GRIP) else Modifier.size(GRIP, 36.dp)).pointerHoverIcon(PointerIcon.Hand).pointerInput(place) {
                var gone = Offset.Zero
                carries(escapes, false, { by, _ -> gone = by; carry(by) }) { kept ->
                    if (kept) {
                        val size = place.covers?.let { IntSize(it.width.roundToInt(), it.height.roundToInt()) }
                        val at = stood() + gone
                        val (width, height) = view()
                        place.at = barLanding(at, size ?: IntSize.Zero, IntSize(width, height), NEAR.toPx())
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
 * press, its corner, or Alt with Down opens the family [side] of it, and so does holding its key in the view of its bar ([BarPlace.hears]). A hold may slide to one of them and let go there. A
 * [Tool.menu] opens in the same ways and stays open.
 */
@Composable
public fun ToolButton(tool: Tool, modifier: Modifier = Modifier, side: Side = Side.Above): Unit = HeldTool(tool, modifier, side, carried = false)

/**
 * An upright [ActionBar] that stays where the program puts it, at a view's edge with the panel of the tool in hand beside
 * it: the same bar without its grip. Its last tools are under More where it has no room for them, one by one rather than by
 * the group, as a mode may have a dozen in one.
 */
@Composable
public fun ToolStrip(groups: List<List<Tool>>, modifier: Modifier = Modifier) {
    val shown = groups.filter { it.isNotEmpty() }
    if (shown.isEmpty()) return
    val button = IconSize.Tool.box()
    BoxWithConstraints(modifier) {
        val all = shown.sumOf { it.size }
        fun first(count: Int): List<List<Tool>> {
            var left = count
            return shown.map { group -> group.take(left).also { left -= it.size } }.filter { it.isNotEmpty() }
        }
        fun long(count: Int): Dp {
            val more = if (count < all) 1 else 0
            return PADDING * 2 + (button + GAP) * (count + more) + (RULE + GAP) * (first(count).size - 1 + more) - GAP
        }
        val count = (all downTo 2).firstOrNull { long(it) <= maxHeight } ?: 1
        var skip = count
        val rest = shown.map { group -> group.drop(skip).also { skip = (skip - group.size).coerceAtLeast(0) } }.filter { it.isNotEmpty() }
        Bar(first(count), underMore(rest), upright = true, end = null, place = null, stock = null, carrying = null, stood = { Offset.Zero }, view = { 0 to 0 }, moreOn = rest.any { group -> group.any { it.on } }) {}
    }
}

/** A [ToolButton]. One that is [carried] when the pointer moves is not held then, however long that takes. */
@Composable
private fun HeldTool(tool: Tool, modifier: Modifier, side: Side, carried: Boolean) {
    val held = tool.family.size > 1 || tool.menu != null
    var open by remember { mutableStateOf(false) }
    var under by remember { mutableStateOf(-1) }
    var button by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var menu by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val now by rememberUpdatedState(tool)
    val keys = LocalBarKeys.current
    if (held && keys != null) DisposableEffect(keys) {
        val keyed = KeyedTool({ now }) { open = true }
        keys.tools += keyed
        onDispose { keys.tools -= keyed }
    }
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
                        while (true) {
                            val changes = awaitPointerEvent(PointerEventPass.Initial).changes
                            if (changes.none { it.pressed } || carried && (changes.first().position - down.position).getDistance() > viewConfiguration.touchSlop / 2) break
                        }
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
    Box(modifier.leavesKeyboard().then(holds)) {
        // A press on it takes the tool, and only holding it opens the menu.
        CompositionLocalProvider(LocalOpeners provides null) {
            IconButton(
                tool.icon, tool.name, tool.onPick, size = IconSize.Tool, keys = tool.keys, on = tool.on || open, enabled = tool.enabled, opensMenu = held, tint = tool.color, tipSide = side, why = tool.why,
            )
        }
        if (open && tool.menu != null) Menu({ open = false }, side, Along.Start, 10.dp, entries = tool.menu)
        else if (open) {
            val gap = with(LocalDensity.current) { 10.dp.roundToPx() }
            Layer(remember(side, gap) { Beside(side, Along.Start, gap) }, { open = false }, focusable = true) {
                val rows = remember { FocusRequester() }
                LaunchedEffect(Unit) { rows.requestFocus() }
                HoldMenu(tool, Modifier.onGloballyPositioned { menu = it }.focusRequester(rows), under) { open = false }
            }
        }
    }
}

/** The family under a [Tool], the one the button shows lit. */
@Composable
internal fun HoldMenu(tool: Tool, modifier: Modifier = Modifier, under: Int = -1, onClose: () -> Unit) {
    MenuBody(
        tool.family.map { MenuItem(it.name, it.icon, written(it.keys), checked = it.icon == tool.icon && it.name == tool.name, enabled = it.enabled, why = it.why, iconColor = it.color, onClick = it.onPick) }, onClose, modifier, least = 230.dp,
        lit = if (under >= 0) under else tool.family.indexOfFirst { it.icon == tool.icon && it.name == tool.name },
    )
}

/** A tool of a [ToolStock] that is carried, with the pointer [at] this place of the window. */
private class CarriedOff(val tool: Tool, val at: Offset)

/** Where the tools a person arranges stand in the window, and which of them is carried. */
@Stable
private class ToolCarrying {
    var carried by mutableStateOf<CarriedOff?>(null)
    val slots = mutableMapOf<String, Rect>()
    var bar = Rect.Zero
    var more = Rect.Zero

    /** Where the carried one would come to: before how many of [group], more than there are for under More, or null where nothing would change. */
    fun landing(group: List<Tool>, upright: Boolean, density: Density): Int? {
        val held = carried ?: return null
        val from = group.indexOfFirst { it.name == held.tool.name }
        val (nearMore, nearBar) = with(density) { 10.dp.toPx() to 24.dp.toPx() }
        if (more.inflate(nearMore).contains(held.at)) return UNDER_MORE.takeIf { from >= 0 && group.size > 1 }
        if (from < 0 && !bar.inflate(nearBar).contains(held.at)) return null
        val before = group.count { tool -> slots[tool.name]?.center?.let { if (upright) it.y < held.at.y else it.x < held.at.x } == true }
        return before.takeUnless { from >= 0 && before - from in 0..1 }
    }
}

private const val UNDER_MORE = Int.MAX_VALUE

/** The first group of a bar that has a [stock], with the button for the rest at its end and a line where a carried tool lands. */
@Composable
private fun StockedGroup(group: List<Tool>, stock: ToolStock, carrying: ToolCarrying, upright: Boolean, side: Side) {
    val density = LocalDensity.current
    val landing = carrying.landing(group, upright, density)
    var open by remember { mutableStateOf(false) }
    val line: @Composable () -> Unit = { Spacer((if (upright) Modifier.size(24.dp, 2.dp) else Modifier.size(2.dp, 24.dp)).background(Ditto.colors.primary, RoundedCornerShape(1.dp))) }
    fun drop(tool: Tool) {
        val to = carrying.landing(group, upright, density) ?: return
        val from = group.indexOfFirst { it.name == tool.name }
        stock.onPlace(tool, if (to == UNDER_MORE) null else if (from in 0..<to) to - 1 else to)
        open = false
    }
    group.forEachIndexed { at, tool ->
        key(tool.name) {
            if (landing == at) line()
            val lifted = carrying.carried?.tool?.name == tool.name
            ContextMenu({ if (tool.menu == null) stock.toolMenu(tool) else emptyList() }) {
                HeldTool(tool, Modifier.onGloballyPositioned { carrying.slots[tool.name] = it.boundsInWindow() }.alpha(if (lifted) 0.35f else 1f).carriesTool(tool, carrying, { drop(it) }), side, carried = true)
            }
        }
    }
    if (landing == group.size) line()
    val drops = landing == UNDER_MORE
    Box(Modifier.leavesKeyboard().onGloballyPositioned { carrying.more = it.boundsInWindow() }.then(if (drops) Modifier.insideLine(2.dp, Ditto.colors.primary, RoundedCornerShape(8.dp)) else Modifier)) {
        IconButton(DittoIcons.MoreHoriz, stock.name, { open = !open }, size = IconSize.Tool, on = open || drops || stock.rest.any { it.on }, tipSide = side)
        val gap = with(density) { 10.dp.roundToPx() }
        if (drops) Layer(remember(side, gap) { Beside(side, Along.Middle, gap) }) { TooltipSurface(stock.drop) }
        if (open) {
            Layer(remember(side, gap) { Beside(side, Along.Middle, gap) }, { open = false }, focusable = true) {
                val keys = remember { FocusRequester() }
                LaunchedEffect(Unit) { keys.requestFocus() }
                val rows = stock.rest.associateBy { it.name }
                MenuBody(
                    stock.rest.flatMap { entriesOf(it) }.ifEmpty { listOf(MenuNote(stock.none)) } + stock.menu().let { if (it.isEmpty()) it else listOf(MenuLine) + it }, { open = false }, Modifier.focusRequester(keys), least = 230.dp,
                    onRow = { row -> rows[row.text]?.let { Modifier.carriesTool(it, carrying, { drop(it) }) } ?: Modifier },
                )
            }
        }
    }
}

/** Lets [tool] be carried from here, and says to [onDrop] when it is let go. */
@Composable
private fun Modifier.carriesTool(tool: Tool, carrying: ToolCarrying, onDrop: (Tool) -> Unit): Modifier {
    val escapes = LocalEscapes.current
    val now by rememberUpdatedState(tool)
    val drop by rememberUpdatedState(onDrop)
    val here = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onGloballyPositioned { here[0] = it }.pointerInput(carrying) {
        carries(escapes, true, { by, press -> here[0]?.takeIf { it.isAttached }?.let { carrying.carried = CarriedOff(now, it.localToWindow(press) + by) } }) { kept ->
            if (kept) drop(now)
            carrying.carried = null
        }
    }
}

private fun Modifier.centeredAt(point: Offset) = layout { measurable, _ ->
    val placed = measurable.measure(Constraints())
    layout(0, 0) { placed.place((point.x - placed.width / 2f).roundToInt(), (point.y - placed.height / 2f).roundToInt()) }
}

/** The tile of the tool that is carried, off the pointer so that the line where it lands shows. */
@Composable
private fun CarriedTool(carrying: ToolCarrying, view: LayoutCoordinates?) {
    val held = carrying.carried ?: return
    val corner = view?.takeIf { it.isAttached }?.positionInWindow() ?: return
    val density = LocalDensity.current
    val middle = held.at - corner - with(density) { Offset(22.dp.toPx(), 12.dp.toPx()) }
    FloatingContent {
        Box(Modifier.centeredAt(middle).size(36.dp).floating(Floating.Tooltip), Alignment.Center) { Icon(held.tool.icon, null, size = 20.dp, tint = Ditto.colors.onSurface) }
    }
}

private val PADDING = 6.dp
private val GAP = 2.dp
private val GRIP = 16.dp

/** A rule with the room at its sides. */
private val RULE = 9.dp

/** How far into a button its corner triangle takes a press. */
private val CORNER = 14.dp
