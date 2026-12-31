package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** One of the panels a [PanelArea] places: a [Panel] by its [key], under which its place is kept. */
public class PanelSpec(
    public val key: String,
    public val title: String,
    /** Hears a new [title], typed in the heading: F2 in the panel begins that, Rename in the heading's menu, and a slow second press on it where there is nothing to fold. */
    public val onRename: ((String) -> Unit)?,
    public val icon: ImageVector? = null,
    public val actions: @Composable RowScope.() -> Unit = {},
    /** The program's own entries, over what every panel's heading can do. */
    public val menu: () -> List<MenuEntry> = { emptyList() },
    /** It shows one named thing: [menu] is that thing's own, with what every panel can do under it. */
    public val named: Boolean = false,
    public val scrolls: Boolean = true,
    /** For an [icon] whose colour says its kind, as in a tree; without, the quiet ink. */
    public val iconColor: Color = Color.Unspecified,
    /** There is nothing in it, as [Panel] has it. */
    public val empty: Boolean = false,
    /** Its heading folds it. Not so for a panel that a cross among its [actions] closes, as find and replace: it has no arrow and is never folded. */
    public val folds: Boolean = true,
    public val content: @Composable ColumnScope.() -> Unit,
) {
    public constructor(
        key: String, title: String, icon: ImageVector? = null, actions: @Composable RowScope.() -> Unit = {}, menu: () -> List<MenuEntry> = { emptyList() }, named: Boolean = false,
        scrolls: Boolean = true, iconColor: Color = Color.Unspecified, empty: Boolean = false, folds: Boolean = true, content: @Composable ColumnScope.() -> Unit,
    ) : this(key, title, null, icon, actions, menu, named, scrolls, iconColor, empty, folds, content)

    @Deprecated("Kept for programs built against 1.0.64", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: String, title: String, icon: ImageVector? = null, actions: @Composable RowScope.() -> Unit = {}, menu: () -> List<MenuEntry> = { emptyList() }, named: Boolean = false,
        scrolls: Boolean = true, iconColor: Color = Color.Unspecified, empty: Boolean = false, content: @Composable ColumnScope.() -> Unit,
    ) : this(key, title, null, icon, actions, menu, named, scrolls, iconColor, empty, true, content)

    @Deprecated("Kept for programs built against 1.0.64", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: String, title: String, onRename: ((String) -> Unit)?, icon: ImageVector? = null, actions: @Composable RowScope.() -> Unit = {}, menu: () -> List<MenuEntry> = { emptyList() },
        named: Boolean = false, scrolls: Boolean = true, iconColor: Color = Color.Unspecified, empty: Boolean = false, content: @Composable ColumnScope.() -> Unit,
    ) : this(key, title, onRename, icon, actions, menu, named, scrolls, iconColor, empty, true, content)

    @Deprecated("Kept for programs built against 1.0.14", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: String, title: String, icon: ImageVector? = null, actions: @Composable RowScope.() -> Unit = {}, menu: () -> List<MenuEntry> = { emptyList() }, named: Boolean = false,
        scrolls: Boolean = true, iconColor: Color = Color.Unspecified, content: @Composable ColumnScope.() -> Unit,
    ) : this(key, title, null, icon, actions, menu, named, scrolls, iconColor, false, true, content)

    @Deprecated("Kept for programs built against 1.0.14", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: String, title: String, onRename: ((String) -> Unit)?, icon: ImageVector? = null, actions: @Composable RowScope.() -> Unit = {}, menu: () -> List<MenuEntry> = { emptyList() },
        named: Boolean = false, scrolls: Boolean = true, iconColor: Color = Color.Unspecified, content: @Composable ColumnScope.() -> Unit,
    ) : this(key, title, onRename, icon, actions, menu, named, scrolls, iconColor, false, true, content)

    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: String, title: String, icon: ImageVector? = null, actions: @Composable RowScope.() -> Unit = {}, menu: () -> List<MenuEntry> = { emptyList() }, named: Boolean = false,
        scrolls: Boolean = true, content: @Composable ColumnScope.() -> Unit,
    ) : this(key, title, null, icon, actions, menu, named, scrolls, Color.Unspecified, false, true, content)

    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: String, title: String, onRename: ((String) -> Unit)?, icon: ImageVector? = null, actions: @Composable RowScope.() -> Unit = {}, menu: () -> List<MenuEntry> = { emptyList() },
        named: Boolean = false, scrolls: Boolean = true, content: @Composable ColumnScope.() -> Unit,
    ) : this(key, title, onRename, icon, actions, menu, named, scrolls, Color.Unspecified, false, true, content)
}

/**
 * Panels that share one place, as tabs in one heading: [front] shows. [width] is a floating one's own; a docked one is as wide
 * as its column. [low], it stands in the stack at the foot of its side.
 */
internal data class Slot(
    val keys: List<String>,
    val side: Edge,
    val at: DpOffset? = null,
    val folded: Boolean = false,
    val height: Dp? = null,
    val front: String = keys.first(),
    val width: Dp? = null,
    val low: Boolean = false,
)

/** Where a panel carried by its heading would come to if it were let go. */
internal sealed interface Landing {
    /** At [side], in the stack at its top or, [low], at its foot: before the slot of [before], or last. */
    data class Beside(val side: Edge, val before: String?, val low: Boolean = false) : Landing
    data class Onto(val key: String) : Landing
    data class Free(val at: DpOffset) : Landing
}

/** How the panels stand, which areas that are there at the same time have in common. */
private class PanelLayout(slots: List<Slot>) {
    var slots: List<Slot> by mutableStateOf(slots)
    var widths: Map<Edge, Dp> by mutableStateOf(emptyMap())
    var hidden: Boolean by mutableStateOf(false)

    /** Whether what was kept is taken up, or not for these. */
    var settled = false

    /** What the program did to them before they were first drawn, which holds whatever was kept. */
    val asked = mutableListOf<() -> Unit>()
}

/**
 * Where a program's panels stand: [left] and [right] at first, from the top. What the person changes is kept from run to
 * run by what holds the window ([LocalPanelsKept]), with nothing for a program to do. [saved] is how they stand at first:
 * always the same text for a layout of the program's own, over which what was kept holds; or what this gave as [saved] in
 * the run before, from a program that keeps it itself, and then that holds. It changes nothing about panels it doesn't
 * name. Those of [folded] are folded at first, and a column is as wide as [wide] says until it is sized. Each side has two
 * stacks, one from its top down and one that stands on its foot; those of [low] begin in the latter.
 */
