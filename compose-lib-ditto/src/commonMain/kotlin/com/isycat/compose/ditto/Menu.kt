package com.isycat.compose.ditto

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.PopupPositionProvider
import kotlinx.coroutines.launch

/** What a menu lists. */
public sealed interface MenuEntry

/**
 * One thing to do, by [text]. [keys] are drawn as keys at the right, as the program binds them, or left out; other words there stay
 * plain text. [why] says why it cannot run now. What [deletes] is red and stands last. One with a [submenu] opens it beside its row.
 */
@Stable
public class MenuItem(
    public val text: String,
    public val icon: ImageVector? = null,
    public val keys: String = "",
    /** Whether it is what is chosen, or on: its row is filled, with a check at the end, before its keys. */
    public val checked: Boolean = false,
    public val enabled: Boolean = true,
    public val why: String = "",
    public val deletes: Boolean = false,
    public val submenu: (() -> List<MenuEntry>)? = null,
    /** A colour the icon has of its own, as an operation's. */
    public val iconColor: Color = Color.Unspecified,
    /** Heard as the row lights, so a list can show the choice on the model before it is made. */
    public val onLit: (() -> Unit)? = null,
    /** What it looks like, in place of an icon: a swatch, a line's own style, a small picture. */
    public val picture: (@Composable () -> Unit)? = null,
    /** Quieter words straight after its text: what tells it from another of the same name, as the directory of a file, or how many there are of it. */
    public val detail: String = "",
    /** Says more in a tooltip, as the whole path of a file. Why it cannot run now is [why]. */
    public val about: String = "",
    /** Its text in a face of its own, as a list of fonts shows them. */
    public val font: FontFamily? = null,
    /** The parts of its text that what is searched for matched: bold. */
    public val matched: List<IntRange> = emptyList(),
    /**
     * What can be done with the thing the row stands for, as rename or remove one of a list: opens over this menu at the pointer on
     * a right press, as a finger that rested is let go, or by the Menu key. This menu stays open beneath until one of them is picked.
     */
    public val menu: (() -> List<MenuEntry>)? = null,
    public val onClick: () -> Unit = {},
) : MenuEntry {
    @Deprecated("Kept for programs built against 1.0.51", level = DeprecationLevel.HIDDEN)
    public constructor(
        text: String, icon: ImageVector? = null, keys: String = "", checked: Boolean = false, enabled: Boolean = true, why: String = "", deletes: Boolean = false, submenu: (() -> List<MenuEntry>)? = null,
        iconColor: Color = Color.Unspecified, onLit: (() -> Unit)? = null, picture: (@Composable () -> Unit)? = null, detail: String = "", about: String = "", font: FontFamily? = null, matched: List<IntRange> = emptyList(),
        onClick: () -> Unit = {},
    ) : this(text, icon, keys, checked, enabled, why, deletes, submenu, iconColor, onLit, picture, detail, about, font, matched, null, onClick)

    @Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
    public constructor(
        text: String, icon: ImageVector? = null, keys: String = "", checked: Boolean = false, enabled: Boolean = true, why: String = "", deletes: Boolean = false, submenu: (() -> List<MenuEntry>)? = null,
        iconColor: Color = Color.Unspecified, onLit: (() -> Unit)? = null, picture: (@Composable () -> Unit)? = null, detail: String = "", about: String = "", font: FontFamily? = null, onClick: () -> Unit = {},
    ) : this(text, icon, keys, checked, enabled, why, deletes, submenu, iconColor, onLit, picture, detail, about, font, emptyList(), null, onClick)

    /** Closes what the row stands for, by a cross at its end that leaves the menu open. */
    internal var onClose: (() -> Unit)? = null

    /** A mark at its row's end, and what that says. */
    internal var end: Pair<ImageVector, String>? = null

    /** Heard as its row is drawn. */
    internal var onShown: (() -> Unit)? = null
    internal var unsaved = false
}

/** Parts one group from the next. Never two in a row, and none at either end: the menu sees to it. */
public object MenuLine : MenuEntry

/** Names a group of a long menu, such as kinds of node, and [about] says beside it what they are for. A menu has no title of its own. */
public class MenuHeading(public val text: String, public val about: String = "") : MenuEntry {
    @Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
    public constructor(text: String) : this(text, "")
}

/** Says more under a [MenuHeading], in up to three lines, as why a choice is asked for. */
public class MenuNote(public val text: String) : MenuEntry

/**
 * Sets something beside the choices, by [text] with its [value], a field of a panel, at least [width] wide after it: the radius
 * of the tool whose menu it is. Using it leaves the menu open, and while the keyboard is in it the menu has only Escape.
 */
@Stable
public class MenuSetting(public val text: String, public val width: Dp = 110.dp, public val value: @Composable () -> Unit) : MenuEntry

/**
 * A program's own [content] among the choices, as wide as the menu, where a [MenuSetting] does not do: settings that are
 * each turned on by a box, a button that clears them. Using it leaves the menu open. Content that scrolls by itself, as a
 * [PickerGrid], can't say how wide it is: it is given a [width], and the menu is at least that wide.
 */
@Stable
public class MenuPart(public val width: Dp?, public val content: @Composable () -> Unit) : MenuEntry {
    public constructor(content: @Composable () -> Unit) : this(null, content)

    internal var tall: Int = 0
}

