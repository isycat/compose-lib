package com.isycat.compose.ditto

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * The window a [TitleBar] is the title bar of, given by the program where the system's own came off. Without one the bar
 * lies under the system's, and has no buttons for the window.
 */
public interface TitleWindow {
    /** Read as Compose state, so that the button follows the window. */
    public val maximised: Boolean

    public fun minimise()

    public fun toggleMaximised()

    /** What the window's own close button would do: usually ask the program, which may ask to save first. */
    public fun close()

    /** Starts the system's own move of the window from the pointer. Not called where it [handlesCaption]. */
    public fun startMove() {}

    /** The room the system's own buttons take at the left, as on a Mac. Where they take any the bar draws none itself. */
    public val systemButtons: Dp get() = 0.dp

    /** How wide each button the bar draws is: as Windows spaces its own, or closer where the person asks. */
    public val buttonWidth: Dp get() = 46.dp

    /**
     * True where the system moves and maximises the window from the bar by itself, as from its own caption. It is then told
     * where the bar is ([captionAt]) and which parts of it take their own presses ([takesPressesAt]), in the window's
     * pixels, or null once they are gone.
     */
    public val handlesCaption: Boolean get() = false

    public fun captionAt(area: Rect?) {}

    public fun takesPressesAt(part: Any, area: Rect?) {}

    /**
     * True where the system offers its own places for the window while the pointer rests on the maximise button, as Windows 11's
     * snap layouts. It is then told where that button is ([maximiseButtonAt]), in the window's pixels, or null once it is
     * gone; and the button does not say its name, which would lie under what the system shows.
     */
    public val offersPlaces: Boolean get() = false

    public fun maximiseButtonAt(area: Rect?) {}

    /** Over the top 6 of the bar, where nothing of the window's own frame is left to size it by. */
    @Composable
    public fun TopEdge() {}
}

/**
 * The steps that can be undone and done again, by name, the next one first. [onUndo] and [onRedo] hear how many to take.
 * The lists are read as they open, so they may be views of the document's own.
 */
public class History(
    public val undo: List<String>,
    public val redo: List<String>,
    public val undoKeys: List<String> = listOf("Ctrl", "Z"),
    public val redoKeys: List<String> = listOf("Ctrl", "Y"),
    public val onUndo: (Int) -> Unit,
    public val onRedo: (Int) -> Unit,
    /** What the buttons are called while there is a step, where “Undo” and its name do not say it. */
    public val undoName: String = "",
    public val redoName: String = "",
    /** Mark the lists' buttons for tests, and their rows as a [Menu]'s tag does. */
    public val undoTag: String? = null,
    public val redoTag: String? = null,
)

/**
 * A [TitleBar]'s menu where the program opens it itself too, by a key or a tour.
 *
 * [Stable], as is every public class whose file has top-level properties too: on the web Compose otherwise reads whether
 * it is from a value that is only set as the first of those properties is used, so that a composition after that takes
 * what the one before remembered for something else, and the page stops.
 */
@Stable
public class TitleMenu(
    public val open: Boolean,
    public val onOpen: (Boolean) -> Unit,
    /** As a [Menu]'s own. */
    public val letters: ((texts: List<String>) -> List<Char?>)? = null,
    public val tag: String? = null,
    public val opened: List<String> = emptyList(),
)

/**
 * A window's top row: the program's [mark] and [name], its [menu], home, its documents, room to drag the window by, the one
 * search it has, undo and redo with their histories, and the window's own buttons.
 *
 * As the window narrows the name goes first, then the search becomes an icon, then the tabs get narrower and scroll.
 *
 * In a window of two sides ([TabSides]) each side's tabs start where its document does, or after what the bar has before
 * them where that is further in, and have the room up to the next side's.
 *
 * Under 600 wide ([DittoTheme]'s `touch`) it holds the mark, the menu, the open document's name and the search as an icon.
 * The name opens the list of the tabs, home is the menu's first entry, and the [history] and the [actions] are not in it:
 * the program gives them to a [BottomBar].
 */