@Stable
public class PanelPlaces(private val left: List<String>, private val right: List<String>, private val folded: Set<String>, private val wide: Map<Edge, Dp>, private val low: Set<String>, saved: String? = null) {
    public constructor(left: List<String>, right: List<String>, folded: Set<String>, wide: Map<Edge, Dp> = emptyMap(), saved: String? = null) : this(left, right, folded, wide, emptySet(), saved)

    public constructor(left: List<String>, right: List<String>, saved: String? = null) : this(left, right, emptySet(), emptyMap(), emptySet(), saved)

    private fun first() = left.map { Slot(listOf(it), Edge.Left, folded = it in folded, low = it in low) } + right.map { Slot(listOf(it), Edge.Right, folded = it in folded, low = it in low) }

    private var layout = PanelLayout(first())

    internal var slots: List<Slot>
        get() = layout.slots
        set(value) {
            layout.slots = value
        }

    internal var widths: Map<Edge, Dp>
        get() = layout.widths
        set(value) {
            layout.widths = value
        }

    /** Hides them all while the view needs the room. Tab does that by itself while the view has the keyboard ([ViewPanels]). */
    public var hidden: Boolean
        get() = layout.hidden
        set(value) {
            layout.hidden = value
        }

    /**
     * How much of the room under the right-hand column is there for the view's eye alone. The column takes it when its
     * panels are too tall without it or one is docked at its foot, and [eyeBeside] says that the eye now stands beside the column.
     */
    public var eyeRoom: Dp by mutableStateOf(0.dp)

    /** Whether the right-hand column has taken the [eyeRoom], so that the eye belongs beside it. */
    public var eyeBeside: Boolean by mutableStateOf(false)
        internal set

    init {
        if (saved != null) read(saved)
    }

    /** Tells the [saved] they began with from another, in what is kept of them. */
    private var began: String = "$BEGAN|${saved?.let { "${it.length}.${it.hashCode()}" }.orEmpty()}|"

    private var settled: Boolean
        get() = layout.settled
        set(value) {
            layout.settled = value
        }

    private val asked: MutableList<() -> Unit> get() = layout.asked

    /**
     * The same places for another [PanelArea] that is there at the same time, as each document kept open has one: what is
     * moved, sized, folded or hidden in one is so in all. Where they are drawn ([bounds], [covered]) and the view's eye are each
     * area's own. Make one for each area and keep it as long as the area.
     */
    public fun another(): PanelPlaces = PanelPlaces(left, right, folded, wide, low).also {
        it.layout = layout
        it.began = began
    }

    /**
     * Takes up what was [kept] in a run before, once. Not where the program hands back another text than it did then: it
     * keeps their places itself.
     */
    internal fun takeUp(kept: PanelsKept) {
        if (settled) return
        settled = true
        val text = kept.read() ?: return
        val known = (left + right).toSet()
        val then = text.lines().firstOrNull { line -> line.startsWith("$BEGAN|") && line.substringAfterLast('|').split(',').any { it in known } }
        if (then?.startsWith(began) != true) return
        read(text)
        asked.forEach { it() }
    }

    /** They stand as the program put them now, whatever was kept. */
    internal fun settle() {
        settled = true
    }

    /** [saved] as text to keep in place of [before], whose lines about other panels stay. */
    internal fun savedOver(before: String?): String {
        val known = (left + right).toSet()
        val others = before.orEmpty().lines().filter { line ->
            val parts = line.split('|')
            line.startsWith(SECOND_VIEW) || (parts.size == 7 || parts[0] == BEGAN || parts[0] == FLOATING || parts[0] == LOW) && parts.last().split(',').none { it in known }
        }
        return (listOf(began + known.joinToString(","), saved) + others).joinToString("\n")
    }

    /** Everything about their places, as text to keep. */
    public val saved: String
        get() = (widths.map { (side, width) -> "width|$side|${width.value}" } + slots.map { slot ->
            listOf(slot.side, slot.at?.x?.value ?: "", slot.at?.y?.value ?: "", slot.folded, slot.height?.value ?: "", slot.front, slot.keys.joinToString(",")).joinToString("|")
        } + slots.mapNotNull { slot ->
            // A line of its own, which versions before it pass over.
            slot.width?.takeIf { slot.at != null }?.let { "$FLOATING|${it.value}|${slot.keys.joinToString(",")}" }
        } + slots.filter { it.low }.map { slot -> "$LOW|${slot.keys.joinToString(",")}" }).joinToString("\n")

    private fun read(text: String) {
        val known = (left + right).toSet()
        val read = mutableListOf<Slot>()
        val wide = mutableMapOf<Edge, Dp>()
        val own = mutableMapOf<String, Dp>()
        val low = mutableSetOf<String>()
        for (line in text.lines()) {
            val parts = line.split('|')
            if (parts[0] == FLOATING) {
                parts.getOrNull(1)?.toFloatOrNull()?.let { width -> parts.last().split(',').forEach { own[it] = width.dp.coerceIn(LEAST, MOST) } }
                continue
            }
            if (parts[0] == LOW) {
                low += parts.last().split(',')
                continue
            }
            val side = Edge.entries.firstOrNull { it.name == parts.getOrNull(if (parts[0] == "width") 1 else 0) } ?: continue
            if (parts[0] == "width") {
                parts.getOrNull(2)?.toFloatOrNull()?.let { wide[side] = it.dp.coerceIn(LEAST, MOST) }
                continue
            }
            if (parts.size != 7) continue
            val keys = parts[6].split(',').filter { it in known && read.none { slot -> it in slot.keys } }
            if (keys.isEmpty()) continue
            val x = parts[1].toFloatOrNull()
            val y = parts[2].toFloatOrNull()
            read += Slot(keys, side, if (x != null && y != null) DpOffset(x.dp, y.dp) else null, parts[3] == "true", parts[4].toFloatOrNull()?.dp, parts[5].takeIf { it in keys } ?: keys.first())
        }
        widths = wide
        // One kept before floating panels had a width of their own was as wide as the column of its side.
        slots = read.map { slot -> slot.copy(low = slot.keys.any { it in low }) }.map { slot -> if (slot.at == null) slot else slot.copy(width = slot.keys.firstNotNullOfOrNull { own[it] } ?: wide[slot.side]) } + first().filter { slot -> read.none { slot.keys.single() in it.keys } }
    }

