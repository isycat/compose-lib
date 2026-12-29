package com.isycat.compose.ditto

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/** An open document, or another thing with a tab of its own, by its [key]. */
@Stable
public class DocumentTab(
    public val key: Any,
    public val name: String,
    /** Its kind, in the colour of that kind where it has one. */
    public val icon: ImageVector,
    public val iconColor: Color = Color.Unspecified,
    /** Where it lies, which follows its name while another tab has the same one. */
    public val directory: String = "",
    /** Its whole path: its tooltip, and what “Copy path” takes. */
    public val path: String = "",
    public val unsaved: Boolean = false,
    /** Opened by a single press in a tree, and replaced by the next one: named in italics until it is kept. */
    public val passing: Boolean = false,
    /** Drawn as its icon alone, its name being the tooltip; with the room of its cross where it closes. */
    public val iconOnly: Boolean = false,
    /** Shows it in the system's own file manager. */
    public val onReveal: (() -> Unit)? = null,
    /** Why it cannot be shown there yet, as before it is first saved: the entry then stands grey, and says so. */
    public val whyNoReveal: String = "",
    /** The program's own entries, after those every tab has. */
    public val menu: () -> List<MenuEntry> = { emptyList() },
    /** What its tooltip says, where that is not its [path]. */
    public val about: String = path,
    /** Keeps its place at either end of the row, past which none is dragged. */
    public val fixed: Boolean = false,
    /** By its cross, a middle press, or its menu. None of the three where it stays open. */
    public val onClose: (() -> Unit)? = null,
)

/** How the tab in front is marked: a setting, the same for every bar of a program. */
public enum class TabLook {
    /** Filled with the colour of what lies under it, with a line down its left edge. */
    Filled,
    /** A lit name with a line under it. */
    Underlined,
}

/** The documents a [Tabs] shows, and what can be done with them. */
@Stable
public class TabSet(
    public val tabs: List<DocumentTab>,
    public val front: Any?,
    public val onFront: (key: Any) -> Unit,
    /** Hears that a tab was dragged to stand at [to] in the row. */
    public val onMove: ((key: Any, to: Int) -> Unit)? = null,
    /**
     * Hears that a tab was let go off the bar, [at] in pixels of this window: the program makes a window of it there, or
     * puts it in the other window it was let go over.
     */
    public val onTear: ((key: Any, at: Offset) -> Unit)? = null,
    /** Keeps a passing tab, on a double press. */
    public val onKeep: (key: Any) -> Unit = {},
    public val onAdd: (() -> Unit)? = null,
    public val look: TabLook = TabLook.Filled,
    /** The colour of what lies under the bar. */
    public val ground: Color = Color.Unspecified,
    /** The keys that close the one in front, as its menu writes them. */
    public val closeKeys: String = "",
    /** Told where the tabs lie, for a program that puts a tab torn off another window's bar into this one. */
    public val places: TabPlaces? = null,
    /**
     * Where the tabs of the window's other side lie ([TabSides]): one dragged over them shows where among them it would go,
     * and let go there is [onTear]'s.
     */
    public val beside: TabPlaces? = null,
    /**
     * Hears where a tab pulled off the bar is, in pixels of this window, so that the program can light what would take it;
     * null once it is on the bar again, let go or put back.
     */
    public val onCarry: ((key: Any, at: Offset?) -> Unit)? = null,
) {
    @Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
    public constructor(
        tabs: List<DocumentTab>, front: Any?, onFront: (key: Any) -> Unit, onMove: ((key: Any, to: Int) -> Unit)? = null, onTear: ((key: Any, at: Offset) -> Unit)? = null,
        onKeep: (key: Any) -> Unit = {}, onAdd: (() -> Unit)? = null, look: TabLook = TabLook.Filled, ground: Color = Color.Unspecified, closeKeys: String = "", places: TabPlaces? = null,
    ) : this(tabs, front, onFront, onMove, onTear, onKeep, onAdd, look, ground, closeKeys, places, null, null)
}

