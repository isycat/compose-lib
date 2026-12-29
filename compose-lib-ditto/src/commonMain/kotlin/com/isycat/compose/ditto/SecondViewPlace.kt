package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Where a [SecondView] stands, how large it is, whether it is open and which of the two views it shows. What the person
 * changes is kept from run to run under its [key] by what holds the window ([LocalPanelsKept]), with nothing for a program
 * to do. It rests at the bottom right until it is moved, never leaves the window, and is no smaller than [least]. It is
 * open at first where [shown] says so.
 */
@Stable
public class SecondViewPlace(private val key: String, private val least: DpSize = DpSize(200.dp, 160.dp), shown: Boolean = true) {
    init {
        require('|' !in key && '\n' !in key) { "A second view's key is one line without |: $key" }
    }

    private val first = shown
    private var settled = false

    /** Whether the program or the person set it before what was kept had been read: that stays. */
    private var opened = false
    private var open by mutableStateOf(shown)
    private var exchanged by mutableStateOf(false)
    private var chosen by mutableStateOf(0)

    /** Whether it is open. The cross closes it. */
    public var shown: Boolean
        get() = open
        set(value) {
            if (!settled) opened = true
            open = value
        }

    /** Whether the two views have changed places: what was the main one is the small one now. Each keeps a size of its own. */
    public var swapped: Boolean
        get() = exchanged
        set(value) {
            exchanged = value
        }

    /** Which of the view's tabs shows, where it has them. */
    public var tab: Int
        get() = chosen
        set(value) {
            chosen = value
        }

    /** How far its bottom right corner is from where it rests. */
    private var moved by mutableStateOf(DpOffset.Zero)

    /** The sizes it was given by hand, by [swapped]. */
    private var sizes by mutableStateOf(emptyMap<Boolean, DpSize>())

    /** The window's size, the room it rests in and the size asked for it, from when it was last placed. */
    private var room = DpSize.Zero
    private var clear = DpRect(EDGE, EDGE, EDGE, EDGE)
    private var asked = DpSize.Zero

    /** Puts it back where it rests, at its first size. */
    public fun putBack() {
        moved = DpOffset.Zero
        sizes = emptyMap()
    }

    private val lastRight get() = room.width - EDGE
    private val lastBottom get() = room.height - EDGE
    private val restRight get() = room.width - clear.right
    private val restBottom get() = room.height - clear.bottom

    /** Where it stands in a window of [room], where [clear] is how far from each edge it rests and [asked] its size until it is given one. */
    internal fun stands(room: DpSize, clear: DpRect, asked: DpSize): DpRect {
        this.room = room
        this.clear = clear
        this.asked = asked
        return stands()
    }

    internal fun stands(): DpRect {
        val sized = sizes[swapped]
        val size = sized ?: asked
        // Until it is sized by hand it leaves free what stands below it, in a low window too.
        val low = if (sized == null) restBottom else lastBottom
        val width = size.width.within(least.width, lastRight - EDGE)
        val height = size.height.within(least.height, low - clear.top)
        val right = (restRight + moved.x).within(EDGE + width, lastRight)
        val bottom = (restBottom + moved.y).within(clear.top + height, lastBottom)
        return DpRect(right - width, bottom - height, right, bottom)
    }

    /** Moves it [by] so far from where it stood at [from]. */
    internal fun move(from: DpRect, by: DpOffset) {
        moved = DpOffset(from.right + by.x - restRight, from.bottom + by.y - restBottom)
        val now = stands()
        moved = DpOffset(now.right - restRight, now.bottom - restBottom)
    }

    /** Moves the edges of [grip] by so far from where they stood at [from]; the others stay. */
    internal fun size(from: DpRect, grip: Grip, by: DpOffset) {
        val left = if (grip.x < 0) (from.left + by.x).within(EDGE, from.right - least.width) else from.left
        val top = if (grip.y < 0) (from.top + by.y).within(clear.top, from.bottom - least.height) else from.top
        val right = if (grip.x > 0) (from.right + by.x).within(from.left + least.width, lastRight) else from.right
        val bottom = if (grip.y > 0) (from.bottom + by.y).within(from.top + least.height, lastBottom) else from.bottom
        sizes += swapped to DpSize(right - left, bottom - top)
        moved = DpOffset(right - restRight, bottom - restBottom)
    }

    /** Back to its first size; its bottom right corner stays. */
    internal fun unsize() {
        sizes -= swapped
    }

