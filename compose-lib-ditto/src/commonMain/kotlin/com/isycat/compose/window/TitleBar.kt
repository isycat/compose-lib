package com.isycat.compose.window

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.IconButton
import com.isycat.compose.actions.IconSize
import com.isycat.compose.actions.Keycaps
import com.isycat.compose.actions.box
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.popups.Menu
import com.isycat.compose.popups.MenuEntry
import com.isycat.compose.popups.MenuItem
import com.isycat.compose.popups.Tooltip
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text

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

    /**
     * True where the system moves and maximises the window from the bar by itself, as from its own caption. It is then told
     * where the bar is ([captionAt]) and which parts of it take their own presses ([takesPressesAt]), in the window's
     * pixels, or null once they are gone.
     */
    public val handlesCaption: Boolean get() = false

    public fun captionAt(area: Rect?) {}

    public fun takesPressesAt(part: Any, area: Rect?) {}

    /** Over the top 6 of the bar, where nothing of the window's own frame is left to size it by. */
    @Composable
    public fun TopEdge() {}
}

/** The steps that can be undone and done again, by name, the next one first. [onUndo] and [onRedo] hear how many to take. */
public class History(
    public val undo: List<String>,
    public val redo: List<String>,
    public val undoKeys: List<String> = listOf("Ctrl", "Z"),
    public val redoKeys: List<String> = listOf("Ctrl", "Y"),
    public val onUndo: (Int) -> Unit,
    public val onRedo: (Int) -> Unit,
)

/**
 * A window's top row: the program's [mark] and [name], its [menu], home, its documents, room to drag the window by, the one
 * search it has, undo and redo with their histories, and the window's own buttons.
 *
 * As the window narrows the name goes first, then the search becomes an icon, then the tabs get narrower and scroll.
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
) {
    val height = if (Ditto.touch) 48.dp else 40.dp
    val button = Ditto.sizes.control
    val measurer = rememberTextMeasurer()
    val named = with(LocalDensity.current) { (measurer.measure(name, Ditto.type.label, maxLines = 1).size.width + 1).toDp() } + 8.dp
    val moves = when {
        window == null -> Modifier
        window.handlesCaption -> Modifier.tellsCaption(window)
        else -> Modifier.moves(window)
    }
    val owned = if (window?.handlesCaption == true) Modifier.takesPresses(window) else Modifier
    val drawsButtons = window != null && window.systemButtons == 0.dp
    BoxWithConstraints(modifier.fillMaxWidth().height(height).background(Ditto.colors.surfaceContainer).then(moves)) {
        val sides = (window?.systemButtons ?: 0.dp) + 4.dp + (if (mark != null) 36.dp else 16.dp) + button * listOf(menu, onHome).count { it != null } + 8.dp +
            (if (history != null) (button + IconSize.Small.box()) * 2 + 8.dp else 0.dp) + (if (drawsButtons) WINDOW_BUTTON * 3 else 0.dp)
        val wished = sides + if (tabs != null) wishedWidth(tabs) else 0.dp
        val searchWide = if (onSearch != null) SEARCH + 12.dp else 0.dp
        val nameShows = mark == null || maxWidth >= wished + searchWide + named + DRAG
        val searchShows = maxWidth >= wished + searchWide + DRAG
        Row(Modifier.fillMaxSize().padding(start = window?.systemButtons ?: 0.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                if (mark != null) Image(mark, if (nameShows) null else name, Modifier.size(20.dp))
                if (nameShows) Text(name, style = Ditto.type.label, color = Ditto.colors.onSurface)
            }
            if (menu != null) {
                var open by remember { mutableStateOf(false) }
                Box(owned) {
                    IconButton(DittoIcons.Menu, Ditto.words.menu, { open = !open }, on = open)
                    if (open) Menu({ open = false }, entries = menu)
                }
            }
            if (onHome != null) IconButton(DittoIcons.Home, Ditto.words.home, onHome, owned, on = atHome)
            Spacer(Modifier.width(4.dp))
            // What the tabs leave is where the window is dragged by.
            Box(Modifier.weight(1f)) { if (tabs != null) Tabs(tabs, owned) }
            Row(owned, verticalAlignment = Alignment.CenterVertically, content = actions)
            if (onSearch != null) Box(owned.padding(horizontal = 6.dp)) {
                if (searchShows) SearchDoor(onSearch, searchKeys) else IconButton(DittoIcons.Search, Ditto.words.search, onSearch, keys = searchKeys)
            }
            if (history != null) Row(owned.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Steps(DittoIcons.Undo, Ditto.words.undo, Ditto.words.undoHistory, history.undo, history.undoKeys, history.onUndo)
                Steps(DittoIcons.Redo, Ditto.words.redo, Ditto.words.redoHistory, history.redo, history.redoKeys, history.onRedo)
            }
            if (window != null && drawsButtons) Row(owned) {
                WindowButton(DittoIcons.Remove, Ditto.words.minimise, onClick = window::minimise)
                WindowButton(if (window.maximised) DittoIcons.FilterNone else DittoIcons.CropSquare, if (window.maximised) Ditto.words.putBack else Ditto.words.maximise, 14.dp, onClick = window::toggleMaximised)
                WindowButton(DittoIcons.Close, Ditto.words.close, closes = true, onClick = window::close)
            }
        }
        window?.TopEdge()
    }
}

/** What opens the search, drawn as the field it leads to. */
@Composable
private fun SearchDoor(onSearch: () -> Unit, keys: List<String>) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.width(SEARCH).height(if (Ditto.touch) 40.dp else 28.dp).pressable(shape, ground = Ditto.colors.well, onClick = onSearch).border(1.dp, Ditto.colors.edge, shape).padding(start = 12.dp, end = 6.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Icon(DittoIcons.Search, null, size = 14.dp)
        Text(Ditto.words.search, Modifier.weight(1f), Ditto.type.small, Ditto.colors.onSurfaceVariant)
        if (!Ditto.touch) Keycaps(keys)
    }
}