/**
 * The tabs of a window that shows two documents side by side: those of its [TitleBar]'s own [TabSet] stand over the first,
 * [second]'s over the second. No line parts them in the bar. The program tells [places] where the two lie.
 */
@Stable
public class TabSides(public val second: TabSet, public val places: SidePlaces)

/** Where a window's two sides lie in it, in its pixels, told by the program as it lays them out. */
@Stable
public class SidePlaces {
    public var first: Rect? by mutableStateOf(null)
    public var second: Rect? by mutableStateOf(null)
}

/** Where a [TabSet]'s tabs lie in their window, in its pixels. */
@Stable
public class TabPlaces {
    internal var bar: LayoutCoordinates? = null
    internal var row: LayoutCoordinates? = null
    internal val tabs = mutableMapOf<Any, LayoutCoordinates>()
    internal var home: LayoutCoordinates? = null

    /** Before which of the tabs one dragged over from the window's other side would go; null while none is. */
    internal var coming: Int? by mutableStateOf(null)

    /** The tab, by its key, that would take what the program carries over it itself, as a card dragged onto another document's: it lights as any place that takes something does. */
    public var lit: Any? by mutableStateOf(null)

    /** The part of the window where a tab let go joins these: the row, and in a [TitleBar] what they leave of it too. */
    public val area: Rect?
        get() = (bar?.takeIf { it.isAttached } ?: row?.takeIf { it.isAttached })?.boundsInWindow()?.takeIf { !it.isEmpty }

    /** How many of the tabs lie before [x]: where in the row one let go there goes. */
    public fun indexAt(x: Float): Int = tabs.values.count { it.isAttached && it.localToWindow(Offset(it.size.width / 2f, 0f)).x < x }

    /** The key of the tab at [at], as one that something from outside is held over; null where none is. */
    public fun tabAt(at: Offset): Any? = tabs.entries.firstOrNull { (_, tab) -> tab.isAttached && at in tab.boundsInWindow() }?.key

    /** Whether the start page's tab is at [at], which a [TitleBar] has before these. */
    public fun homeAt(at: Offset): Boolean = home?.let { it.isAttached && at in it.boundsInWindow() } == true
}

/**
 * A row of open documents: in the [TitleBar], over a split editor, or over docked panels that share a place. Tabs are 96 to
 * 220 wide, share what room there is, and scroll once they are all as narrow as they get. Choosing one moves nothing.
 * Dragged, one slides along the bar under the pointer
 * and the others make room; pulled 28 off the bar it lifts away, to become a window of its own.
 */