    /** Between [least] and [most]; [most] where there is no room for both, for then the window's edge holds. */
    private fun Dp.within(least: Dp, most: Dp): Dp = coerceAtLeast(least).coerceAtMost(most).coerceAtLeast(0.dp)

    /** All of it, as one line to keep. */
    internal val saved: String
        get() = SECOND_VIEW + listOf(key, open, exchanged, chosen, moved.x.value, moved.y.value, size(false), size(true)).joinToString("|")

    private fun size(swapped: Boolean) = sizes[swapped]?.let { "${it.width.value},${it.height.value}" }.orEmpty()

    /** [saved] in place of its own line in [before], whose others stay. */
    internal fun savedOver(before: String?): String =
        (before.orEmpty().lines().filter { it.isNotEmpty() && !it.startsWith("$SECOND_VIEW$key|") } + saved).joinToString("\n")

    /** Takes up what was [kept] in a run before, once. */
    internal fun takeUp(kept: PanelsKept) {
        if (settled) return
        settled = true
        val parts = kept.read()?.lines()?.firstOrNull { it.startsWith("$SECOND_VIEW$key|") }?.removePrefix(SECOND_VIEW)?.split('|')?.takeIf { it.size == 8 } ?: return
        if (!opened) open = parts[1].toBooleanStrictOrNull() ?: first
        exchanged = parts[2] == "true"
        chosen = parts[3].toIntOrNull() ?: 0
        val x = parts[4].toFloatOrNull()
        val y = parts[5].toFloatOrNull()
        if (x != null && y != null) moved = DpOffset(x.dp, y.dp)
        sizes = buildMap {
            for ((swapped, text) in listOf(false to parts[6], true to parts[7])) {
                val (width, height) = text.split(',').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 2 } ?: continue
                put(swapped, DpSize(width.dp, height.dp))
            }
        }
    }
}

/** What the line of a [SecondViewPlace] begins with, among those of [PanelsKept]. */
internal const val SECOND_VIEW = "view|"

/** The least it keeps from the window's edges, as panels do. */
private val EDGE = 10.dp

/** An edge or a corner that sizes it: -1 is the left or the top, 1 the right or the bottom. */
internal enum class Grip(val x: Int, val y: Int) {
    Left(-1, 0), Right(1, 0), Top(0, -1), Bottom(0, 1), TopLeft(-1, -1), TopRight(1, -1), BottomLeft(-1, 1), BottomRight(1, 1);

    val way: Resizes get() = if (y == 0) Resizes.Across else if (x == 0) Resizes.UpDown else if (x == y) Resizes.Falling else Resizes.Rising
    val place: Alignment
        get() = when (this) {
            Left -> Alignment.CenterStart
            Right -> Alignment.CenterEnd
            Top -> Alignment.TopCenter
            Bottom -> Alignment.BottomCenter
            TopLeft -> Alignment.TopStart
            TopRight -> Alignment.TopEnd
            BottomLeft -> Alignment.BottomStart
            BottomRight -> Alignment.BottomEnd
        }
}

/**
 * A [SecondView] that has its [place] by itself. It stands over the view it is given in, which it fills with nothing but
 * itself: at the bottom right first, dragged by its heading, sized by its corner and by any of its edges, as panels are; a
 * double press there undoes that.
 * It is always whole in the window, however small that becomes. [rests] is how far from each edge it rests, to be clear of
 * the panels and of what stands below; dragged, it goes over them, but never over what [rests] keeps at the top. [size]
 * is its size until the person gives it one. The cross closes it, and [SecondViewPlace.shown] opens it again.
 *
 * With [swaps] the heading has the button that exchanges the two views; [content] looks at [SecondViewPlace.swapped] for
 * which of them it is. [tabs] name the things it can show, and [SecondViewPlace.tab] is the one shown.
 */