@Composable
public fun TitleBar(
    name: String,
    modifier: Modifier = Modifier,
    mark: Painter? = null,
    window: TitleWindow? = null,
    /** What the document and the program can do: New, Open, Recent, Save, Export, Preferences, About, Quit. */
    menu: (() -> List<MenuEntry>)? = null,
    /** Null in a program without a start page. */
    onHome: (() -> Unit)? = null,
    atHome: Boolean = false,
    /** Null for a program of pages. */
    tabs: TabSet? = null,
    onSearch: (() -> Unit)? = null,
    searchKeys: List<String> = listOf("Ctrl", "Space"),
    history: History? = null,
    /** What a program adds before the search, only while it matters. */
    actions: @Composable RowScope.() -> Unit = {},
): Unit = TitleBar(AnnotatedString(name), modifier, mark, Color.Unspecified, window, menu, null, onHome, atHome, emptyList(), tabs, onSearch, searchKeys, history, false, Modifier, null, actions)

/** The same for a [name] with faces of its own, and a program that opens its menu itself or starts slowly. */
@Composable
public fun TitleBar(
    name: AnnotatedString,
    modifier: Modifier = Modifier,
    mark: Painter? = null,
    /** The colour of a [mark] that has none of its own. */
    markTint: Color = Color.Unspecified,
    window: TitleWindow? = null,
    menu: (() -> List<MenuEntry>)? = null,
    /** Null where the bar opens and closes the [menu] itself. */
    menuState: TitleMenu? = null,
    onHome: (() -> Unit)? = null,
    atHome: Boolean = false,
    homeKeys: List<String> = emptyList(),
    tabs: TabSet? = null,
    onSearch: (() -> Unit)? = null,
    searchKeys: List<String> = listOf("Ctrl", "Space"),
    history: History? = null,
    /**
     * While the program still opens what the window shows: the window's own buttons act and nothing else in the bar does,
     * where a press moves the window as one on its empty part.
     */
    waiting: Boolean = false,
    /** On the menu's button and the search, which open what gives the keyboard back as it closes. */
    doors: Modifier = Modifier,
    /** The second side's tabs, in a window that shows two documents side by side; [tabs] are then the first's. */
    sides: TabSides? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val button = Ditto.sizes.control
    val measurer = rememberTextMeasurer()
    val style = Ditto.type.label
    val density = LocalDensity.current
    val named = remember(name, style, density) { with(density) { (measurer.measure(name, style, maxLines = 1).size.width + 1).toDp() }.coerceAtMost(MOST_NAME) } + 8.dp
    // Where the window's own buttons lie, which a press reaches while the program is [waiting].
    val own = remember { OwnButtons() }
    val moves = when {
        window == null -> if (waiting) Modifier.moves(null, true, own) else Modifier
        window.handlesCaption -> Modifier.tellsCaption(window)
        else -> Modifier.moves(window, waiting, own)
    }
    val owned = if (window?.handlesCaption == true && !waiting) Modifier.takesPresses(window) else Modifier
    val ownedButtons = if (window?.handlesCaption == true) Modifier.takesPresses(window) else Modifier
    val drawsButtons = window != null && window.systemButtons == 0.dp
    BoxWithConstraints(modifier.fillMaxWidth().height(titleBarHeight).background(if (Ditto.touch) Ditto.colors.surface else Ditto.colors.surfaceContainer).onGloballyPositioned { own.bar = it }.then(moves)) {
        if (Ditto.touch) return@BoxWithConstraints PhoneTitle(name, mark, markTint, window, menu, menuState, onHome, atHome, tabs, onSearch, searchKeys, doors, owned) {
            if (window != null && drawsButtons) WindowButtons(window, ownedButtons.onGloballyPositioned { own.buttons = it })
        }.also { window?.TopEdge() }
        val before = (window?.systemButtons ?: 0.dp) + 4.dp + (if (mark != null) 36.dp else 16.dp) + (if (menu != null) button else 0.dp) + (if (onHome != null) ICON_TAB else 0.dp)
        val after = 8.dp + (if (history != null) (button + IconSize.Small.box()) * 2 + 8.dp else 0.dp) + (if (drawsButtons) window.buttonWidth * 3 + BETWEEN_BUTTONS * 2 else 0.dp)
        val wishedTabs = if (tabs != null) wishedWidth(tabs) else 0.dp
        val searchWide = if (onSearch != null) SEARCH + 12.dp else 0.dp
        val whole = maxWidth
        // Followed only where it changes what shows: the sides move with every step their edge is dragged.
        val shows by if (sides == null) remember(whole, before, after, wishedTabs, searchWide, named, mark == null) {
            val free = whole - before - after - wishedTabs - searchWide - DRAG
            mutableStateOf(Shows(mark == null || free >= named, free >= 0.dp))
        } else {
            val wishedSecond = wishedWidth(sides.second)
            remember(sides.places, whole, before, after, wishedTabs, wishedSecond, searchWide, named, mark == null, density) {
                derivedStateOf {
                    val from = own.bar?.takeIf { it.isAttached }?.localToWindow(Offset.Zero)?.x ?: 0f
                    val first = with(density) { sides.places.first?.let { (it.left - from).toDp() } } ?: 0.dp
                    val second = with(density) { sides.places.second?.let { (it.left - from).toDp() } } ?: (whole / 2)
                    Shows(
                        // Beside the first side's tabs, where they start or in what they leave.
                        mark == null || before + named <= first || before + named + wishedTabs <= second,
                        second + wishedSecond + DRAG + searchWide + after <= whole,
                    )
                }
            }
        }
        val nameShows = shows.name
        val searchShows = shows.search
        Row(Modifier.fillMaxSize().padding(start = window?.systemButtons ?: 0.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                if (mark != null) Image(mark, if (nameShows) null else name.text, Modifier.size(20.dp), colorFilter = if (markTint == Color.Unspecified) null else ColorFilter.tint(markTint))
                if (nameShows) BasicText(name, Modifier.widthIn(max = MOST_NAME), style.copy(color = Ditto.colors.onSurface), overflow = TextOverflow.Ellipsis, maxLines = 1)
            }
            if (menu != null) TitleMenuButton(menuState, doors, owned, IconSize.Normal, menu)
            Spacer(Modifier.width(4.dp))
            val home: @Composable () -> Unit = { if (onHome != null) HomeTab(atHome, homeKeys, tabs, owned.onGloballyPositioned { tabs?.places?.home = it }, onHome) }
            // What the tabs leave is where the window is dragged by.
            val row: @Composable (TabSet?, Modifier) -> Unit = { set, inBar -> Box(inBar.fillMaxHeight().onGloballyPositioned { set?.places?.bar = it }) { if (set != null) Tabs(set, owned) } }
            if (sides == null) {
                // Beside what scrolls, so that it stays in sight.
                home()
                row(tabs, Modifier.weight(1f))
            } else SidesOfBar(sides.places, if (onHome != null) ICON_TAB else 0.dp, Modifier.weight(1f)) {
                Row(Modifier.fillMaxSize()) {
                    home()
                    row(tabs, Modifier.weight(1f))
                }
                row(sides.second, Modifier.fillMaxWidth())
            }
            Row(owned, verticalAlignment = Alignment.CenterVertically, content = actions)
            if (onSearch != null) Box(owned.padding(horizontal = 6.dp)) {
                if (searchShows) SearchDoor(onSearch, searchKeys, doors) else IconButton(DittoIcons.Search, Ditto.words.search, onSearch, doors, keys = searchKeys)
            }
            if (history != null) Row(owned.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                HistorySteps(DittoIcons.Undo, Ditto.words.undo, history.undoName, Ditto.words.undoHistory, history.undo, history.undoKeys, history.undoTag, Ditto.words.nothingToUndo, history.onUndo)
                HistorySteps(DittoIcons.Redo, Ditto.words.redo, history.redoName, Ditto.words.redoHistory, history.redo, history.redoKeys, history.redoTag, Ditto.words.nothingToRedo, history.onRedo)
            }
            if (window != null && drawsButtons) WindowButtons(window, ownedButtons.onGloballyPositioned { own.buttons = it })
        }
        window?.TopEdge()
    }
}

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun TitleBar(
    name: AnnotatedString, modifier: Modifier = Modifier, mark: Painter? = null, markTint: Color = Color.Unspecified, window: TitleWindow? = null, menu: (() -> List<MenuEntry>)? = null,
    menuState: TitleMenu? = null, onHome: (() -> Unit)? = null, atHome: Boolean = false, homeKeys: List<String> = emptyList(), tabs: TabSet? = null, onSearch: (() -> Unit)? = null,
    searchKeys: List<String> = listOf("Ctrl", "Space"), history: History? = null, waiting: Boolean = false, doors: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {},
): Unit = TitleBar(name, modifier, mark, markTint, window, menu, menuState, onHome, atHome, homeKeys, tabs, onSearch, searchKeys, history, waiting, doors, null, actions)