    /** Puts every panel back where it was at first. */
    public fun putBack() {
        slots = first()
        widths = emptyMap()
    }

    /** Opens the panel of [key] and brings it to the front of those it shares its place with. */
    public fun show(key: String) {
        if (!settled) asked += { show(key) }
        hidden = false
        change(key) { it.copy(front = key, folded = false) }
    }

    /** Whether the panel of [key] is folded to its heading, alone or with those it shares its place with. */
    public fun folded(key: String): Boolean = slots.any { key in it.keys && it.folded }

    /** Folds the panel of [key] to its heading, or opens it in front of those it shares its place with. Hidden ones stay hidden, which [show] ends. */
    public fun fold(key: String, folded: Boolean) {
        if (!settled) asked += { fold(key, folded) }
        change(key) { if (folded) it.copy(folded = true) else it.copy(front = key, folded = false) }
    }

    /** Where each panel stands in the window, by the first key of its slot, and the one-off panel. */
    internal val stands = mutableStateMapOf<String, Rect>()

    /**
     * Where the panel of [key] is drawn in the window, in its pixels, or null while it is not. One that is carried still
     * counts as where it was taken from. Read where something is placed or drawn, that follows the panel.
     */
    public fun bounds(key: String): Rect? = slots.firstOrNull { key in it.keys }?.keys?.firstNotNullOfOrNull { stands[it] }

    /** The [bounds] of all that are drawn now, the one-off panel's among them: what is written on a model keeps clear of these. */
    public val covered: List<Rect> get() = stands.values.toList()

    /** Where those docked at [side] are drawn in the window, the one-off panel at the right among them. */
    internal fun dockedAt(side: Edge): List<Rect> =
        slots.filter { it.side == side && it.at == null }.mapNotNull { slot -> slot.keys.firstNotNullOfOrNull { stands[it] } } + listOfNotNull(stands[ONE_OFF].takeIf { side == Edge.Right })

    /** How wide the column at [side] stands. */
    public fun width(side: Edge): Dp = widths[side] ?: wide[side] ?: STANDARD

    /** How wide the panel of [slot] stands: as its column, or by itself where it floats. */
    internal fun width(slot: Slot): Dp = if (slot.at == null) width(slot.side) else slot.width ?: wide[slot.side] ?: STANDARD

    /** Whether the column at [side] has any of [panels] in it now, folded or not, for what else lies over the view to keep clear of. */
    public fun docked(side: Edge, panels: Collection<String>): Boolean = !hidden && slots.any { slot -> slot.side == side && slot.at == null && slot.keys.any { it in panels } }

    internal fun change(key: String, to: (Slot) -> Slot) {
        slots = slots.map { if (key in it.keys) to(it) else it }
    }

    /** Puts the panels of [keys], all of one slot, where [landing] says. */
    internal fun land(keys: List<String>, landing: Landing) {
        val from = slots.firstOrNull { keys.first() in it.keys } ?: return
        if (landing is Landing.Onto && landing.key in from.keys) return
        val left = slots.mapNotNull { slot -> if (slot !== from) slot else slot.keys.minus(keys.toSet()).takeIf { it.isNotEmpty() }?.let { slot.copy(keys = it, front = if (slot.front in it) slot.front else it.first()) } }
        val front = if (from.front in keys) from.front else keys.first()
        val moved = Slot(keys, from.side, null, from.folded, from.height, front, low = from.low)
        slots = when (landing) {
            is Landing.Onto -> left.map { if (landing.key in it.keys) it.copy(keys = it.keys + keys, front = front) else it }
            is Landing.Free -> left + moved.copy(at = landing.at, width = width(from))
            is Landing.Beside -> {
                val at = left.indexOfFirst { landing.before != null && landing.before in it.keys }
                val docked = moved.copy(side = landing.side, low = landing.low)
                if (at < 0) left + docked else left.take(at) + docked + left.drop(at)
            }
        }
    }

    internal companion object {
        val STANDARD = 288.dp
        val LEAST = 220.dp
        val MOST = 560.dp
    }
}

/**
 * Keeps from run to run where the panels of a [PanelArea] stand, how large they are and which are folded, as one text.
 * What holds a window gives it to its documents by [LocalPanelsKept], one for each type of them. A [SecondViewPlace] has a line in it too.
 */
public interface PanelsKept {
    /** What was last kept, or null for nothing. */
    public fun read(): String?

    /** Keeps [places] in place of what was kept. */
    public fun write(places: String)
}

/** Where every [PanelArea] under it keeps its panels' places and sizes; without one they hold until the program ends. */
public val LocalPanelsKept: ProvidableCompositionLocal<PanelsKept?> = staticCompositionLocalOf { null }

/**
 * Has [places] kept by [LocalPanelsKept], first taking up what is there: before they are drawn, so that none jumps. Others
 * that a program puts in their stead later are its panels set back, and are kept as they come.
 */
@Composable
private fun Keeps(places: PanelPlaces) {
    val kept = LocalPanelsKept.current ?: return
    val first = remember(kept) { places }
    val last = remember(places, kept) {
        if (places === first) places.takeUp(kept) else places.settle()
        arrayOf(places.saved.takeIf { places === first })
    }
    fun keep() {
        val now = places.saved
        if (now == last[0]) return
        last[0] = now
        kept.write(places.savedOver(kept.read()))
    }
    // Once a drag rests, not at each of its steps.
    LaunchedEffect(places, kept) {
        snapshotFlow { places.saved }.collectLatest {
            delay(RESTED_MILLIS)
            keep()
        }
    }
    DisposableEffect(places, kept) { onDispose { keep() } }
}

/** What the line of a kept text begins with that gives a floating panel's own width. */
private const val FLOATING = "floating"

/** And with which the one that says what is docked at the foot of its side. */
private const val LOW = "low"

/** How long the panels rest before their places are kept. */
internal const val RESTED_MILLIS = 250L

/** What the line of a kept text begins with that says which [PanelPlaces.saved] the program had given. */
private const val BEGAN = "began"

/** What is carried now: the panels [keys], [by] so far, to come to [landing]. */
private data class Carried(val keys: List<String>, val whole: Boolean, val by: Offset, val pointer: Offset, val landing: Landing)

/** How far a column with no room for its panels at their lowest is scrolled. */
private class ColumnScroll {
    /** Where it is cut off, and how high up in it each panel stands: what fades there is drawn by the panels. */
    var top by mutableIntStateOf(0)
    var foot by mutableIntStateOf(0)
    val tops = mutableStateMapOf<String, Int>()
    var by by mutableFloatStateOf(0f)
    var most by mutableFloatStateOf(0f)
    val state = ScrollableState { delta ->
        val before = by
        by = (by + delta).coerceIn(0f, most)
        by - before
    }
}