@Composable
public fun Tabs(set: TabSet, modifier: Modifier = Modifier) {
    val height = if (Ditto.touch) 48.dp else 40.dp
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = Ditto.type.label
    val natural = set.tabs.map { tab -> remember(tab.name, tab.passing, tab.iconOnly, tab.onClose == null, tab.placed(set), style, density) { tab.naturalWidth(tab.placed(set), style, measurer, density) } }
    val now by rememberUpdatedState(set)
    val places = set.places ?: remember { TabPlaces() }
    val placed = places.tabs
    var row by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var pulled by remember { mutableStateOf<Pulled?>(null) }
    // Read by the drag, which may be let go before its last move was drawn.
    var held by remember { mutableStateOf<Pulled?>(null) }
    // Where one let go goes, until the program has put it there.
    var dropped by remember { mutableStateOf<Pair<Any, Int>?>(null) }
    var widths by remember { mutableStateOf(emptyList<Float>()) }
    val escapes = LocalEscapes.current
    fun rectOf(key: Any): Rect? {
        val from = row?.takeIf { it.isAttached } ?: return null
        return placed[key]?.takeIf { it.isAttached }?.let { from.localBoundingBoxOf(it, clipBounds = false) }
    }
    fun inWindow(at: Offset): Offset? = row?.takeIf { it.isAttached }?.localToWindow(at)
    val takes = if (set.onMove == null && set.onTear == null) Modifier else Modifier.pointerInput(Unit) {
        var from: Any? = null
        carries(escapes, within = true, { by, press ->
            val key = from ?: now.tabs.firstOrNull { !it.fixed && rectOf(it.key)?.contains(press) == true }?.key ?: return@carries
            from = key
            val at = press + by
            // Over the other side's tabs it has left these, however little it was pulled down.
            val over = if (now.onTear == null) null else now.beside?.let { beside -> inWindow(at)?.takeIf { beside.area?.contains(it) == true }?.let { beside.indexAt(it.x) } }
            now.beside?.coming = over
            val off = over != null || now.onTear != null && (at.y > size.height + TEAR.toPx() || at.y < -TEAR.toPx())
            val index = now.tabs.indexOfFirst { it.key == key }
            if (index !in widths.indices) return@carries
            val lefts = widths.runningFold(0f, Float::plus)
            val stood = held?.stood ?: rectOf(key)?.topLeft ?: return@carries
            val left = (lefts[index] + by.x).coerceIn(0f, lefts.last() - widths[index])
            val to = if (off || now.onMove == null) null else {
                val others = now.tabs.filter { it.key != key }
                val first = others.takeWhile { it.fixed }.size
                // It takes another's place once it has gone past half of that.
                now.tabs.indices.count { at -> at != index && (lefts[at] + lefts[at + 1]) / 2 < if (at < index) left else left + widths[index] }
                    .coerceIn(first, (others.size - others.drop(first).takeLastWhile { it.fixed }.size)).takeIf { it != index }
            }
            val wasOff = held?.off == true
            held = Pulled(key, stood, at, press, off, to, left)
            pulled = held
            if (off || wasOff) now.onCarry?.invoke(key, if (off) inWindow(at) else null)
        }, rests = true) { kept ->
            val end = held
            from = null
            held = null
            pulled = null
            now.beside?.coming = null
            if (end?.off == true) now.onCarry?.invoke(end.key, null)
            if (!kept || end == null) return@carries
            if (end.off) row?.takeIf { it.isAttached }?.let { now.onTear?.invoke(end.key, it.localToWindow(end.at)) }
            else if (end.to != null) {
                dropped = end.key to end.to
                now.onMove?.invoke(end.key, end.to)
            }
        }
    }
    val line = Ditto.colors.primary
    BoxWithConstraints(modifier.height(height)) {
        val room = maxWidth - if (set.onAdd != null) ADD else 0.dp
        val wide = shared(set.tabs.map { it.iconOnly }, natural, room)
        val drawn = with(density) { wide.map { it.roundToPx().toFloat() } }
        SideEffect { if (widths != drawn) widths = drawn }
        LaunchedEffect(dropped, set.tabs) {
            if (dropped == null) return@LaunchedEffect
            // A program that leaves it where it was has it slide back.
            repeat(2) { withFrameNanos {} }
            dropped = null
        }
        // The order they are seen in: the one that is dragged, or was just let go, stands where it goes.
        val goes = pulled?.let { up -> up.to?.let { up.key to it } } ?: dropped.takeIf { pulled == null }
        val seen = set.tabs.indices.toMutableList().also { order ->
            val at = goes?.let { set.tabs.indexOfFirst { tab -> tab.key == it.first } } ?: -1
            if (at >= 0) order.add(goes!!.second.coerceIn(0, order.size - 1), order.removeAt(at))
        }
        val order = seen.map { set.tabs[it].key }
        val lefts = drawn.runningFold(0f, Float::plus)
        val targets = FloatArray(drawn.size).also { all -> seen.fold(0f) { x, at -> all[at] = x; x + drawn[at] } }
        // As high as the bar whatever stands in it: with no tab open the button alone would set the height.
        Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState())) {
                Row(
                    Modifier.selectableGroup().onGloballyPositioned { row = it; places.row = it }.then(takes).drawWithContent {
                        drawContent()
                        places.lit?.let { rectOf(it) }?.let { lights(it.deflate(3.dp.toPx()), line) }
                        val to = places.coming ?: return@drawWithContent
                        val x = set.tabs.getOrNull(to)?.let { rectOf(it.key)?.left } ?: set.tabs.lastOrNull()?.let { rectOf(it.key)?.right } ?: return@drawWithContent
                        drawRect(line, Offset((x - 1.dp.toPx()).coerceAtLeast(0f), 0f), Size(2.dp.toPx(), size.height))
                    },
                ) {
                    set.tabs.forEachIndexed { index, tab ->
                        key(tab.key) {
                            DisposableEffect(Unit) { onDispose { placed.remove(tab.key) } }
                            val up = pulled?.takeIf { it.key == tab.key }
                            Tab(
                                tab, set,
                                Modifier.width(wide[index]).fillMaxHeight().onGloballyPositioned { placed[tab.key] = it }
                                    .slides(order, lefts[index], targets[index], up?.takeIf { !it.off }?.left).zIndex(if (up != null) 1f else 0f).alpha(if (up?.off == true) 0.35f else 1f)
                                    .then(if (up == null) Modifier else Modifier.background(if (set.ground == Color.Unspecified) Ditto.colors.surface else set.ground)),
                            )
                        }
                    }
                }
            }
            if (set.onAdd != null) IconButton(DittoIcons.Add, Ditto.words.newTab, set.onAdd, Modifier.padding(start = 2.dp))
        }
        // Above everything, so that no window part cuts it.
        pulled?.takeIf { it.off }?.let { up ->
            val tab = set.tabs.firstOrNull { it.key == up.key } ?: return@let
            val at = Offset(up.stood.x, 0f) + up.at - up.press
            val origin = row?.takeIf { it.isAttached }?.parentLayoutCoordinates?.localPositionOf(row!!, Offset.Zero) ?: Offset.Zero
            Popup(Alignment.TopStart, IntOffset((at.x + origin.x).roundToInt(), at.y.roundToInt()), properties = PopupProperties(focusable = false, clippingEnabled = false)) {
                Box(Modifier.clearAndSetSemantics {}.width(wide[set.tabs.indexOf(tab)]).height(height).outerShadow(Elevation.Popup, RectangleShape).background(Ditto.colors.surfaceBright)) {
                    TabFace(tab, tab.placed(set), Ditto.colors.onSurface) {}
                }
            }
        }
    }
}