/** A menu under the place it is called from, [gap] clear of it. */
@Composable
public fun Menu(
    onClose: () -> Unit,
    side: Side = Side.Below,
    along: Along = Along.Start,
    gap: Dp = 4.dp,
    least: Dp = 200.dp,
    most: Int = Int.MAX_VALUE,
    /** Lights every entry down to the one the pointer is on, where running one runs them all, as steps to undo. */
    through: Boolean = false,
    /** The letter of each row, from the rows' texts: pressed, it runs its row, or opens its submenu, instead of lighting it. */
    letters: ((texts: List<String>) -> List<Char?>)? = null,
    /** Marks its rows for tests, the first `[tag]:0`. */
    tag: String? = null,
    /** The submenus open as it opens, by their rows' texts, this menu's first, as a tour of the program opens them. */
    opened: List<String> = emptyList(),
    entries: () -> List<MenuEntry>,
) {
    val away = with(LocalDensity.current) { gap.roundToPx() }
    MenuPopup(remember(side, along, away) { Beside(side, along, away) }, onClose, entries, least, most, through, letters, tag, opened, onDone = onClose)
}

/**
 * [content] with a menu at the pointer on a right press. [entries] are asked for as it opens; none opens nothing. A
 * right press never cancels anything. A finger that rests half a second does the same as it is let go, and presses nothing.
 */
@Composable
public fun ContextMenu(entries: () -> List<MenuEntry>, modifier: Modifier = Modifier, content: @Composable () -> Unit): Unit = ContextMenu(entries, modifier, { true }, {}, content = content)

/**
 * [ContextMenu] for many things at once, as the rows of a list: a press is only its business where one is [on] one of them.
 * [opens] runs before the menu shows, as to take the keyboard, which is then given back there once the menu has gone.
 */
@Composable
internal fun ContextMenu(
    entries: () -> List<MenuEntry>, modifier: Modifier, on: () -> Boolean, opens: () -> Unit, called: Called = remember { Called() },
    /** Heard as an entry is picked, before it runs. */
    onPicked: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val hits by rememberUpdatedState(on)
    val opening by rememberUpdatedState(opens)
    val around = LocalRested.current
    val rested = remember(around) { Rested(around) }
    val slid = remember { SlidTo() }
    val lies = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Box(
        modifier.onPlaced { lies[0] = it }.pointerInput(rested) {
            awaitEachGesture {
                val event = awaitPointerEvent()
                val finger = event.changes.first()
                if (event.type == PointerEventType.Press && !hits()) return@awaitEachGesture
                if (event.type == PointerEventType.Press && finger.type == PointerType.Touch) {
                    // Heard before what lies around it, which leaves the finger to it.
                    around?.leave(finger.id)
                    if (restsUntilLetGo(finger) && rested.left != finger.id) {
                        opening()
                        called.at = finger.position.round()
                    }
                    return@awaitEachGesture
                }
                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed && event.changes.none { it.isConsumed }) {
                    event.changes.forEach { it.consume() }
                    opening()
                    called.at = event.changes.first().position.round()
                    // Held, it slides to a row and is let go there.
                    slides(slid, event.changes.first()) { here -> lies[0]?.takeIf { it.isAttached }?.localToWindow(here) }
                }
            }
        },
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalRested provides rested, content = content)
        called.at?.let { point ->
            val shown = remember(point) { entries() }
            if (shown.isEmpty()) called.at = null else CompositionLocalProvider(LocalSlidTo provides slid) {
                MenuPopup(remember(point) { AtPoint(point) }, { called.at = null }, { shown }, 200.dp, Int.MAX_VALUE) {
                    called.at = null
                    onPicked()
                }
            }
        }
    }
}

/** Where a [ContextMenu] is open, from its content's corner. */
internal class Called {
    var at by mutableStateOf<IntOffset?>(null)
}

/** The rows of a menu, and its submenus, that the press which opened it may slide to while it is held, and be let go on. */
internal class SlidTo {
    class Row(var place: LayoutCoordinates? = null, var light: () -> Unit = {}, var run: () -> Unit = {})

    /** Those that opened last lie on top. */
    val rows = mutableListOf<Row>()

    fun under(at: Offset): Row? = rows.lastOrNull { row -> row.place?.takeIf { it.isAttached }?.let { Rect(it.positionInWindow(), it.size.toSize()).contains(at) } == true }
}

/**
 * Follows the press [from], whose places [inWindow] tells in the window, over the rows of [slid] until it is let go. A press let
 * go at once, or where it came down, only opened the menu.
 */
private suspend fun AwaitPointerEventScope.slides(slid: SlidTo, from: PointerInputChange, inWindow: (Offset) -> Offset?) {
    var slides = false
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == from.id } ?: return
        change.consume()
        if (!slides && (change.position - from.position).getDistance() > viewConfiguration.touchSlop) slides = true
        val row = if (slides) inWindow(change.position)?.let(slid::under) else null
        if (change.pressed) row?.light?.invoke()
        else {
            if (change.uptimeMillis - from.uptimeMillis >= DittoMotion.HOLD) row?.run?.invoke()
            return
        }
    }
}

private val LocalSlidTo = staticCompositionLocalOf<SlidTo?> { null }