/** Whether a bar has room for the program's name, and for the search as a field. */
private data class Shows(val name: Boolean, val search: Boolean)

/**
 * The two sides' rows of tabs in what a bar has between its menu and its search, each from where its side starts in the
 * window ([places]). Where that is under the bar's own things a row starts after them, and each keeps room for one tab,
 * the first beside [home].
 */
@Composable
private fun SidesOfBar(places: SidePlaces, home: Dp, modifier: Modifier, rows: @Composable () -> Unit) {
    var at by remember { mutableStateOf(0f) }
    Layout(rows, modifier.fillMaxHeight().onGloballyPositioned { at = it.localToWindow(Offset.Zero).x }) { (first, second), constraints ->
        val width = constraints.maxWidth
        val least = SIDE_TABS.roundToPx()
        val firstLeast = least + home.roundToPx()
        val parts = ((places.second?.left ?: (at + width / 2f)) - at).roundToInt()
            .coerceAtMost(width - least).coerceAtLeast(firstLeast.coerceAtMost(width))
        val from = ((places.first?.left ?: at) - at).roundToInt().coerceIn(0, (parts - firstLeast).coerceAtLeast(0))
        val one = first.measure(Constraints.fixed(parts - from, constraints.maxHeight))
        val two = second.measure(Constraints.fixed(width - parts, constraints.maxHeight))
        layout(width, constraints.maxHeight) {
            one.place(from, 0)
            two.place(parts, 0)
        }
    }
}