@Composable
public fun SecondView(
    place: SecondViewPlace,
    name: String,
    modifier: Modifier = Modifier,
    size: DpSize = DpSize(360.dp, 280.dp),
    rests: PaddingValues = PaddingValues(10.dp),
    remark: String = "",
    swaps: Boolean = true,
    /** Makes it the main view, where there is nothing to exchange. */
    onExpand: (() -> Unit)? = null,
    tabs: List<String> = emptyList(),
    onClose: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    Keeps(place)
    if (!place.shown) return
    val drags = remember(place) { Drags(place) }
    Layout({
        Box(propagateMinConstraints = true) {
            SecondViewFrame(
                name, { place.shown = false; onClose() }, modifier, remark, if (swaps) ({ place.swapped = !place.swapped }) else null, onExpand, Modifier.pointerInput(drags) { drags.move(this) }, Modifier, tabs, place.tab,
                { place.tab = it }, content,
            )
            Box(Modifier.matchParentSize()) { Grip.entries.forEach { SizingEdge(it, drags) } }
        }
    }) { (view), constraints ->
        val room = DpSize(constraints.maxWidth.toDp(), constraints.maxHeight.toDp())
        val clear = DpRect(rests.calculateStartPadding(LayoutDirection.Ltr), rests.calculateTopPadding(), rests.calculateEndPadding(LayoutDirection.Ltr), rests.calculateBottomPadding())
        layout(constraints.maxWidth, constraints.maxHeight) {
            // Read here, so that a drag only places it anew.
            val at = place.stands(room, clear, size)
            view.measure(Constraints.fixed(at.width.roundToPx(), at.height.roundToPx())).place(at.left.roundToPx(), at.top.roundToPx())
        }
    }
}

/** The drags of a second view. Each is added up from where the view stood as it began, so that the view comes back to the pointer after it met an edge. */
private class Drags(private val place: SecondViewPlace) {
    private var from = place.stands()

    suspend fun move(scope: PointerInputScope) = scope.dragged { first, by ->
        if (first) from = place.stands()
        place.move(from, DpOffset(by.x.toDp(), by.y.toDp()))
    }

    fun size(grip: Grip, first: Boolean, by: DpOffset) {
        if (first) from = place.stands()
        place.size(from, grip, by)
    }

    fun unsize() = place.unsize()
}

/** Hears how far a drag has gone since the press, once that is [STILL]: less is a hand that shakes, so that a double press stays one. */
private suspend fun PointerInputScope.dragged(onDrag: PointerInputScope.(first: Boolean, by: Offset) -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    var by = Offset.Zero
    var begun = false
    drag(down.id) {
        by += it.positionChange()
        if (!begun && by.getDistance() < STILL.toPx()) return@drag
        it.consume()
        this@dragged.onDrag(!begun, by)
        begun = true
    }
}

/** What sizes the view at [grip], mostly outside its line: inside, the heading and the view take the pointer. The corners lie over the edges. */
@Composable
private fun BoxScope.SizingEdge(grip: Grip, drags: Drags) {
    val area = when {
        grip.y == 0 -> Modifier.offset(x = OUTSIDE * grip.x).width(OUTSIDE + INSIDE_EDGE).fillMaxHeight()
        grip.x == 0 -> Modifier.offset(y = OUTSIDE * grip.y).height(OUTSIDE + INSIDE_EDGE).fillMaxWidth()
        // This one is drawn, and taken anywhere on it.
        grip == Grip.BottomRight -> Modifier.offset(OUTSIDE, OUTSIDE).size(OUTSIDE + 14.dp)
        else -> Modifier.offset(OUTSIDE * grip.x, OUTSIDE * grip.y).size(OUTSIDE + 8.dp)
    }
    val light = remember { EdgeLight() }
    Box(Modifier.align(grip.place).then(area).resizes(grip.way, light, onReset = drags::unsize) { first, by -> drags.size(grip, first, by) })
    // Beside the round corners. A corner shows none, as the grip at the bottom right is drawn already.
    if (grip.y == 0) EdgeLine(light, Modifier.align(grip.place).padding(vertical = LINE_ENDS).width(2.dp).fillMaxHeight())
    if (grip.x == 0) EdgeLine(light, Modifier.align(grip.place).padding(horizontal = LINE_ENDS).height(2.dp).fillMaxWidth())
}

/** How far within its line an edge sizes it. */
private val INSIDE_EDGE = 3.dp

/** Has [place] kept by [LocalPanelsKept], first taking up what is there: before it is drawn, so that it doesn't jump. */
@Composable
private fun Keeps(place: SecondViewPlace) {
    val kept = LocalPanelsKept.current ?: return
    val last = remember(place, kept) {
        place.takeUp(kept)
        arrayOf(place.saved)
    }
    fun keep() {
        val now = place.saved
        if (now == last[0]) return
        last[0] = now
        kept.write(place.savedOver(kept.read()))
    }
    // Once a drag rests, not at each of its steps.
    LaunchedEffect(place, kept) {
        snapshotFlow { place.saved }.collectLatest {
            delay(RESTED_MILLIS)
            keep()
        }
    }
    DisposableEffect(place, kept) { onDispose { keep() } }
}