/** A row the press that opened the menu may slide to. */
@Composable
private fun Modifier.slidTo(onLight: () -> Unit, onRun: () -> Unit): Modifier {
    val slid = LocalSlidTo.current ?: return this
    val row = remember { SlidTo.Row() }
    DisposableEffect(slid) {
        slid.rows += row
        onDispose { slid.rows -= row }
    }
    SideEffect {
        row.light = onLight
        row.run = onRun
    }
    return onGloballyPositioned { row.place = it }
}

/** Which finger a [ContextMenu] has left to one that lies in it, and so do those [around] it. */
private class Rested(private val around: Rested?) {
    var left: PointerId? = null
        private set

    fun leave(finger: PointerId) {
        left = finger
        around?.leave(finger)
    }
}

private val LocalRested = compositionLocalOf<Rested?> { null }

/** Whether [finger] rests where it came down for as long as a long press takes, and is then let go there. What it lies on does not hear it let go. */
private suspend fun AwaitPointerEventScope.restsUntilLetGo(finger: PointerInputChange): Boolean {
    val rests = try {
        withTimeout(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == finger.id } ?: break
                if (event.changes.size > 1 || !change.pressed || change.isConsumed || (change.position - finger.position).getDistance() > viewConfiguration.touchSlop) break
            }
            false
        }
    } catch (_: PointerEventTimeoutCancellationException) {
        true
    }
    while (rests) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == finger.id } ?: break
        if (event.changes.size > 1 || (change.position - finger.position).getDistance() > viewConfiguration.touchSlop) break
        if (!change.pressed) return true.also { change.consume() }
    }
    return false
}

/** A [Menu] where [place] says, for a program that hears the press itself. A choice made calls [onDone] in place of [onClose]. */
@Composable
public fun Menu(
    onClose: () -> Unit,
    place: PopupPositionProvider,
    onDone: () -> Unit = onClose,
    least: Dp = 200.dp,
    letters: ((texts: List<String>) -> List<Char?>)? = null,
    tag: String? = null,
    opened: List<String> = emptyList(),
    entries: () -> List<MenuEntry>,
): Unit = MenuPopup(place, onClose, entries, least, Int.MAX_VALUE, letters = letters, tag = tag, opened = opened, onDone = onDone)

/** At the pointer, turned away from the window's edges. */
internal class AtPoint(private val point: IntOffset) : PopupPositionProvider, AtPlace {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val at = anchorBounds.topLeft + point
        fun turned(from: Int, length: Int, room: Int) = within(if (from + length <= room) from else from - length, length, room)
        return IntOffset(turned(at.x, popupContentSize.width, windowSize.width), turned(at.y, popupContentSize.height, windowSize.height))
    }
}

/**
 * Where a submenu opens: its edge on the edge of the row that opened it, its first row level with that row, so [lift] (the
 * menu's own padding) higher; to the right, or to the left where the window has no room there; and up only as far as
 * the window's end asks for. As ditto-editor-module-host's submenuPosition has it.
 */
internal class BesideRow(private val lift: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val right = anchorBounds.right + popupContentSize.width <= windowSize.width || anchorBounds.left < popupContentSize.width
        return IntOffset(
            within(if (right) anchorBounds.right else anchorBounds.left - popupContentSize.width, popupContentSize.width, windowSize.width),
            within(anchorBounds.top - lift, popupContentSize.height, windowSize.height),
        )
    }
}

@Composable
internal fun MenuPopup(place: PopupPositionProvider, onClose: () -> Unit, entries: () -> List<MenuEntry>, least: Dp, most: Int, through: Boolean = false, letters: ((List<String>) -> List<Char?>)? = null, tag: String? = null, opened: List<String> = emptyList(), ticksStay: Boolean = false, keys: Boolean = true, onDone: () -> Unit) {
    Layer(place, onClose, focusable = keys) {
        FocusedMenu(entries(), onClose, least, most, through, letters, tag, opened, ticksStay, keys, onDone)
    }
}

/**
 * What a [Menu] shows, for a program that opens its popups in a way of its own: put it in one that takes the keyboard.
 * [onDone] is heard as an entry runs, before it does, and [onClose] as the keys leave the menu.
 */
@Composable
public fun MenuContent(
    entries: List<MenuEntry>, onClose: () -> Unit, least: Dp = 200.dp, most: Int = Int.MAX_VALUE, through: Boolean = false,
    letters: ((texts: List<String>) -> List<Char?>)? = null, tag: String? = null, opened: List<String> = emptyList(), onDone: () -> Unit = onClose,
): Unit = FocusedMenu(entries, onClose, least, most, through, letters, tag, opened, ticksStay = false, takes = true, onDone)

@Composable
internal fun FocusedMenu(
    entries: List<MenuEntry>, onClose: () -> Unit, least: Dp, most: Int, through: Boolean, letters: ((List<String>) -> List<Char?>)?, tag: String?, opened: List<String>, ticksStay: Boolean, takes: Boolean, onDone: () -> Unit,
) {
    val keys = remember { FocusRequester() }
    LaunchedEffect(takes) { if (takes) keys.requestFocus() }
    MenuBody(entries, onDone, Modifier.focusRequester(keys), least, most, through = through, letters = letters, tag = tag, opened = opened, ticksStay = ticksStay, onLeave = onClose)
}