/** Where the panels are drawn, for a drag to find what it is over. */
private class Bounds {
    val slots = mutableMapOf<String, Rect>()
    var room = Rect.Zero

    /** Where those in a column that scrolls are cut off at its foot. */
    val lows = mutableMapOf<String, Float>()

    /** The same at its top, where the column is scrolled. */
    val highs = mutableMapOf<String, Float>()

    /** How high each panel is where nothing holds it, for those known: what a short one leaves goes to the others. */
    val asks = mutableStateMapOf<String, Int>()

    /** Takes in that the panel of [key] came out [height] high where it had [room], and says whether that was known. */
    fun learn(key: String, height: Int, room: Int): Boolean {
        val known = asks[key]
        if (height < room) asks[key] = height else if (height > (known ?: 0)) asks.remove(key)
        return known == asks[key]
    }

    /** Counts the passes, each asked for by [again], as nothing that is written while it is laid out has it laid out anew. */
    var pass by mutableIntStateOf(0)
    val again = Channel<Unit>(Channel.CONFLATED)

    /** How many times they were laid out unseen, as they appeared, until each one's height was known. */
    var unseen = 0

    /** Those folded as they were last laid out: one that opens now has not shown yet how high it is. */
    val folded = mutableSetOf<String>()

    /** Those with nothing in them, which are only their headings whatever height they were given by hand. */
    val empty = mutableStateMapOf<String, Unit>()

    fun height(slot: Slot): Dp? = slot.height?.takeIf { !slot.folded && slot.keys.first() !in empty }
}

/**
 * The panels over a view, which fills it: in a column at each side, 10 from the window's edge and 10 apart, or floating
 * where they were let go. A side has a stack at its top and one at its foot: let go in the upper or the lower half, a panel
 * docks in that one. Both share the side's height. In a column too tall for the window a panel that needs less than an even share has all it needs,
 * and the taller ones share the rest evenly and scroll. None is lower than its heading and three rows: where there is no
 * room for that, the column scrolls as a whole. Dragging a heading moves the panel. Its free side edge sizes the column and
 * its bottom edge the panel, higher than what it holds too; a double press there undoes that. What it can do is on a right
 * press. [places] has it all, and [LocalPanelsKept] keeps it for the next start. Only [panels] that are given show, and the others keep their places.
 *
 * [PanelPlaces.bounds] and [PanelPlaces.covered] say where they stand, for what else is written over the view.
 *
 * [oneOff] is the [OneOffPanel] open now, on top of the right-hand column. [margins] keep clear what lies along the
 * window's edges: the status text below, a bar above.
 */
@Composable
public fun PanelArea(
    places: PanelPlaces,
    panels: List<PanelSpec>,
    modifier: Modifier = Modifier,
    margins: PaddingValues = PaddingValues(EDGE),
    oneOff: (@Composable () -> Unit)? = null,
): Unit = PanelArea(places, panels, { margins }, modifier, oneOff)