/** The tab [key] on its way: it [stood] here, was taken hold of at [press] and is now [at], [off] the bar or to be put at [to]; along the bar it is drawn at [left]. */
private class Pulled(val key: Any, val stood: Offset, val at: Offset, val press: Offset, val off: Boolean, val to: Int?, val left: Float)

/**
 * A tab laid out at [left] of its row and seen at [target] in [order], which it slides to whenever the order changes; while it
 * is dragged it is [held] where the pointer has it. A bar made wider or narrower moves its tabs at once.
 */
@Composable
private fun Modifier.slides(order: List<Any>, left: Float, target: Float, held: Float?): Modifier {
    val at = remember { Animatable(target) }
    val slow = if (Ditto.motion.reduced) 0 else SLIDE
    val sliding = remember(order, held == null) { mutableStateOf(true) }
    LaunchedEffect(held) { if (held != null) at.snapTo(held) }
    LaunchedEffect(sliding, target) {
        if (held != null) return@LaunchedEffect
        if (sliding.value) at.animateTo(target, tween(slow)) else at.snapTo(target)
        sliding.value = false
    }
    return graphicsLayer { translationX = (held ?: if (sliding.value) at.value else target) - left }
}

/** How long a tab takes to slide to another place, in milliseconds. */
private const val SLIDE = 140