/**
 * Choices drawn as a menu while something else keeps the keyboard, as the actions at a caret are listed under it: the
 * program has the keys and says which of the items is [lit] (counted without headings and lines, -1 for none), kept in
 * sight. [onLit] hears the pointer come over one, and a press runs it.
 */
@Composable
public fun MenuChoices(entries: List<MenuEntry>, lit: Int, modifier: Modifier = Modifier, onLit: (Int) -> Unit = {}, least: Dp = 200.dp) {
    val scroll = rememberScrollState()
    val places = remember(entries) { IntArray(entries.size) }
    val items = remember(entries) { entries.indices.filter { entries[it] is MenuItem } }
    val at = items.getOrElse(lit) { -1 }
    val density = LocalDensity.current
    val row = Ditto.sizes.menuRow
    val names = settingNames(entries)
    LaunchedEffect(entries, at) {
        if (at < 0) return@LaunchedEffect
        withFrameNanos { }
        with(density) { scroll.reveal(places[at], places[at] + row.roundToPx(), FADE.roundToPx()) }
    }
    val mouse = rememberPointerMoves()
    FloatingContent {
        Box(modifier.floating(Floating.Menu).then(mouse.over).widthIn(min = least).width(IntrinsicSize.Max).padding(PADDING).focusProperties { canFocus = false }) {
            ScrollHints(scroll) {
                Column(Modifier.fillMaxWidth().verticalScroll(scroll)) {
                    entries.forEachIndexed { index, entry ->
                        Box(Modifier.onPlaced { places[index] = it.positionInParent().y.toInt() }) {
                            if (entry is MenuItem) MenuRow(entry, index == at, false, null, null, null, emptyList(), mouse, { onLit(items.indexOf(index)) }, {}, {}, Modifier) { if (entry.enabled) entry.onClick() }
                            else MenuAside(entry, names)
                        }
                    }
                }
            }
        }
    }
}

/**
 * [MenuChoices] at a [side] of what it stands in, as the family of a tool opened by its key over the bar: the keyboard stays with
 * the window, whose keys the program hears. A press beside it calls [onClose].
 */
@Composable
public fun MenuChoices(
    entries: List<MenuEntry>, lit: Int, onClose: () -> Unit, modifier: Modifier = Modifier, side: Side = Side.Above, along: Along = Along.Middle, gap: Dp = 10.dp, onLit: (Int) -> Unit = {}, least: Dp = 200.dp,
) {
    val away = with(LocalDensity.current) { gap.roundToPx() }
    Layer(remember(side, along, away) { Beside(side, along, away) }, onClose) { MenuChoices(entries, lit, modifier, onLit, least) }
}

/** Scrolls as little as shows [from] to [to], clear of the [fade] at either end. */
private suspend fun ScrollState.reveal(from: Int, to: Int, fade: Int) {
    if (from - fade < value) scrollTo((from - fade).coerceAtLeast(0)) else if (to + fade > value + viewportSize) scrollTo(to + fade - viewportSize)
}

/** [content] that is never asked how wide it is, and says [width]; it is drawn as wide as it is given. */
@Composable
private fun Asked(width: Dp, content: @Composable () -> Unit) = Layout(
    content,
    measurePolicy = object : MeasurePolicy {
        override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
            val wide = if (constraints.hasBoundedWidth) constraints.maxWidth else maxOf(constraints.minWidth, width.roundToPx())
            val placed = measurables.map { it.measure(constraints.copy(minWidth = wide, maxWidth = wide)) }
            return layout(wide, placed.maxOfOrNull { it.height } ?: 0) { for (each in placed) each.place(0, 0) }
        }

        override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = width.roundToPx()
        override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = width.roundToPx()
        override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = 0
        override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = 0
    },
)

/** What a menu lists that is no choice: a line, a heading, a note, a setting, whose name stands in a column [names] wide. */
@Composable
private fun MenuAside(entry: MenuEntry, names: Dp) {
    when (entry) {
        is MenuSetting -> Row(Modifier.fillMaxWidth().height(settingRow()).padding(start = 12.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(entry.text, Modifier.width(names).padding(end = 8.dp), color = Ditto.colors.onSurfaceVariant)
            Box(Modifier.weight(1f).widthIn(min = entry.width), propagateMinConstraints = true) { entry.value() }
        }
        is MenuPart -> Box(Modifier.onSizeChanged { entry.tall = it.height }.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) { if (entry.width == null) entry.content() else Asked(entry.width, entry.content) }
        is MenuHeading -> Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), Arrangement.spacedBy(16.dp)) {
            Text(entry.text, style = Ditto.type.caption.copy(fontWeight = FontWeight.SemiBold), color = Ditto.colors.onSurfaceVariant)
            if (entry.about.isNotEmpty()) Text(entry.about, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
        }
        is MenuNote -> Text(entry.text, Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp), lines = 3)
        MenuLine -> Spacer(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp).height(1.dp).background(Ditto.colors.outlineVariant))
        is MenuItem -> Unit
    }
}

/** The keys of the menu a submenu opened from, which has the keyboard for both: the submenu's own while they are [within] it. */
internal class SubmenuKeys {
    var within by mutableStateOf(false)
    /** While a field in the submenu is typed in, which only a popup that takes the keyboard lets it be. */
    var typed by mutableStateOf(false)
    var take: (KeyEvent) -> Boolean = { false }
    var enter: () -> Unit = {}
}