/** [PanelArea] with [margins] of its own for the column at each side, as where the status text lies under the left one alone. */
@Composable
public fun PanelArea(places: PanelPlaces, panels: List<PanelSpec>, margins: (Edge) -> PaddingValues, modifier: Modifier = Modifier, oneOff: (@Composable () -> Unit)? = null) {
    Keeps(places)
    val bounds = remember { Bounds() }
    val scrolls = remember { Edge.entries.associateWith { ColumnScroll() } }
    val unfolded = rememberUnfolded()
    LaunchedEffect(bounds) {
        for (more in bounds.again) {
            // With the next frame: counted while this one is still being laid out, it would have nothing laid out anew.
            withFrameNanos { }
            bounds.pass++
        }
    }
    val fades = SIDES.associateWith { ColumnFades(rememberFading(it), rememberFading(it)) }
    val step = with(LocalDensity.current) { 240.dp.toPx() }
    val leastHeight = if (Ditto.touch) LEAST_HEIGHT_TOUCH else LEAST_HEIGHT
    var carried by remember { mutableStateOf<Carried?>(null) }
    val byKey = panels.associateBy { it.key }
    val shown = if (places.hidden) emptyList() else places.slots.mapNotNull { slot -> slot.keys.filter { it in byKey }.takeIf { it.isNotEmpty() }?.let { slot.copy(keys = it, front = if (slot.front in it) slot.front else it.first()) }?.let { if (byKey.getValue(it.front).folds) it else it.copy(folded = false) } }
    val gap = carried?.landing as? Landing.Beside
    val around = LocalViewPanels.current
    val known = remember(places) { ViewPanelArea(places) }
    SideEffect { known.given = byKey.keys.toSet() }
    DisposableEffect(around, known) {
        around?.areas?.add(known)
        onDispose { around?.areas?.remove(known) }
    }
    /** Notes where what it is on is drawn, for as long as that is there; not while it is carried, which draws nothing else anew. */
    @Composable
    fun Modifier.stands(id: String): Modifier {
        DisposableEffect(places, id) { onDispose { places.stands -= id } }
        return coversCarried().onGloballyPositioned { at ->
            if (carried?.takeIf { it.whole }?.keys?.contains(id) == true) return@onGloballyPositioned
            val rect = at.boundsInWindow()
            // Below the foot of a column that scrolls nothing of it is drawn.
            val low = bounds.lows[id]?.let { low -> known.room?.takeIf { it.isAttached }?.localToWindow(Offset(0f, low))?.y } ?: rect.bottom
            val high = bounds.highs[id]?.let { high -> known.room?.takeIf { it.isAttached }?.localToWindow(Offset(0f, high))?.y } ?: rect.top
            places.stands[id] = Rect(rect.left, high.coerceIn(rect.top, rect.bottom), rect.right, low.coerceIn(rect.top, rect.bottom))
        }
    }
    Layout(
        {
            shown.forEach { slot ->
                key(slot.keys.first()) {
                    val specs = slot.keys.map { byKey.getValue(it) }
                    val scroll = scrolls.getValue(slot.side)
                    // What a panel's own content does not scroll by, the column does.
                    val scrolled = Modifier.scrollable(scroll.state, Orientation.Vertical, enabled = slot.at == null && scroll.most > 0f, reverseDirection = true)
                        .middleScroll(slot.at == null, { slot.at == null && scroll.most > 0f }, vertical = true, horizontal = false) { scroll.state.scrollBy(it.y) }
                    val door = remember(known) { ViewPanelArea.Door() }
                    DisposableEffect(known) {
                        val id = slot.keys.first()
                        known.doors[id] = door
                        onDispose { if (known.doors[id] === door) known.doors -= id }
                    }
                    // Its least height is the panel's own, which is drawn as high as it was dragged.
                    val id = slot.keys.first()
                    Box(Modifier.layoutId(id).stands(id).then(if (slot.at == null) Modifier.fadesIn(id, scroll, fades.getValue(slot.side)) else Modifier).onFocusChanged { door.hasFocus = it.hasFocus }.focusRequester(door.requester).focusGroup().then(scrolled), propagateMinConstraints = true) {
                        CompositionLocalProvider(LocalPanelsUnfolded provides unfolded) { PlacedPanel(slot, specs, places, bounds) { carried = it } }
                    }
                }
            }
            if (oneOff != null) Box(Modifier.layoutId(ONE_OFF).stands(ONE_OFF)) { oneOff() }
            for (side in SIDES) {
                val fade = fades.getValue(side)
                Box(Modifier.layoutId(UP + side)) { HintArrow(DittoIcons.KeyboardArrowUp, fade.up, scrolls.getValue(side).state, -step) }
                Box(Modifier.layoutId(DOWN + side)) { HintArrow(DittoIcons.KeyboardArrowDown, fade.down, scrolls.getValue(side).state, step) }
            }
            if (gap != null) Box(Modifier.layoutId(GAP).landing(RoundedCornerShape(12.dp)))
            carried?.takeIf { !it.whole }?.let { tab -> Box(Modifier.layoutId(TAB)) { Popover { PanelTitle(byKey[tab.keys.single()]?.title.orEmpty()) } } }
        },
        modifier.onFocusChanged { known.hasFocus = it.hasFocus }.onPlaced { known.room = it },
    ) { measurables, constraints ->
        val byId = measurables.associateBy { it.layoutId as String }
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val beside = Edge.entries.associateWith(margins)
        val start = beside.getValue(Edge.Left).calculateLeftPadding(LayoutDirection.Ltr).roundToPx()
        val end = width - beside.getValue(Edge.Right).calculateRightPadding(LayoutDirection.Ltr).roundToPx()
        val between = BETWEEN.roundToPx()
        bounds.room = Rect(0f, 0f, width.toFloat(), height.toFloat())
        fun fits(wide: Dp) = wide.roundToPx().coerceAtMost((end - start).coerceAtLeast(0))
        // Read here and not as it places: with a floating panel among them, a pass asked for was not placed anew.
        bounds.pass
        layout(width, height) {
            // Whether each panel had the room it ends with. As they appear that takes a second pass, and they are seen after it.
            var known = true
            val seen = bounds.unseen < 0
            fun column(side: Edge) {
                val top = beside.getValue(side).calculateTopPadding().roundToPx()
                val foot = height - beside.getValue(side).calculateBottomPadding().roundToPx()
                val slots = shown.filter { it.side == side && it.at == null }.sortedBy { it.low }
                val lane = fits(places.width(side))
                val x = if (side == Edge.Left) start else end - lane
                val scroll = scrolls.getValue(side)
                var y = top
                val besideEye = places.eyeBeside
                val low = if (side == Edge.Right && besideEye) foot + places.eyeRoom.roundToPx() else foot
                val least = leastHeight.roundToPx()
                val heading = HEADING.roundToPx()
                fun lifted(slot: Slot) = carried?.whole == true && carried?.keys?.first() in slot.keys
                fun sized(slot: Slot) = bounds.height(slot)?.roundToPx()
                fun leastOf(slot: Slot) = if (slot.folded) heading else least.coerceAtMost(bounds.asks[slot.keys.first()] ?: least)
                val sharing = slots.filterNot { lifted(it) }
                val oneOffRoom = (low - y - sharing.sumOf { leastOf(it) + between }).coerceAtLeast((low - y) / 2).coerceAtLeast(0)
                val tool = if (side == Edge.Right) byId[ONE_OFF]?.measure(Constraints(minWidth = lane, maxWidth = lane, maxHeight = oneOffRoom)) else null
                if (tool != null) y += tool.height + between

                val gapHeight = if (gap?.side == side) heading + between else 0
                // The shortest is measured first and leaves what it does not need to the others; those dragged to a height come before all.
                var left = low - y - between * (sharing.size - 1) - gapHeight
                var settled = tool == null || bounds.learn(ONE_OFF, tool.height, oneOffRoom)
                val drawn = mutableMapOf<String, Placeable>()
                // One seen for the first time, or folded until now, is measured before the others too: how much it takes of their room isn't known.
                fun fresh(slot: Slot) = !slot.folded && slot.keys.first().let { it !in bounds.slots || it in bounds.folded }
                val byNeed = sharing.sortedWith(compareBy({ sized(it) == null }, { !fresh(it) }, { slot ->
                    val id = slot.keys.first()
                    if (slot.folded) heading else bounds.asks[id] ?: Int.MAX_VALUE
                }))
                val room = left
                // How high each will be as they share the room; one not known yet takes what it can get.
                fun end(slot: Slot) = sized(slot) ?: if (slot.folded) heading else bounds.asks[slot.keys.first()]
                fun ends(): Map<String, Int> {
                    var rest = room
                    val order = sharing.sortedWith(compareBy({ sized(it) == null }, { end(it) ?: Int.MAX_VALUE }))
                    return order.withIndex().associate { (at, slot) ->
                        val share = (rest / (order.size - at)).coerceAtLeast(least)
                        val most = if (sized(slot) != null) (rest - order.drop(at + 1).sumOf { leastOf(it) }).coerceAtLeast(least) else share
                        val height = (end(slot) ?: Int.MAX_VALUE).coerceAtMost(most)
                        rest -= height
                        slot.keys.first() to height
                    }
                }
                val first = ends()
                byNeed.forEachIndexed { at, slot ->
                    val id = slot.keys.first()
                    val even = (left / (byNeed.size - at)).coerceAtLeast(least)
                    // One that opens has the room it ends with from the start.
                    val share = if (fresh(slot)) maxOf(even, first.getValue(id)) else even
                    val asked = sized(slot)?.coerceAtMost((left - byNeed.drop(at + 1).sumOf { leastOf(it) }).coerceAtLeast(least))
                    val room = asked ?: share
                    val panel = byId.getValue(id).measure(Constraints(minWidth = lane, maxWidth = lane, minHeight = asked ?: 0, maxHeight = room))
                    if (!slot.folded && asked == null) {
                        settled = bounds.learn(id, panel.height, room) && settled
                    }
                    left -= panel.height
                    drawn[id] = panel
                }
                if (side == Edge.Right && settled && carried == null) {
                    fun needs(slot: Slot) = sized(slot) ?: if (slot.folded) drawn.getValue(slot.keys.first()).height else bounds.asks[slot.keys.first()]
                    val tall = (tool != null && bounds.asks[ONE_OFF] == null) || sharing.any { needs(it) == null } ||
                        sharing.any { it.low } || y - between + sharing.sumOf { (needs(it) ?: 0) + between } > foot
                    places.eyeBeside = tall && places.eyeRoom > 0.dp
                } else if (gap?.side == side && gap.low && side == Edge.Right) {
                    // It makes way already, so that the outline is where the panel comes to stand.
                    places.eyeBeside = places.eyeRoom > 0.dp
                }

                // How far down it reaches follows from the eye's place, which this pass may only now have settled.
                known = known && settled && (side != Edge.Right || places.eyeBeside == besideEye)
                sharing.forEach { slot ->
                    val id = slot.keys.first()
                    if (slot.folded) bounds.folded += id else bounds.folded -= id
                }

                if (!seen && !settled) return
                val free = low - (y - between + sharing.sumOf { drawn.getValue(it.keys.first()).height + between } + gapHeight)
                val over = (-free).coerceAtLeast(0)
                scroll.most = over.toFloat()
                if (scroll.by > over) scroll.by = over.toFloat()
                y = top - scroll.by.roundToInt()
                // Beside the eye the column may run to the window's edge; over what stands at its foot it may not.
                val clipAt = if (over > 0 && !(side == Edge.Right && places.eyeBeside)) low else null
                val ids = sharing.map { it.keys.first() } + listOfNotNull(ONE_OFF.takeIf { tool != null })
                if (clipAt == null) bounds.lows -= ids.toSet() else ids.forEach { bounds.lows[it] = clipAt.toFloat() }
                if (clipAt == null || scroll.by <= 0f) bounds.highs -= ids.toSet() else ids.forEach { bounds.highs[it] = top.toFloat() }
                val by = scroll.by
                fades.getValue(side).run {
                    up.toward(by > 0f, atOnce = unfolded.now)
                    down.toward(over > by.roundToInt(), atOnce = unfolded.now)
                }
                scroll.top = top
                scroll.foot = low
                val across = x + lane / 2
                byId.getValue(UP + side).measure(Constraints()).let { it.place(across - it.width / 2, top, 4f) }
                byId.getValue(DOWN + side).measure(Constraints()).let { it.place(across - it.width / 2, low - it.height, 4f) }
                fun Placeable.stand(z: Float) {
                    if (clipAt == null) return place(x, y, z)
                    val cut = Between(if (by > 0f) (top - y).toFloat() else null, (clipAt - y).toFloat())
                    placeWithLayer(x, y, z) {
                        clip = true
                        shape = cut
                    }
                }
                tool?.let {
                    it.stand(3f)
                    y += it.height + between
                }
                // What stands under the gap is told without it: a heading that the gap pushed away from the pointer would
                // close it by being reached, and so come away from under the pointer again.
                var pushed = 0
                fun gapAt() {
                    byId[GAP]?.measure(Constraints.fixed(lane, heading))?.place(x, y)
                    y += heading + between
                    pushed += heading + between
                }
                // The stack at the foot stands on it: what neither needs is between the two.
                var below = false
                fun toFoot() {
                    if (below) return
                    below = true
                    y += free.coerceAtLeast(0)
                    pushed -= (free + gapHeight).coerceAtLeast(0) - free.coerceAtLeast(0)
                }
                val last = gap?.side == side && slots.none { gap.before in it.keys }
                slots.forEach { slot ->
                    val id = slot.keys.first()
                    if (slot.low) {
                        if (last && !gap!!.low && !below) gapAt()
                        toFoot()
                    }
                    if (gap?.side == side && gap.before in slot.keys) gapAt()
                    if (lifted(slot)) {
                        val from = bounds.slots[id]
                        val tall = from?.height?.roundToInt() ?: least
                        val by = carried!!.by
                        byId.getValue(id).measure(Constraints(minWidth = lane, maxWidth = lane, minHeight = sized(slot)?.coerceAtMost(tall) ?: 0, maxHeight = tall))
                            .place(x + by.x.roundToInt(), (from?.top?.roundToInt() ?: y) + by.y.roundToInt(), 5f)
                        return@forEach
                    }
                    val panel = drawn.getValue(id)
                    bounds.slots[id] = Rect(x.toFloat(), y.toFloat(), (x + lane).toFloat(), (y + panel.height).toFloat()).translate(0f, -pushed.toFloat())
                    if (scroll.tops[id] != y) scroll.tops[id] = y
                    panel.stand(1f)
                    y += panel.height + between
                }
                if (last && (gap!!.low || !below)) {
                    if (gap.low) toFoot()
                    gapAt()
                }
            }
            column(Edge.Left)
            column(Edge.Right)
            if (!known) bounds.again.trySend(Unit)
            if (!seen) bounds.unseen = if (known || bounds.unseen == MOST_UNSEEN) -1 else bounds.unseen + 1
            shown.forEach { slot ->
                val at = slot.at ?: return@forEach
                val id = slot.keys.first()
                val lifted = carried?.whole == true && carried?.keys?.first() in slot.keys
                val lane = fits(places.width(slot))
                // Kept where its heading can be reached, however small the window has become.
                val x = at.x.roundToPx().coerceIn(0, (width - lane).coerceAtLeast(0))
                val y = at.y.roundToPx().coerceIn(0, (height - HEADING.roundToPx()).coerceAtLeast(0))
                val room = (height - y).coerceAtLeast(HEADING.roundToPx())
                val asked = bounds.height(slot)?.roundToPx()?.coerceAtMost(room)
                bounds.lows -= id
                bounds.highs -= id
                val panel = byId.getValue(id).measure(Constraints(minWidth = lane, maxWidth = lane, minHeight = asked ?: 0, maxHeight = asked ?: room))
                val shift = if (lifted) carried!!.by else Offset.Zero
                if (!lifted) bounds.slots[id] = Rect(x.toFloat(), y.toFloat(), (x + lane).toFloat(), (y + panel.height).toFloat())
                panel.place(x + shift.x.roundToInt(), y + shift.y.roundToInt(), if (lifted) 5f else 2f)
            }
            byId[TAB]?.measure(Constraints())?.place(carried!!.pointer.x.roundToInt() + 8.dp.roundToPx(), carried!!.pointer.y.roundToInt() + 8.dp.roundToPx(), 6f)
            val now = shown.map { it.keys.first() }.toSet()
            bounds.slots.keys.retainAll(now)
            bounds.folded.retainAll(now)
        }
    }
}