/** A program's start page as the tab before those of [beside], and marked as they are. It stays where it is, and open. */
@Composable
internal fun HomeTab(front: Boolean, keys: List<String>, beside: TabSet?, modifier: Modifier, onHome: () -> Unit) {
    val home = DocumentTab(HOME, Ditto.words.home, DittoIcons.Home, iconOnly = true, fixed = true)
    val set = TabSet(listOf(home), if (front) HOME else null, { onHome() }, look = beside?.look ?: TabLook.Filled, ground = beside?.ground ?: Color.Unspecified)
    Tab(home, set, modifier.selectableGroup().width(ICON_TAB).fillMaxHeight(), keys)
}

@Composable
private fun Tab(tab: DocumentTab, set: TabSet, modifier: Modifier, keys: List<String> = emptyList()) {
    val front = tab.key == set.front
    val colors = Ditto.colors
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val seen = remember { BringIntoViewRequester() }
    val keep by rememberUpdatedState { set.onKeep(tab.key) }
    // Whether the press that is still down brought it to the front: its release is then no second choice of it.
    val came = remember { booleanArrayOf(false) }
    val comes by rememberUpdatedState { came[0] = true; set.onFront(tab.key) }
    val behind by rememberUpdatedState(!front)
    LaunchedEffect(front) { if (front) seen.bringIntoView() }
    val entries = tabEntries(tab, set)
    val filled = front && set.look == TabLook.Filled
    val ink = if (!front) colors.onSurfaceVariant else if (filled) colors.onSurface else colors.accentText
    val ground = if (set.ground == Color.Unspecified) colors.surface else set.ground
    Tooltip(tab.tip(), modifier, keys) {
        ContextMenu(entries) {
            Box(
                // The keyboard stays with the document as the mouse chooses its tab, and what is typed in a field is kept.
                Modifier.fillMaxHeight().leavesKeyboard(keeps = true).bringIntoViewRequester(seen).hoverable(source).middlePressed(tab.onClose)
                    .then(if (!tab.passing) Modifier else Modifier.pointerInput(Unit) {
                        // Watches only: the first press chooses the tab as any other does.
                        var last = 0L
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.type != PointerEventType.Press || !event.buttons.isPrimaryPressed) continue
                                val time = event.changes.first().uptimeMillis
                                if (last != 0L && time - last < viewConfiguration.doubleTapTimeoutMillis) keep()
                                last = time
                            }
                        }
                    })
                    .choosable(RectangleShape, front, role = Role.Tab, ground = if (filled) ground else Color.Transparent, lit = !filled) { if (!came[0]) set.onFront(tab.key) }
                    .pointerInput(Unit) {
                        // In front as the mouse presses it, so that a tab which is dragged is in front too. A finger chooses as it
                        // lifts, or scrolling the tabs would choose one. What the cross takes is no press of the tab.
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.type == PointerEventType.Press && event.buttons.isPrimaryPressed && behind &&
                                    event.changes.all { it.type == PointerType.Mouse && !it.isConsumed }
                                // Once the press is heard by all, so that what comes to the front has the keyboard last.
                                if (event.type != PointerEventType.Press && event.type != PointerEventType.Release) continue
                                awaitPointerEvent(PointerEventPass.Final)
                                came[0] = false
                                if (pressed) comes()
                            }
                        }
                    }
                    .drawBehind { if (filled) drawRect(colors.primary, size = Size(2.dp.toPx(), size.height)) },
            ) {
                TabFace(tab, tab.placed(set), ink) {
                    if (tab.unsaved && !(hovered && tab.onClose != null)) Unsaved(ink)
                    else if (tab.onClose != null && (front || hovered)) IconButton(DittoIcons.Close, Ditto.words.close(tab.name), tab.onClose, size = IconSize.Small)
                }
                if (front && !filled) Box(Modifier.align(Alignment.BottomCenter).lineUnder(colors.primary, inset = 12.dp))
            }
        }
    }
}