/** The keys of a list that stands under a field with the caret still in it: all others are the field's. */
internal class FieldKeys {
    var take: (KeyEvent) -> Boolean = { false }

    /** Enter with no row [lit] is the field's too. */
    fun uses(key: Key, lit: Boolean): Boolean = key == Key.DirectionDown || key == Key.DirectionUp || key == Key.Escape || lit && (key == Key.Enter || key == Key.NumPadEnter)
}

private val PADDING = 4.dp

/** Between a row's text and the quieter words after it. */
private val DETAIL = 8.dp

/** A control's height, and 4 between two of them; by touch as high as the rows round it. */
@Composable
private fun settingRow(): Dp = if (Ditto.touch) Ditto.sizes.menuRow else Ditto.sizes.control + 4.dp

private val ROW = RoundedCornerShape(12.dp)

/**
 * What a menu draws, and its keys: Up, Down, Home, End, Enter, first letters, Right into a submenu, Left or Escape out. No
 * row stays lit once the pointer has left, but the one whose submenu is open, and one the keys lit; under a search one does, for Enter.
 */
@Composable
internal fun MenuBody(
    given: List<MenuEntry>,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    least: Dp = 200.dp,
    most: Int = Int.MAX_VALUE,
    lit: Int = -1,
    through: Boolean = false,
    onLeave: () -> Unit = onDone,
    letters: ((List<String>) -> List<Char?>)? = null,
    tag: String? = null,
    opened: List<String> = emptyList(),
    /** What stands over the entries and has the keys, as a search does: it hands on those it has no use for. */
    head: (@Composable (keys: (KeyEvent) -> Boolean) -> Unit)? = null,
    /** Stands under a line below the entries, and stays there as they scroll. */
    foot: (@Composable ColumnScope.() -> Unit)? = null,
    /** Of a submenu: where the menu it opened from finds its keys. */
    handed: SubmenuKeys? = null,
    /** Of a list under a field that keeps the keyboard: where the field finds its keys. */
    field: FieldKeys? = null,
    /** What was searched for: another begins again at the [lit] row. */
    asked: Any? = null,
    /** Whether a tick set or taken leaves the menu open, in it and in its submenus, so that one after another can be tried. */
    ticksStay: Boolean = false,
    /** What else a row does than run, as be carried off. */
    onRow: @Composable (MenuItem) -> Modifier = { Modifier },
) {
    val entries = remember(given) { given.grouped() }
    val latest by rememberUpdatedState(entries)
    val done by rememberUpdatedState(onDone)
    val scope = rememberCoroutineScope()
    var at by remember(if (ticksStay) 0 else entries.size, asked) { mutableIntStateOf(if (lit >= 0) lit else entries.indexOfFirst { it is MenuItem && it.checked && most != Int.MAX_VALUE }) }
    val openedAt = remember { opened.firstOrNull()?.let { name -> entries.indexOfFirst { it is MenuItem && it.text == name } } ?: -1 }
    var open by remember { mutableIntStateOf(openedAt) }
    if (ticksStay) {
        // A tick may bring rows or take them away: what is lit and what is open stay the same rows.
        val before = remember { arrayOf(entries) }
        if (before[0].size != entries.size) {
            fun now(was: Int) = (before[0].getOrNull(was) as? MenuItem)?.let { row -> entries.indexOfFirst { it is MenuItem && it.text == row.text } } ?: -1
            at = now(at)
            open = now(open)
        }
        before[0] = entries
    }
    var keyedAt by remember { mutableIntStateOf(0) }
    // Whether the keys lit a row last, and not the pointer.
    var byKeys by remember { mutableStateOf(false) }
    // Whether the pointer lit a row last, and whether it has left the menu since: no row is lit then, but the keys go on from that one.
    var pointed by remember { mutableStateOf(false) }
    var left by remember { mutableStateOf(false) }
    var setting by remember { mutableStateOf(false) }
    val inner = remember { SubmenuKeys() }
    // The row whose own menu the keys asked for.
    var asks by remember { mutableIntStateOf(-1) }
    val mouse = rememberPointerMoves()
    fun seen() = if (left && at != open) -1 else at
    fun light(to: Int) {
        at = to
        left = false
        (entries.getOrNull(to) as? MenuItem)?.onLit?.invoke()
    }
    fun step(from: Int, by: Int) {
        var to = from
        repeat(entries.size) {
            to = (to + by).mod(entries.size)
            if ((entries[to] as? MenuItem)?.enabled == true) return light(to)
        }
    }
    fun run(item: MenuItem, index: Int) {
        if (!item.enabled) return
        if (item.submenu != null) {
            open = index
        } else {
            if (!ticksStay) onDone()
            item.onClick()
            // What is ticked now was a choice, and leaves the menu open. Anything else was done once, and closes it.
            if (ticksStay && !item.checked) {
                scope.launch {
                    repeat(2) { withFrameNanos {} }
                    if (latest.none { it is MenuItem && it.text == item.text && it.checked }) done()
                }
            }
        }
    }
    // A row's submenu opens as soon as the pointer or the keys are on it, and another's closes. One lit under a search that has just opened was not chosen yet.
    LaunchedEffect(at, left) {
        if (left || at < 0 || at == open || head != null && at == lit && !byKeys && !pointed) return@LaunchedEffect
        val item = entries.getOrNull(at) as? MenuItem
        open = if (item?.submenu != null && item.enabled) at else -1
    }
    fun keyed(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        if (setting && event.key != Key.Escape) return false
        if (inner.within && open >= 0) return inner.take(event)
        val item = entries.getOrNull(seen()) as? MenuItem
        // Once the pointer has left, the first press only lights the row it was on.
        fun move(by: Int) {
            val last = entries.getOrNull(at) as? MenuItem
            if (seen() < 0 && last?.enabled == true) light(at) else step(if (at < 0 && by < 0) 0 else at, by)
        }
        fun enter() {
            open = at
            inner.within = true
            inner.enter()
        }
        when (event.key) {
            Key.DirectionDown -> move(1)
            Key.DirectionUp -> move(-1)
            Key.MoveHome -> if (head == null) step(-1, 1) else return false
            Key.MoveEnd -> if (head == null) step(0, -1) else return false
            Key.Enter, Key.NumPadEnter -> if (item?.submenu != null && item.enabled) enter() else item?.let { run(it, at) }
            Key.Spacebar -> if (head != null) return false else if (item?.submenu != null && item.enabled) enter() else item?.let { run(it, at) }
            Key.DirectionRight -> if (item?.submenu != null && item.enabled) enter() else return false
            // Back out of a submenu. The first menu stays.
            Key.DirectionLeft -> if (head == null && handed != null) onLeave() else return false
            Key.Escape -> onLeave()
            menuKey -> if (item?.menu != null) asks = at else return false
            Key.F10 -> if (event.isShiftPressed && item?.menu != null) asks = at else return false
            else -> {
                val letter = event.utf16CodePoint.takeIf { it > ' '.code && head == null }?.toChar() ?: return false
                if (letters != null) {
                    if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return false
                    val rows = entries.indices.filter { entries[it] is MenuItem }
                    val row = rows.getOrNull(letters(rows.map { (entries[it] as MenuItem).text }).indexOf(letter.uppercaseChar())) ?: return false
                    light(row)
                    UsedLetter.used(letter)
                    val pressed = entries[row] as MenuItem
                    if (pressed.submenu != null && pressed.enabled) enter() else run(pressed, row)
                    return true
                }
                val order = entries.indices.map { (at + 1 + it).mod(entries.size) }
                val next = order.firstOrNull { (entries[it] as? MenuItem)?.let { i -> i.enabled && i.text.startsWith(letter, ignoreCase = true) } == true } ?: return false
                light(next)
            }
        }
        keyedAt++
        byKeys = true
        pointed = false
        return true
    }
    if (handed != null) {
        SideEffect {
            handed.take = { keyed(it) }
            handed.enter = { if (at < 0) step(-1, 1) else left = false }
        }
        LaunchedEffect(handed) { if (handed.within && at < 0) step(-1, 1) }
    }
    if (field != null) SideEffect { field.take = { event -> field.uses(event.key, lit = seen() >= 0) && keyed(event) } }
    val long = most != Int.MAX_VALUE && entries.size > ALL_DRAWN
    val scroll = rememberScrollState()
    // Another list, as after a letter typed, begins at its own lit row.
    val rows = remember(entries.size, asked) { LazyListState((at - most / 2).coerceAtLeast(0)) }
    val density = LocalDensity.current
    val row = Ditto.sizes.menuRow
    val settingRow = settingRow()
    val names = settingNames(entries)
    // What the keys light is brought into view; what the pointer lights is there already.
    LaunchedEffect(keyedAt) {
        if (at < 0) return@LaunchedEffect
        if (long) {
            withFrameNanos { }
            return@LaunchedEffect rows.reveal(at, density)
        }
        val from = with(density) { entries.take(at).fold(0.dp) { sum, entry -> sum + if (entry is MenuItem) row else if (entry is MenuLine) 7.dp else if (entry is MenuSetting) settingRow else if (entry is MenuPart) entry.tall.toDp() else 28.dp }.roundToPx() }
        val end = from + with(density) { row.roundToPx() }
        withFrameNanos { }
        scroll.reveal(from, end, with(density) { FADE.roundToPx() })
    }
    @Composable
    fun Entry(index: Int, entry: MenuEntry) {
        when (entry) {
            is MenuItem -> MenuRow(
                entry, index == seen() || index == open || through && index < seen(), index == open, inner,
                tag?.let { "$it:${entries.take(index).count { row -> row is MenuItem }}" }, letters, opened.drop(1).takeIf { index == openedAt }.orEmpty(),
                mouse,
                onLight = {
                    inner.within = false
                    byKeys = false
                    pointed = true
                    light(index)
                },
                onFold = {
                    inner.within = false
                    open = -1
                },
                onDone, onRow(entry), told = if (byKeys && head != null) index == at else null, ticksStay = ticksStay, asked = asks == index, onAsked = { asks = -1 },
            ) { run(entry, index) }
            is MenuSetting, is MenuPart -> Box(
                Modifier.onFocusChanged {
                    if (setting == it.hasFocus) return@onFocusChanged
                    setting = it.hasFocus
                    handed?.typed = it.hasFocus
                }.pointerInput(index) {
                    awaitPointerEventScope {
                        while (true) if (awaitPointerEvent().type == PointerEventType.Move && at != index) {
                            inner.within = false
                            pointed = true
                            light(index)
                        }
                    }
                },
            ) { MenuAside(entry, names) }
            else -> MenuAside(entry, names)
        }
    }
    FloatingContent {
        Column(
            modifier.floating(Floating.Menu).then(mouse.over).then(if (head == null) Modifier.pointerLeft { if (pointed) left = true } else Modifier).widthIn(min = least).then(if (long) Modifier.width(maxOf(least, widestOf(entries))) else Modifier.width(IntrinsicSize.Max)).padding(PADDING)
                .onKeyEvent { keyed(it) }
                .then(if (head == null) Modifier.focusable() else Modifier),
        ) {
            head?.invoke { keyed(it) }
            val height = if (most == Int.MAX_VALUE) Dp.Unspecified else Ditto.sizes.menuRow * most
            if (long) ScrollHints(rows) {
                // The bar has a lane beside the rows.
                LazyColumn(Modifier.heightIn(max = height).fillMaxWidth().padding(end = if (Ditto.touch) 0.dp else 12.dp), rows) {
                    itemsIndexed(entries, contentType = { _, entry -> entry::class }) { index, entry -> Entry(index, entry) }
                }
            } else ScrollHints(scroll) {
                Column(Modifier.heightIn(max = height).fillMaxWidth().verticalScroll(scroll)) {
                    entries.forEachIndexed { index, entry -> Entry(index, entry) }
                }
            }
            if (foot != null) {
                MenuAside(MenuLine, names)
                Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), content = foot)
            }
        }
    }
}