@Composable
private fun BoxScope.PlacedPanel(slot: Slot, specs: List<PanelSpec>, places: PanelPlaces, bounds: Bounds, onCarry: (Carried?) -> Unit) {
    val front = specs.first { it.key == slot.front }
    val id = slot.keys.first()
    val escapes = LocalEscapes.current
    val words = Ditto.words
    val density = LocalDensity.current
    val now by rememberUpdatedState(slot)
    // Kept here as well as told: letting go may come before the last move has been drawn.
    var held by remember { mutableStateOf<Carried?>(null) }
    fun carry(keys: List<String>, whole: Boolean, by: Offset, pointer: Offset) {
        val from = bounds.slots[id] ?: return
        val now = Carried(keys, whole, by, pointer, landingOf(keys, whole, from.translate(by), pointer, places.slots, bounds.slots, bounds.room, density))
        // A layout tells the pointer's place anew though it rests, and one laid out for each of those would never end.
        if (now == held) return
        held = now
        onCarry(held)
    }
    fun handles(keys: List<String>, whole: Boolean, origin: () -> Offset) = Modifier.pointerInput(keys, whole) {
        carries(escapes, !whole, { by, press -> carry(keys, whole, by, (bounds.slots[id]?.topLeft ?: Offset.Zero) + origin() + press + by) }) { kept ->
            val at = held
            held = null
            if (kept && at != null) places.land(at.keys, at.landing)
            onCarry(null)
        }
    }
    val lone = specs.size == 1
    val bare = id in bounds.empty
    val naming = remember(front.key) { PanelNaming() }
    val renames = lone && front.onRename != null
    val renameKey = LocalRenameKey.current
    PanelFrame(
        front.title,
        Modifier.fillMaxWidth().then(
            if (!renames) Modifier else Modifier.onKeyEvent { event ->
                (!naming.on && renameKey.pressed(event)).also { if (it) naming.on = true }
            },
        ), docked = null, slot.folded, if (front.folds) { fold -> places.change(front.key) { it.copy(folded = fold) } } else null, handles(slot.keys, true) { Offset.Zero }, front.actions,
        menu = {
            val every = listOfNotNull(
                MenuItem(if (now.folded) words.open else words.fold) { places.change(front.key) { it.copy(folded = !it.folded) } }.takeIf { !bare && front.folds },
                MenuItem(words.dockLeft) { places.land(listOf(front.key), Landing.Beside(Edge.Left, null, now.low)) }.takeIf { now.at != null || now.side != Edge.Left },
                MenuItem(words.dockRight) { places.land(listOf(front.key), Landing.Beside(Edge.Right, null, now.low)) }.takeIf { now.at != null || now.side != Edge.Right },
                MenuItem(words.float) {
                    val from = bounds.slots[id] ?: Rect.Zero
                    val away = if (now.side == Edge.Left) 24.dp else (-24).dp
                    places.land(listOf(front.key), Landing.Free(with(density) { DpOffset(from.left.toDp() + away, from.top.toDp() + 24.dp) }))
                }.takeIf { now.at == null },
            )
            val said = front.menu()
            val own = if (renames) withRename(said, words, renameKey) { naming.on = true } else said
            if (own.isEmpty()) every else own + MenuLine + every
        },
        scrolls = front.scrolls,
        empty = front.empty,
        heading = {
            if (lone && front.icon != null) Icon(front.icon, null, Modifier.padding(end = 6.dp), Ditto.sizes.smallIcon, front.iconColor.takeOrElse { Ditto.quietInk })
            if (lone) PanelName(front.title, front.onRename, Modifier.weight(1f), naming, slow = bare || !front.folds, lines = if (slot.folded) 1 else TITLE_LINES) else Row(Modifier.weight(1f), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                specs.forEach { spec ->
                    key(spec.key) {
                        var x by remember { mutableFloatStateOf(0f) }
                        PanelTitle(
                            spec.title,
                            Modifier.weight(1f, fill = false).onPlaced { x = it.positionInParent().x }.then(handles(listOf(spec.key), false) { Offset(x, 0f) })
                                // The tab in front folds the panel, as its heading does; another comes to the front, open.
                                .wordsPressable(RoundedCornerShape(4.dp)) { places.change(spec.key) { it.copy(front = spec.key, folded = it.front == spec.key && !it.folded && !bare && front.folds) } },
                            quiet = spec !== front,
                        )
                    }
                }
            }
        },
        onBare = { if (it) bounds.empty[id] = Unit else bounds.empty -= id },
        sized = slot.height != null,
        content = front.content,
    )
    Sizers(slot, places, bounds)
}