/** Opens the [menu], by the program's own [given] state where it opens it itself too. */
@Composable
internal fun TitleMenuButton(given: TitleMenu?, doors: Modifier, owned: Modifier, size: IconSize, menu: () -> List<MenuEntry>) {
    var opened by remember { mutableStateOf(false) }
    val state = given ?: TitleMenu(opened, { opened = it })
    Box(owned.opensMenu()) {
        IconButton(DittoIcons.Menu, Ditto.words.menu, { state.onOpen(!state.open) }, doors, size, on = state.open)
        if (state.open) Menu({ state.onOpen(false) }, letters = state.letters, tag = state.tag, opened = state.opened, entries = menu)
    }
}

@Composable
private fun WindowButtons(window: TitleWindow, modifier: Modifier) = Row(modifier, Arrangement.spacedBy(BETWEEN_BUTTONS)) {
    val places = window.offersPlaces
    if (places) DisposableEffect(window) { onDispose { window.maximiseButtonAt(null) } }
    WindowButton(window, DittoIcons.Remove, Ditto.words.minimise, onClick = window::minimise)
    WindowButton(window, if (window.maximised) DittoIcons.FilterNone else DittoIcons.CropSquare, if (window.maximised) Ditto.words.putBack else Ditto.words.maximise, 14.dp, modifier = if (places) Modifier.onGloballyPositioned { window.maximiseButtonAt(it.boundsInWindow()) } else Modifier, tells = !places, onClick = window::toggleMaximised)
    WindowButton(window, DittoIcons.Close, Ditto.words.close, closes = true, onClick = window::close)
}

/** How tall a [TitleBar] is. */
public val titleBarHeight: Dp
    @Composable get() = if (Ditto.touch) 56.dp else 40.dp

private class OwnButtons {
    var bar: LayoutCoordinates? = null
    var buttons: LayoutCoordinates? = null

    /** Whether [at] in the bar is on one of the window's own buttons. */
    operator fun contains(at: Offset): Boolean {
        val bar = bar?.takeIf { it.isAttached } ?: return false
        return buttons?.takeIf { it.isAttached }?.let { bar.localBoundingBoxOf(it).contains(at) } == true
    }
}