/** [onLeft] as the mouse leaves; a finger let go leaves nothing. */
@Composable
private fun Modifier.pointerLeft(onLeft: () -> Unit): Modifier {
    val told by rememberUpdatedState(onLeft)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Exit && event.changes.none { it.type == PointerType.Touch }) told()
            }
        }
    }
}

/** [text] with its [parts] bold. */
internal fun marked(text: String, parts: List<IntRange>): AnnotatedString = buildAnnotatedString {
    append(text)
    parts.forEach { addStyle(SpanStyle(fontWeight = FontWeight.Bold), it.first.coerceIn(0, text.length), (it.last + 1).coerceIn(0, text.length)) }
}

/** How many entries a menu that scrolls has all drawn; of more, only those in view are. */
internal const val ALL_DRAWN = 60

/** How wide a menu of many [entries] is, as its rows are not all there to be measured: the longest few tell. */
@Composable
internal fun widestOf(entries: List<MenuEntry>): Dp {
    val measurer = rememberTextMeasurer()
    val (body, small, key) = Triple(Ditto.type.body, Ditto.type.small, Ditto.type.key)
    val density = LocalDensity.current
    val icon = Ditto.sizes.smallIcon
    val lane = if (Ditto.touch) 0.dp else 12.dp
    return remember(entries, body, small, key, density, icon, lane) {
        fun wide(text: String, style: TextStyle, beside: Dp) = if (text.isEmpty()) 0.dp else with(density) { measurer.measure(text, style, maxLines = 1).size.width.toDp() } + beside
        fun keys(text: String): Dp {
            val steps = capsOf(text)
            if (!areKeys(steps)) return wide(text, small, 24.dp)
            // As Keycaps and KeySequence draw them.
            return steps.map { step -> step.map { maxOf(20.dp, wide(it, key, 10.dp)) }.reduce(Dp::plus) + 3.dp * (step.size - 1) }.reduce(Dp::plus) + 8.dp * (steps.size - 1) + 24.dp
        }
        entries.filterIsInstance<MenuItem>().sortedByDescending { it.text.length + it.detail.length + it.keys.length }.take(8).maxOfOrNull {
            wide(it.text, body, if (it.icon != null || it.picture != null) icon + 12.dp else 0.dp) + wide(it.detail, small, DETAIL) + (if (it.checked) icon + 12.dp else 0.dp) + keys(it.keys) + (if (it.submenu != null) 30.dp else 0.dp) + if (it.end != null) icon + 12.dp else 0.dp
        }?.plus(24.dp + PADDING * 2 + lane + 1.dp) ?: 0.dp
    }
}