/** What a right press on [tab] offers. */
@Composable
internal fun tabEntries(tab: DocumentTab, set: TabSet): () -> List<MenuEntry> {
    val clipboard = LocalClipboardManager.current
    val words = Ditto.words
    return {
        buildList {
            val at = set.tabs.indexOf(tab)
            if (tab.onClose != null) add(MenuItem(words.close, keys = if (tab.key == set.front) set.closeKeys else "", onClick = tab.onClose))
            val others = set.tabs.filter { it !== tab && it.onClose != null }
            if (others.isNotEmpty()) add(MenuItem(words.closeOthers) { others.forEach { it.onClose?.invoke() } })
            val right = set.tabs.drop(at + 1).filter { it.onClose != null }
            if (right.isNotEmpty()) add(MenuItem(words.closeRight) { right.forEach { it.onClose?.invoke() } })
            add(MenuLine)
            if (tab.path.isNotEmpty()) add(MenuItem(words.copyPath) { clipboard.setText(AnnotatedString(tab.path)) })
            if (tab.onReveal != null) add(MenuItem(words.reveal, onClick = tab.onReveal))
            else if (tab.whyNoReveal.isNotEmpty()) add(MenuItem(words.reveal, enabled = false, why = tab.whyNoReveal))
            add(MenuLine)
            addAll(tab.menu())
            // Lines alone are no menu.
            if (all { it === MenuLine }) clear()
        }
    }
}

/** An icon alone is named first, unless what more there is to say names it too. */
internal fun DocumentTab.tip(): String = when {
    !iconOnly || name in about -> about
    about.isEmpty() -> name
    else -> "$name\n$about"
}