/** The free edge, which makes its column wider, or a floating panel alone, and the bottom, or the top of one docked at the foot, which gives the panel a height of its own until a double press. */
@Composable
private fun BoxScope.Sizers(slot: Slot, places: PanelPlaces, bounds: Bounds) {
    val key = slot.keys.first()
    val inner = if (slot.side == Edge.Right && slot.at == null) Alignment.CenterStart else Alignment.CenterEnd
    val sign = if (inner == Alignment.CenterStart) -1 else 1
    val rises = slot.low && slot.at == null
    var from by remember { mutableStateOf(0.dp) }
    val side = remember { EdgeLight() }
    val foot = remember { EdgeLight() }
    @Composable
    fun Modifier.sizes() = resizes(Resizes.Across, side, onReset = { if (slot.at == null) places.widths -= slot.side else places.change(key) { it.copy(width = null) } }) { first, by ->
        if (first) from = places.width(slot)
        val to = (from + by.x * sign).coerceIn(PanelPlaces.LEAST, PanelPlaces.MOST)
        if (slot.at == null) places.widths += slot.side to to else places.change(key) { it.copy(width = to) }
    }
    val density = LocalDensity.current
    Box(Modifier.matchParentSize()) {
        // Beside the panel from top to bottom, folded or not; inside it only below the heading, which is pressed from edge to edge.
        Box(Modifier.align(inner).offset(x = OUTSIDE * sign).width(OUTSIDE).fillMaxHeight().sizes())
        if (!slot.folded) Box(Modifier.align(inner).padding(top = if (Ditto.touch) 48.dp else HEADING).width(INSIDE).fillMaxHeight().sizes())
        if (!slot.folded && key !in bounds.empty) Box(
            // One that stands on the foot of its side grows upwards. Its heading is pressed from edge to edge there too.
            (if (rises) Modifier.align(Alignment.TopCenter).offset(y = -OUTSIDE).height(OUTSIDE) else Modifier.align(Alignment.BottomCenter).offset(y = OUTSIDE).height(INSIDE + OUTSIDE)).fillMaxWidth().resizes(Resizes.UpDown, foot, onReset = { places.change(key) { it.copy(height = null) } }) { first, by ->
                if (first) from = with(density) { (bounds.slots[key]?.height ?: 0f).toDp() }
                places.change(key) { it.copy(height = (from + if (rises) -by.y else by.y).coerceAtLeast(HEADING * 2)) }
            },
        )
        EdgeLine(side, Modifier.align(inner).padding(vertical = LINE_ENDS).width(2.dp).fillMaxHeight())
        EdgeLine(foot, Modifier.align(if (rises) Alignment.TopCenter else Alignment.BottomCenter).padding(horizontal = LINE_ENDS).height(2.dp).fillMaxWidth())
    }
}