/** How wide the column of the names of a menu's settings is: a property's, or as wide as the longest of them. */
@Composable
private fun settingNames(entries: List<MenuEntry>): Dp {
    val settings = entries.filterIsInstance<MenuSetting>()
    val column = Ditto.sizes.label
    if (settings.isEmpty()) return column
    val measurer = rememberTextMeasurer()
    val body = Ditto.type.body
    val density = LocalDensity.current
    return remember(settings.map { it.text }, body, density, column) {
        maxOf(column, with(density) { settings.maxOf { measurer.measure(it.text, body, maxLines = 1).size.width }.toDp() } + 9.dp)
    }
}

/** Without lines at the ends or two together, as an entry left out between them would leave. */
private fun List<MenuEntry>.grouped(): List<MenuEntry> = filterIndexed { at, entry ->
    entry !is MenuLine || at > 0 && this[at - 1] !is MenuLine && drop(at + 1).any { it !is MenuLine } && take(at).any { it !is MenuLine }
}

/**
 * A row of a menu, whose submenu has its keys by [inner]; null where the menu never has the keyboard ([MenuChoices]). [told] is
 * whether the keys of a search over the menu lit it, whose tooltip then shows as if pointed at, and no other's; null where none did.
 * Its own menu opens under it once [asked] for by the keys, which [onAsked] then hears.
 */