@Composable
private fun TabFace(tab: DocumentTab, directory: String, ink: Color, end: @Composable () -> Unit) {
    val tint = if (tab.iconColor == Color.Unspecified) ink else tab.iconColor
    if (tab.iconOnly && tab.onClose == null) return Box(Modifier.padding(horizontal = SIDE).fillMaxHeight(), Alignment.Center) {
        Icon(tab.icon, tab.name, size = ICON, tint = tint)
        if (tab.unsaved) Box(Modifier.align(Alignment.Center).offset(8.dp, (-8).dp).size(6.dp).background(ink, CircleShape))
    }
    Row(Modifier.fillMaxHeight().padding(start = SIDE, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(tab.icon, if (tab.iconOnly) tab.name else null, size = ICON, tint = tint)
        if (tab.iconOnly) Spacer(Modifier.width(4.dp)) else Row(Modifier.weight(1f).padding(start = GAP, end = 4.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Text(tab.name, Modifier.weight(1f, fill = false), Ditto.type.label.of(tab), ink)
            if (directory.isNotEmpty()) Text(directory, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
        }
        // Its room is kept, so that nothing moves as the pointer comes over it.
        Box(Modifier.size(END), Alignment.Center) { end() }
    }
}

private fun TextStyle.of(tab: DocumentTab) = if (tab.passing) copy(fontStyle = FontStyle.Italic) else this

/** Where [this] lies, while another tab of [set] goes by the same name. */
internal fun DocumentTab.placed(set: TabSet): String = if (directory.isNotEmpty() && set.tabs.any { it !== this && it.name == name }) directory else ""

private fun DocumentTab.naturalWidth(directory: String, style: TextStyle, measurer: TextMeasurer, density: Density): Dp {
    if (iconOnly) return if (onClose == null) ICON_TAB else SIDE + ICON + 4.dp + END + 6.dp
    // A pixel over, as a layout's width is cut to whole ones.
    val text = with(density) { (measurer.measure(name, style.of(this@naturalWidth), maxLines = 1).size.width + 1).toDp() }
    val more = if (directory.isEmpty()) 0.dp else with(density) { (measurer.measure(directory, style.copy(fontSize = style.fontSize * 0.85f), maxLines = 1).size.width + 1).toDp() } + 6.dp
    return (SIDE + ICON + GAP + text + more + 4.dp + END + 6.dp).coerceIn(LEAST, MOST)
}

/** How wide each tab is in [room]: as wide as it would be, until the widest have to give, and never under the least. */
internal fun shared(fixed: List<Boolean>, natural: List<Dp>, room: Dp): List<Dp> {
    val whole = natural.fold(0.dp) { sum, width -> sum + width }
    if (whole <= room) return natural
    var left = room - natural.filterIndexed { at, _ -> fixed[at] }.fold(0.dp) { sum, width -> sum + width }
    val giving = natural.filterIndexed { at, _ -> !fixed[at] }.sorted()
    var most = LEAST
    for ((at, width) in giving.withIndex()) {
        most = left / (giving.size - at)
        if (width > most) break
        left -= width
    }
    return natural.mapIndexed { at, width -> if (fixed[at]) width else width.coerceAtMost(most.coerceAtLeast(LEAST)) }
}

/** The room all of [set]'s tabs would like, and the least they take before they scroll. */
@Composable
internal fun wishedWidth(set: TabSet): Dp {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = Ditto.type.label
    val tabs = remember(set.tabs, style, density) { set.tabs.fold(0.dp) { sum, tab -> sum + tab.naturalWidth(tab.placed(set), style, measurer, density) } }
    return tabs + if (set.onAdd != null) ADD else 0.dp
}

/**
 * The order tabs were last used in, for Ctrl Tab: while Ctrl is held each step goes one further back, and letting go
 * makes the one it stopped at the latest.
 */
@Stable
public class TabTurns {
    private var used = listOf<Any>()
    private var at = 0

    /** Told of the tab in front whenever that changes. */
    public fun front(key: Any?) {
        if (at == 0 && key != null) used = listOf(key) + (used - key)
    }

    internal fun step(open: List<Any>, back: Boolean): Any? {
        used = used.filter { it in open } + open.filter { it !in used }
        if (used.isEmpty()) return null
        at = (at + if (back) -1 else 1).mod(used.size)
        return used[at]
    }

    internal fun settle() {
        val key = used.getOrNull(at)
        at = 0
        front(key)
    }
}

/** Ctrl Tab goes through [set] by last use, Ctrl 1 to 9 by place, and Ctrl Shift T is [onReopen]. For the whole window's content. */
@Composable
public fun Modifier.tabKeys(set: TabSet, turns: TabTurns, onReopen: () -> Unit = {}): Modifier {
    LaunchedEffect(set.front) { turns.front(set.front) }
    return onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyUp && (event.key == Key.CtrlLeft || event.key == Key.CtrlRight)) turns.settle()
        if (event.type != KeyEventType.KeyDown || !event.isCtrlPressed && !event.isMetaPressed) return@onPreviewKeyEvent false
        val place = PLACES.indexOf(event.key)
        when {
            event.key == Key.Tab -> turns.step(set.tabs.map { it.key }, event.isShiftPressed)?.let(set.onFront)
            event.key == Key.T && event.isShiftPressed -> onReopen()
            place >= 0 && !event.isShiftPressed -> set.tabs.getOrNull(place)?.let { set.onFront(it.key) }
            else -> return@onPreviewKeyEvent false
        }
        true
    }
}

internal val PLACES = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)

private val LEAST = 96.dp
private val MOST = 220.dp
private val SIDE = 12.dp
private val ICON = 16.dp
private val GAP = 7.dp

/** How wide a tab is that is its icon alone and has no cross. */
internal val ICON_TAB = SIDE * 2 + ICON

/** The key of the [HomeTab]. */
private const val HOME = "home"

private val END = 24.dp

/** The button after the last tab, with the room before it. */
private val ADD: Dp @Composable @ReadOnlyComposable get() = Ditto.sizes.control + 4.dp

/** How far off the bar a tab is pulled before it comes loose. */
private val TEAR = 28.dp