/** What opens the search, drawn as the field it leads to. */
@Composable
private fun SearchDoor(onSearch: () -> Unit, keys: List<String>, modifier: Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier.width(SEARCH).height(if (Ditto.touch) 40.dp else Ditto.sizes.control).pressable(shape, ground = Ditto.colors.well, onClick = onSearch).border(1.dp, Ditto.colors.edge, shape).padding(start = 12.dp, end = 6.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Icon(DittoIcons.Search, null, size = 14.dp)
        Text(Ditto.words.search, Modifier.weight(1f), Ditto.type.small, Ditto.colors.onSurfaceVariant)
        if (!Ditto.touch && keys.isNotEmpty()) Keycaps(keys)
    }
}

/** One step back or forward, and beside it the list of them, where running one runs every step above it too. */
@Composable
private fun HistorySteps(icon: ImageVector, name: String, says: String, list: String, steps: List<String>, keys: List<String>, tag: String?, none: String, onSteps: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(icon, if (steps.isEmpty()) name else says.ifEmpty { "$name ${steps.first()}" }, { onSteps(1) }, keys = keys, enabled = steps.isNotEmpty(), why = none)
    Box(Modifier.opensMenu()) {
        IconButton(DittoIcons.KeyboardArrowDown, list, { open = !open }, if (tag == null) Modifier else Modifier.testTag(tag), size = IconSize.Small, on = open, enabled = steps.isNotEmpty(), why = none)
        if (open) Menu({ open = false }, most = 12, through = true, tag = tag) { steps.mapIndexed { at, step -> MenuItem(step) { onSteps(at + 1) } } }
    }
}

@Composable
private fun WindowButton(window: TitleWindow, icon: ImageVector, name: String, size: Dp = 16.dp, closes: Boolean = false, modifier: Modifier = Modifier, tells: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Tooltip(if (tells) name else "") {
        Box(modifier.width(window.buttonWidth).fillMaxHeight().hoverable(source).background(if (closes && hovered) CLOSE_RED else Color.Transparent).pressable(RectangleShape, onClick = onClick), Alignment.Center) {
            Icon(icon, name, size = size, tint = if (closes && hovered) Color.White else Ditto.colors.onSurfaceVariant)
        }
    }
}

/**
 * A press where nothing else takes it moves the window, once the pointer moves; two make it large or put it back. Begun at
 * the press itself, the system's own move would keep the second press from ever getting here. While [waiting] every press
 * but one on the window's [own] buttons is such a press, wherever in the bar it falls; without a [window] it does nothing.
 */
private fun Modifier.moves(window: TitleWindow?, waiting: Boolean, own: OwnButtons): Modifier = pointerInput(window, waiting) {
    var last: Long? = null
    val pass = if (waiting) PointerEventPass.Initial else PointerEventPass.Main
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true, pass = pass)
        if (waiting) {
            if (down.position in own) return@awaitEachGesture
            down.consume()
        }
        if (window == null || !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
        if (last?.let { down.uptimeMillis - it < viewConfiguration.doubleTapTimeoutMillis } == true) {
            last = null
            window.toggleMaximised()
            return@awaitEachGesture
        }
        while (true) {
            val change = awaitPointerEvent(pass).changes.firstOrNull { it.id == down.id } ?: break
            last = change.uptimeMillis
            if (!change.pressed || change.isConsumed) break
            if (waiting) change.consume()
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                last = null
                window.startMove()
                break
            }
        }
    }
}

private fun Modifier.tellsCaption(window: TitleWindow): Modifier = composed {
    DisposableEffect(window) { onDispose { window.captionAt(null) } }
    onGloballyPositioned { window.captionAt(it.boundsInWindow()) }
}

private fun Modifier.takesPresses(window: TitleWindow): Modifier = composed {
    val part = remember { Any() }
    DisposableEffect(window) { onDispose { window.takesPressesAt(part, null) } }
    onGloballyPositioned { window.takesPressesAt(part, it.boundsInWindow()) }
}

private val SEARCH = 260.dp

/** The least room each side's tabs keep in the bar of a window of two: a tab as narrow as they get. */
private val SIDE_TABS = 96.dp

/** As much of a program's name as the bar shows. */
private val MOST_NAME = 320.dp

/** Kept free between the tabs and the search, to take hold of the window by. */
internal val DRAG = 48.dp

/** Between two of the window's own buttons. */
private val BETWEEN_BUTTONS = 2.dp

/** The red Windows gives a close button under the pointer. */
private val CLOSE_RED = Color(0xFFC42B1C)