/** One step back or forward, and beside it the list of them, where running one runs every step above it too. */
@Composable
private fun Steps(icon: ImageVector, name: String, list: String, steps: List<String>, keys: List<String>, onSteps: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(icon, if (steps.isEmpty()) name else "$name ${steps.first()}", { onSteps(1) }, keys = keys, enabled = steps.isNotEmpty())
    Box {
        IconButton(DittoIcons.KeyboardArrowDown, list, { open = !open }, size = IconSize.Small, on = open, enabled = steps.isNotEmpty())
        if (open) Menu({ open = false }, most = 12, through = true) { steps.mapIndexed { at, step -> MenuItem(step) { onSteps(at + 1) } } }
    }
}

@Composable
private fun WindowButton(icon: ImageVector, name: String, size: Dp = 16.dp, closes: Boolean = false, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Tooltip(name) {
        Box(Modifier.width(WINDOW_BUTTON).fillMaxHeight().hoverable(source).background(if (closes && hovered) CLOSE_RED else Color.Transparent).pressable(RectangleShape, onClick = onClick), Alignment.Center) {
            Icon(icon, name, size = size, tint = if (closes && hovered) Color.White else Ditto.colors.onSurfaceVariant)
        }
    }
}

/**
 * A press where nothing else takes it moves the window, once the pointer moves; two make it large or put it back. Begun at
 * the press itself, the system's own move would keep the second press from ever getting here.
 */
private fun Modifier.moves(window: TitleWindow): Modifier = pointerInput(window) {
    var last: Long? = null
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        if (!currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
        if (last?.let { down.uptimeMillis - it < viewConfiguration.doubleTapTimeoutMillis } == true) {
            last = null
            window.toggleMaximised()
            return@awaitEachGesture
        }
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            last = change.uptimeMillis
            if (!change.pressed || change.isConsumed) break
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
private val WINDOW_BUTTON = 46.dp

/** Kept free between the tabs and the search, to take hold of the window by. */
private val DRAG = 48.dp

/** The red Windows gives a close button under the pointer. */
private val CLOSE_RED = Color(0xFFC42B1C)