/**
 * Where what is carried would come to: a tab of the panel whose heading [pointer] is over; a place in the column whose
 * edge of the [room] the [panel] is within 48 of, or whose panels the pointer is among; or right there, floating. In the
 * lower half of the room that is the stack at the foot, save over a panel of the other stack that still stands there.
 */
internal fun landingOf(keys: List<String>, whole: Boolean, panel: Rect, pointer: Offset, slots: List<Slot>, drawn: Map<String, Rect>, room: Rect, density: Density): Landing {
    val near = with(density) { NEAR.toPx() }
    val heading = with(density) { HEADING.toPx() }
    val others = slots.filter { !whole || it.keys != keys }.mapNotNull { slot -> slot.keys.firstNotNullOfOrNull { drawn[it] }?.let { slot to it } }
    others.filter { (slot, _) -> keys.none { it in slot.keys } }.firstOrNull { (_, at) -> pointer.x in at.left..at.right && pointer.y in at.top..at.top + heading }?.let { return Landing.Onto(it.first.keys.first()) }
    fun column(side: Edge) = others.filter { it.first.side == side && it.first.at == null }.map { it.second }
    fun among(side: Edge) = column(side).any { pointer.x in it.left..it.right }
    val side = when {
        if (whole) panel.left <= near else pointer.x <= near -> Edge.Left
        if (whole) panel.right >= room.right - near else pointer.x >= room.right - near -> Edge.Right
        among(Edge.Left) -> Edge.Left
        among(Edge.Right) -> Edge.Right
        else -> return Landing.Free((if (whole) panel.topLeft else pointer).let { with(density) { DpOffset(it.x.toDp(), it.y.toDp()) } })
    }
    val (foot, top) = others.filter { it.first.side == side && it.first.at == null }.partition { it.first.low }
    fun next(stack: List<Pair<Slot, Rect>>) = stack.firstOrNull { it.second.center.y > pointer.y }?.first?.keys?.first()
    val low = if (pointer.y > room.center.y) next(top) == null else foot.any { it.second.center.y <= pointer.y }
    return Landing.Beside(side, next(if (low) foot else top), low)
}

/** How near a side a heading dragged there docks. */
internal val NEAR = 48.dp

private val EDGE = 10.dp
private val BETWEEN = 10.dp
private val HEADING = 36.dp

/** How far beside a panel its free edge can still be taken hold of, and how far under it its bottom: short of the next panel. */
internal val OUTSIDE = 6.dp

/** How far from its ends the line of an edge that can be dragged stays, clear of the round corners. */
internal val LINE_ENDS = 10.dp

/** And how far within it, where the bar of a list has its lane. */
private val INSIDE = 4.dp

/** After so many passes the panels show, whether or not their heights hold still. */
private const val MOST_UNSEEN = 4

/** The place where what is dragged would come to lie. */
@Composable
internal fun Modifier.landing(shape: Shape): Modifier = background(Ditto.colors.primary.copy(alpha = 0.14f), shape).border(1.5.dp, Ditto.colors.primary.copy(alpha = 0.72f), shape)

/** A heading and three rows. */
private val LEAST_HEIGHT = 132.dp
private val LEAST_HEIGHT_TOUCH = 192.dp

/** How far the hints at the ends of a column have come. */
private class ColumnFades(val up: Fading, val down: Fading)

/** Has the panel of [id] fade out where its column [scroll] is cut off, as far as the hints there have come. */
private fun Modifier.fadesIn(id: String, scroll: ColumnScroll, fades: ColumnFades): Modifier = drawWithContent {
    val up = fades.up.share
    val down = fades.down.share
    if (up == 0f && down == 0f) return@drawWithContent drawContent()
    val at = scroll.tops[id] ?: return@drawWithContent drawContent()
    val fade = FADE.toPx().roundToInt().toFloat()
    val top = (scroll.top - at).toFloat()
    val bottom = (scroll.foot - at).toFloat()
    // One that stands clear of both ends is drawn as it is.
    val above = if (top + fade > -SHADOW) up else 0f
    val below = if (bottom - fade < size.height + SHADOW) down else 0f
    if (above == 0f && below == 0f) drawContent() else drawFading(top, above, bottom, below, fade, SHADOW)
}

/** Cuts off what is higher than [top] and lower than [bottom], and leaves the shadow at the sides. */
private class Between(private val top: Float?, private val bottom: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(-SHADOW, (top ?: -SHADOW).coerceIn(-SHADOW, size.height + SHADOW), size.width + SHADOW, bottom.coerceIn(-SHADOW, size.height + SHADOW)))
}

private const val SHADOW = 100f
private const val ONE_OFF = "\u0000one-off"
private const val GAP = "\u0000gap"
private const val TAB = "\u0000tab"
private const val UP = "\u0000up"
private const val DOWN = "\u0000down"
private val SIDES = listOf(Edge.Left, Edge.Right)