@Composable
private fun MenuRow(
    item: MenuItem, lit: Boolean, open: Boolean, inner: SubmenuKeys?, tag: String?, letters: ((List<String>) -> List<Char?>)?, opened: List<String>,
    mouse: PointerMoves, onLight: () -> Unit, onFold: () -> Unit, onDone: () -> Unit, modifier: Modifier, told: Boolean? = null, ticksStay: Boolean = false, asked: Boolean = false, onAsked: () -> Unit = {}, onRun: () -> Unit,
) {
    val colors = Ditto.colors
    val ink = if (item.deletes) colors.error else if (item.checked) colors.onPrimaryContainer else colors.onSurface
    val quiet = if (item.checked) ink else colors.onSurfaceVariant
    val about = if (item.enabled || item.why.isEmpty()) item.about else item.why
    item.onShown?.let { shown -> LaunchedEffect(item.text) { shown() } }
    val own = remember { Called() }
    if (asked) {
        val under = with(LocalDensity.current) { IntOffset(12.dp.roundToPx(), Ditto.sizes.menuRow.roundToPx()) }
        SideEffect {
            own.at = under
            onAsked()
        }
    }
    // Lit while its own menu is open, wherever the pointer is.
    val seen = lit || own.at != null
    Tipped(Modifier.fillMaxWidth(), Side.Right, warmed = true, shows = about.isNotEmpty() && told != false, told = told == true, tip = { TooltipBody(about, emptyList()) }) {
        Box {
            CallsOwn(item.menu, own, onDone) { Row(
                modifier.then(if (tag != null) Modifier.testTag(tag) else Modifier).fillMaxWidth().height(Ditto.sizes.menuRow).alpha(if (item.enabled) 1f else OFF)
                    .background(if (item.checked) colors.primaryContainer else Color.Transparent, ROW)
                    // Far fainter than the chosen one, whether the pointer or the keys light it.
                    .background(if (seen && item.enabled) colors.stateHover else Color.Transparent, ROW)
                    // As the mouse moves over it, not as it lies under a menu that has just opened, changed or scrolled.
                    .then(mouse.row(onLight)).slidTo(onLight, onRun)
                    .then(if (item.checked) Modifier.semantics { selected = true } else Modifier)
                    .then(if (inner == null) Modifier.focusProperties { canFocus = false } else Modifier)
                    .then(if (item.enabled) Modifier.wordsPressable(ROW, onClick = onRun) else Modifier)
                    .padding(horizontal = 12.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                item.picture?.invoke()
                if (item.icon != null) Icon(item.icon, null, size = Ditto.sizes.smallIcon, tint = if (item.iconColor != Color.Unspecified) item.iconColor else if (item.deletes) ink else if (seen || item.checked) ink else colors.onSurfaceVariant)
                Row(Modifier.weight(1f), Arrangement.spacedBy(DETAIL), Alignment.CenterVertically) {
                    val face = item.font?.let { Ditto.type.body.copy(fontFamily = it) } ?: Ditto.type.body
                    if (item.matched.isEmpty()) Text(item.text, style = face, color = ink) else Text(marked(item.text, item.matched), style = face, color = ink)
                    if (item.detail.isNotEmpty()) Text(item.detail, Modifier.weight(1f), Ditto.type.small, quiet)
                }
                // Before the keys, so that those stay in line with the other rows'.
                if (item.checked) Icon(DittoIcons.Check, null, size = Ditto.sizes.smallIcon, tint = ink)
                if (item.keys.isNotEmpty()) {
                    val steps = remember(item.keys) { capsOf(item.keys) }
                    if (areKeys(steps)) KeySequence(steps, Modifier.padding(start = 12.dp).clearAndSetSemantics { text = AnnotatedString(keysWritten(item.keys)) })
                    else Text(item.keys, Modifier.padding(start = 12.dp), Ditto.type.small, quiet)
                }
                if (item.submenu != null) Icon(DittoIcons.ArrowRight, null, size = 18.dp, tint = ink)
                item.end?.let { (mark, says) -> Tooltip(says) { Icon(mark, says, size = Ditto.sizes.smallIcon, tint = quiet) } }
                if (item.unsaved) Unsaved(ink)
                item.onClose?.let { IconButton(DittoIcons.Close, Ditto.words.close(item.text), it, size = IconSize.Small, tint = quiet) }
            } }
            if (open && item.submenu != null) {
                val lift = with(LocalDensity.current) { PADDING.roundToPx() }
                DisposableEffect(inner) { onDispose { inner?.typed = false } }
                Layer(remember(lift) { BesideRow(lift) }, onFold, focusable = inner?.typed == true) {
                    MenuBody(item.submenu.invoke(), onDone, onLeave = onFold, letters = letters, opened = opened, handed = inner, ticksStay = ticksStay)
                }
            }
        }
    }
}

/** [content] with the [menu] of what a row of a menu stands for, where it has one. */
@Composable
private fun CallsOwn(menu: (() -> List<MenuEntry>)?, called: Called, onPicked: () -> Unit, content: @Composable () -> Unit) {
    if (menu == null) content() else ContextMenu(menu, Modifier, { true }, {}, called, onPicked, content)
}
