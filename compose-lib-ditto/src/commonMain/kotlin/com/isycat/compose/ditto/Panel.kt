package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/** The edge of the window a docked panel fills. */
public enum class Edge { Left, Right, Bottom }

/**
 * A titled place for one thing, floating over the view or filling a side of the window ([docked]). [title] names the
 * thing it shows, never the kind of panel. [actions] are at most two icon buttons, all of one size whatever size they
 * ask for, with a [PanelEye] after them where its list can be shown in more than one way. They are there while it is open; whatever
 * else its heading can do is in its [menu], on a right press. With
 * [onFold] it folds to its heading, at once, by a press anywhere on it, which is one button; its arrow only shows whether it is
 * open. A title too long for one line goes on in the next.
 *
 * With nothing in it, it is only its heading, without the arrow or a place kept for it, and shows by itself what comes first. An open one finds that
 * out; a folded one is told by [empty], which a program says wherever its list can be. A panel that says something in place
 * of its list, by an [EmptyState], is not empty.
 *
 * What it holds scrolls under a fade where it is too tall; a list or table that scrolls
 * by itself takes [scrolls] false, and then has the panel's whole width, so that its bar runs along the edge. A shared one
 * keeps the room under its last row itself, where the panel floats, as much as it is given at its sides: give it none there. Give the panel its width: 288, from
 * 220 to 560. In a [PanelArea] it is moved, docked and sized by hand.
 */
@Composable
public fun Panel(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    docked: Edge? = null,
    folded: Boolean = false,
    onFold: ((Boolean) -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    menu: () -> List<MenuEntry> = { emptyList() },
    scrolls: Boolean = true,
    empty: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    PanelFrame(
        title, modifier, docked, folded, onFold, Modifier, actions, menu, scrolls, empty,
        heading = {
            if (icon != null) Icon(icon, null, Modifier.padding(end = 6.dp), Ditto.sizes.smallIcon)
            PanelTitle(title, Modifier.weight(1f), lines = if (folded) 1 else TITLE_LINES)
        },
        content = content,
    )
}

@Deprecated("Kept for programs built against 1.0.14", level = DeprecationLevel.HIDDEN)
@Composable
public fun Panel(
    title: String, modifier: Modifier = Modifier, icon: ImageVector? = null, docked: Edge? = null, folded: Boolean = false, onFold: ((Boolean) -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}, menu: () -> List<MenuEntry> = { emptyList() }, scrolls: Boolean = true, content: @Composable ColumnScope.() -> Unit,
): Unit = Panel(title, modifier, icon, docked, folded, onFold, actions, menu, scrolls, false, content)

/** The heading of a [Panel] alone, for a place whose program lays out what is under it: a pane, a window of a panel's own. */
@Composable
public fun PanelHeading(
    title: String, modifier: Modifier = Modifier, icon: ImageVector? = null, menu: () -> List<MenuEntry> = { emptyList() },
    /** For an icon whose colour says its kind, as in a tree. */
    iconColor: Color = Ditto.quietInk,
    actions: @Composable RowScope.() -> Unit = {},
) {
    ContextMenu(menu, modifier) {
        Row(
            Modifier.fillMaxWidth().height(if (Ditto.touch) 48.dp else 36.dp).padding(start = Ditto.sizes.padding, end = 4.dp),
            Arrangement.spacedBy(2.dp), Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, null, Modifier.padding(end = 6.dp), Ditto.sizes.smallIcon, iconColor)
            PanelTitle(title, Modifier.weight(1f))
            HeadingButtons { actions() }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun PanelHeading(title: String, modifier: Modifier = Modifier, icon: ImageVector? = null, menu: () -> List<MenuEntry> = { emptyList() }, actions: @Composable RowScope.() -> Unit = {}): Unit =
    PanelHeading(title, modifier, icon, menu, Ditto.quietInk, actions)

@Composable
internal fun PanelTitle(title: String, modifier: Modifier = Modifier, quiet: Boolean = false, lines: Int = 1) =
    Text(title, modifier.padding(vertical = if (lines > 1) 4.dp else 0.dp), Ditto.type.panelTitle, if (quiet) Ditto.colors.onSurfaceVariant else Ditto.colors.primary, lines)

/** How many lines the title of an open panel may take: all it needs. */
internal const val TITLE_LINES = Int.MAX_VALUE

/** Whether a panel's name is being typed in its heading. */
@Stable
internal class PanelNaming {
    var on: Boolean by mutableStateOf(false)
}

/**
 * What the program [said] for the menu of a heading that can be renamed, with [words]' Rename first of all, but where the
 * program has one of its own, as a thing's own menu does.
 */
internal fun withRename(said: List<MenuEntry>, words: DittoWords, key: RenameKey, onRename: () -> Unit): List<MenuEntry> =
    if (said.any { it is MenuItem && it.text.trimEnd('…', '.') == words.rename }) said else listOf(MenuItem(words.rename, keys = key.written) { onRename() }) + said

/**
 * The name in a panel's heading, typed anew while [naming] says so, where [onRename] hears that. A slow second press on it
 * begins that too, where a press doesn't fold the panel ([slow]).
 */
@Composable
internal fun PanelName(title: String, onRename: ((String) -> Unit)?, modifier: Modifier, naming: PanelNaming, slow: Boolean, lines: Int) {
    if (onRename != null && naming.on) return InlineEdit(title, onRename, { naming.on = false }, modifier, style = Ditto.type.panelTitle)
    if (onRename == null || !slow) return PanelTitle(title, modifier, lines = lines)
    Box(modifier) {
        PanelTitle(title, Modifier.pointerInput(Unit) {
            var last = 0L
            // Only watched, so that the heading still carries the panel.
            awaitPointerEventScope {
                while (true) {
                    val down = awaitPointerEvent(PointerEventPass.Initial)
                    val press = down.changes.first()
                    if (down.type != PointerEventType.Press || press.type == PointerType.Mouse && !down.buttons.isPrimaryPressed) continue
                    val since = press.uptimeMillis - last
                    var now = press
                    var still = true
                    while (now.pressed) {
                        now = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == press.id } ?: break
                        still = still && (now.position - press.position).getDistance() < viewConfiguration.touchSlop
                    }
                    last = if (still) press.uptimeMillis else 0L
                    if (still && since in viewConfiguration.doubleTapTimeoutMillis..SECOND_PRESS_MILLIS) naming.on = true
                }
            }
        }, lines = lines)
    }
}

/** How strong a floating panel's heading lights at its top edge, and how far down it the light has gone. */
private const val HEADING_LIGHT = 0.05f
private const val LIGHT_REACH = 0.5f

/**
 * The light on a floating panel's heading while the pointer is anywhere on it, its buttons too: from its top edge, gone
 * half way down, and never a band. The panel's own shape rounds its corners. It comes and goes at once.
 */
internal fun Modifier.headingLight(): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val lit by source.collectIsHoveredAsState()
    val color = Ditto.colors.primary
    val light = remember(color) { Brush.verticalGradient(0f to color.copy(alpha = HEADING_LIGHT), LIGHT_REACH to color.copy(alpha = 0f)) }
    hoverable(source).then(if (lit) Modifier.background(light) else Modifier)
}

/**
 * A panel's heading, which folds it at one press, as that is let go: the hand over all of it, and one stop for the keys,
 * with a ring inside its edges. A screen reader is told its [name], and by [says] what a press does. What is typed in it, or pressed on a button
 * of it, doesn't press it.
 */
private fun Modifier.folds(name: String, says: String, onFold: () -> Unit): Modifier = composed {
    // The newest, so that a panel drawn anew between press and release still hears it.
    val fold by rememberUpdatedState(onFold)
    val source = remember { MutableInteractionSource() }
    val keys = remember { HeadingKeys() }
    focusRing(RoundedCornerShape(Floating.Panel.radius - 4.dp), source, (-3).dp).semantics {
        contentDescription = name
        role = Role.Button
        stateDescription = says
        onClick(says) { fold(); true }
    }.onFocusChanged { keys.here(it.isFocused) }.onKeyEvent { event -> keys.hear(event) { fold() } }.focusable(interactionSource = source)
        .pointerHoverIcon(PointerIcon.Hand).pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
            down.consume()
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                // Once it has gone far enough to carry the panel it folds nothing, wherever it is let go.
                if (change.isConsumed || (change.position - down.position).getDistance() >= LIFT.toPx()) break
                if (change.pressed) continue
                change.consume()
                fold()
                break
            }
        }
    }
}

/** Enter and Space on a heading that has the keyboard itself: they press it as they are let go, once however long they are held. */
private class HeadingKeys {
    private var here = false
    private var held: Key? = null

    fun here(now: Boolean) {
        here = now
        held = null
    }

    fun hear(event: KeyEvent, press: () -> Unit): Boolean {
        if (!here || event.key != Key.Enter && event.key != Key.NumPadEnter && event.key != Key.Spacebar) return false
        if (event.type == KeyEventType.KeyDown) held = event.key else if (event.type == KeyEventType.KeyUp && held == event.key) {
            held = null
            press()
        }
        return true
    }
}

/** How long after the first press a second one on a panel's name still belongs to it. */
private const val SECOND_PRESS_MILLIS = 3000L

/** A panel called [name], [headed] being the gestures its heading has beyond folding. */
@Composable
internal fun PanelFrame(
    name: String,
    modifier: Modifier,
    docked: Edge?,
    folded: Boolean,
    onFold: ((Boolean) -> Unit)?,
    headed: Modifier,
    actions: @Composable RowScope.() -> Unit,
    menu: () -> List<MenuEntry>,
    scrolls: Boolean,
    /** The program says that there is nothing in it. */
    empty: Boolean,
    heading: @Composable RowScope.() -> Unit,
    /** Hears whether there is nothing in it, said or found out. */
    onBare: (Boolean) -> Unit = {},
    /** It was dragged to a height of its own. */
    sized: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var nothing by remember { mutableStateOf(false) }
    val bare = empty || !folded && nothing
    LaunchedEffect(bare) { onBare(bare) }
    // So that its first item shows.
    if (empty && folded && onFold != null) LaunchedEffect(Unit) { onFold(false) }
    val line = Ditto.colors.outlineVariant
    val around = remember { PanelAround() }
    val own = remember { PanelInside() }
    val placed = modifier.tellsWhere(around)
    Box(if (docked == null) placed.floating(Floating.Panel) else placed.background(Ditto.colors.glass)) {
        PanelContent(around, sized) {
            Column(Modifier.fillMaxWidth()) {
                ContextMenu(menu) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = if (Ditto.touch) 48.dp else 36.dp)
                            // The taps outside the drag: they keep each press to themselves, and the drag must see it first.
                            .then(if (onFold == null || bare) Modifier else Modifier.folds(name, if (folded) Ditto.words.open else Ditto.words.fold) { onFold(!folded) }).then(headed)
                            .then(if (docked == null) Modifier.headingLight() else Modifier)
                            .padding(start = Ditto.sizes.padding, end = 4.dp),
                        Arrangement.spacedBy(2.dp), Alignment.CenterVertically,
                    ) {
                        heading()
                        HeadingButtons {
                            if (!folded || bare) Row(Modifier, Arrangement.spacedBy(2.dp), Alignment.CenterVertically, actions)
                            // Without it the last button stands at the edge: a heading never keeps an empty place for it.
                            if (onFold != null && !bare) Box(Modifier.size(IconSize.Normal.box()), Alignment.Center) {
                                Icon(if (folded) DittoIcons.KeyboardArrowDown else DittoIcons.KeyboardArrowUp, null, size = IconSize.Normal.icon(), tint = Ditto.quietInk)
                            }
                        }
                    }
                }
                Unfolding(!folded && !empty) {
                    val inside = Modifier.fillMaxWidth()
                    if (scrolls) ScrollColumn(inside) { PanelBody({ nothing = it }, content) } else CompositionLocalProvider(LocalPanelInside provides own.takeIf { docked == null }) {
                        Column(inside.layout { rows, room ->
                            own.width = room.maxWidth
                            rows.measure(room).run { layout(width, height) { place(0, 0) } }
                        }.onSizeChanged { nothing = it.height == 0 }.clip(if (docked == null) RoundedCornerShape(bottomStart = Floating.Panel.radius, bottomEnd = Floating.Panel.radius) else RectangleShape), content = content)
                    }
                }
            }
            // The one line a docked panel has, on the edge that faces the work.
            if (docked != null) Box(Modifier.matchParentSize()) {
                Box(
                    when (docked) {
                        Edge.Left -> Modifier.align(Alignment.CenterEnd).width(1.dp).fillMaxHeight()
                        Edge.Right -> Modifier.align(Alignment.CenterStart).width(1.dp).fillMaxHeight()
                        Edge.Bottom -> Modifier.align(Alignment.TopCenter).height(1.dp).fillMaxWidth()
                    }.background(line),
                )
            }
        }
    }
}

/** What floats in a panel that stands where [around] says. */
@Composable
private fun PanelContent(around: PanelAround, sized: Boolean = false, content: @Composable () -> Unit) =
    LocalPanelsUnfolded.current.let { unfolded -> FloatingContent { CompositionLocalProvider(LocalPanelAround provides around, LocalPanelSized provides sized, LocalUnfolded provides unfolded, LocalPanelsUnfolded provides null, content = content) } }

@Composable
private fun PanelBody(onEmpty: (Boolean) -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val foot = Ditto.sizes.padding
    PropertyRows(
        Modifier.fillMaxWidth().onSizeChanged { onEmpty(it.height == 0) }.layout { rows, room ->
            // Nothing has no foot either, or an empty strip would hang under the heading.
            val under = foot.roundToPx()
            val placed = rows.measure(room.offset(vertical = -under))
            layout(placed.width, if (placed.height == 0) 0 else room.constrainHeight(placed.height + under)) { placed.place(0, 0) }
        }.padding(horizontal = foot),
        content = content,
    )
}

/** [content] while [open]. It is there and gone at once, and the hints around it hear of it ([Unfolded]). */
@Composable
internal fun Unfolding(open: Boolean, content: @Composable () -> Unit) {
    val around = LocalUnfolded.current
    // As it is composed, so that the layout of this very frame knows.
    remember(open) { around?.mark() }
    if (open) content()
}

/** The surface of a panel with no heading, for the small things that float beside what they are about: a rename box, a card, a legend. */
@Composable
public fun Popover(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.floating(Floating.Panel)) { FloatingContent { Column(Modifier.padding(Ditto.sizes.padding), Arrangement.spacedBy(Ditto.sizes.gap), content = content) } }
}

/**
 * A [Popover] that what it stands in opens, at its [side], as a list of problems under the button that counts them: put it in
 * there while it is open. It has the keyboard, scrolls where the window is too low for it, and Escape or a press beside it closes it.
 *
 * With [clearOfPanel] it opens beside the whole panel its opener is in, so that the panel's other values stay in sight.
 */
@Composable
public fun Popover(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    side: Side = Side.Below,
    along: Along = Along.Start,
    gap: Dp = 4.dp,
    clearOfPanel: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val away = with(LocalDensity.current) { gap.roundToPx() }
    val around = LocalPanelAround.current.takeIf { clearOfPanel }
    val keys = remember { FocusRequester() }
    Layer(remember(side, along, away, around) { Beside(side, along, away, clear = around) }, onClose, focusable = true) {
        LaunchedEffect(Unit) { keys.requestFocus() }
        // What is in it hears Escape first: a field in it takes back what was typed.
        Box(
            modifier.onKeyEvent {
                if (it.key != Key.Escape || it.type != KeyEventType.KeyDown) return@onKeyEvent false
                onClose()
                true
            }.focusRequester(keys).focusTarget().floating(Floating.Panel),
        ) { FloatingContent { ScrollColumn { Column(Modifier.padding(Ditto.sizes.padding), Arrangement.spacedBy(Ditto.sizes.gap), content = content) } } }
    }
}

/**
 * The panel of something done once: its settings, then Cancel and the button that does it, in the coloured outline. It
 * stands on top of the right-hand column ([PanelArea]). Enter does it and Escape cancels, which leaves no trace of it.
 * [aside] is what else can be done to an item it edits, such as Delete, at the foot's left.
 *
 * [onCancel] is null where there is nothing to take back: then [main] alone closes it. A mode that stays on, such as
 * sculpting, is a [Panel].
 */
@Composable
public fun OneOffPanel(
    title: String,
    onMain: () -> Unit,
    onCancel: (() -> Unit)?,
    modifier: Modifier = Modifier,
    main: String = Ditto.words.apply,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    busy: Boolean = false,
    aside: @Composable RowScope.() -> Unit = {},
    /** Whether it has the keyboard as it appears. Without, that stays where it was, as with a view whose letters pick tools, and Enter and Escape are the program's until the panel is pressed. */
    takesKeys: Boolean = true,
    /** Why [main] can't be pressed, in its tooltip while it is not [enabled]. */
    why: String = "",
    content: @Composable ColumnScope.() -> Unit,
): Unit = OneOffPanel(title, onMain, onCancel, Ditto.words.cancel, modifier, main, icon, enabled, busy, aside, takesKeys, why, emptyList(), DittoIcons.Close, null, content)

/**
 * A [OneOffPanel] whose way out is called [cancel], such as Close where [onMain] mends what the panel found and leaving changes nothing. With
 * more than two answers the [others] stand between that and [main], as in Undo, Keep anyway and Trace again.
 */
@Composable
public fun OneOffPanel(
    title: String,
    onMain: () -> Unit,
    onCancel: (() -> Unit)?,
    cancel: String,
    modifier: Modifier = Modifier,
    main: String = Ditto.words.apply,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    busy: Boolean = false,
    aside: @Composable RowScope.() -> Unit = {},
    /** Whether it has the keyboard as it appears. Without, that stays where it was, as with a view whose letters pick tools, and Enter and Escape are the program's until the panel is pressed. */
    takesKeys: Boolean = true,
    /** Why [main] can't be pressed, in its tooltip while it is not [enabled]. */
    why: String = "",
    others: List<Action> = emptyList(),
    /** What stand for [cancel] and [main] where the words of all the answers have no room; [mainIcon] shows beside its word too. */
    cancelIcon: ImageVector = DittoIcons.Close,
    mainIcon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (takesKeys) keys.requestFocus() }
    val around = remember { PanelAround() }
    val focus = LocalFocusManager.current
    val back = remember(focus) { KeysBack(focus) { keys.requestFocus() } }
    Box(
        modifier.tellsWhere(around).floating(Floating.OneOff).onKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
            when (it.key) {
                Key.Enter, Key.NumPadEnter -> enabled.also { can -> if (can) onMain() }
                Key.Escape -> true.also { (onCancel ?: onMain)() }
                else -> false
            }
        }.focusRequester(keys).focusProperties { canFocus = true }.focusTarget(),
    ) {
        CompositionLocalProvider(LocalKeysBack provides back) { PanelContent(around) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().height(if (Ditto.touch) 48.dp else 36.dp).headingLight().padding(horizontal = Ditto.sizes.padding), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    if (icon != null) Icon(icon, null, size = Ditto.sizes.smallIcon)
                    PanelTitle(title, Modifier.weight(1f))
                }
                Column(Modifier.weight(1f, fill = false)) { ScrollColumn(Modifier.fillMaxWidth()) { PropertyRows(Modifier.fillMaxWidth().padding(horizontal = Ditto.sizes.padding), content = content) } }
                AnswerRow(main, onMain, Modifier.padding(start = Ditto.sizes.padding, top = 16.dp, end = Ditto.sizes.padding, bottom = Ditto.sizes.padding), onCancel, cancel, enabled = enabled, busy = busy, icon = mainIcon, why = why, others = others, cancelIcon = cancelIcon, aside = aside)
            }
        } }
    }
}

@Deprecated("Kept for programs built against 1.0.49", level = DeprecationLevel.HIDDEN)
@Composable
public fun OneOffPanel(
    title: String, onMain: () -> Unit, onCancel: (() -> Unit)?, cancel: String, modifier: Modifier = Modifier, main: String = Ditto.words.apply, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false,
    aside: @Composable RowScope.() -> Unit = {}, takesKeys: Boolean = true, why: String = "", content: @Composable ColumnScope.() -> Unit,
): Unit = OneOffPanel(title, onMain, onCancel, cancel, modifier, main, icon, enabled, busy, aside, takesKeys, why, emptyList(), DittoIcons.Close, null, content)

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun OneOffPanel(
    title: String, onMain: () -> Unit, onCancel: (() -> Unit)?, modifier: Modifier = Modifier, main: String = Ditto.words.apply, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false,
    aside: @Composable RowScope.() -> Unit = {}, takesKeys: Boolean = true, content: @Composable ColumnScope.() -> Unit,
): Unit = OneOffPanel(title, onMain, onCancel, Ditto.words.cancel, modifier, main, icon, enabled, busy, aside, takesKeys, "", emptyList(), DittoIcons.Close, null, content)

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun OneOffPanel(
    title: String, onMain: () -> Unit, onCancel: (() -> Unit)?, cancel: String, modifier: Modifier = Modifier, main: String = Ditto.words.apply, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false,
    aside: @Composable RowScope.() -> Unit = {}, takesKeys: Boolean = true, content: @Composable ColumnScope.() -> Unit,
): Unit = OneOffPanel(title, onMain, onCancel, cancel, modifier, main, icon, enabled, busy, aside, takesKeys, "", emptyList(), DittoIcons.Close, null, content)

@Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
@Composable
public fun OneOffPanel(
    title: String, onMain: () -> Unit, onCancel: (() -> Unit)?, modifier: Modifier = Modifier, main: String = Ditto.words.apply, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false,
    aside: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit,
): Unit = OneOffPanel(title, onMain, onCancel, Ditto.words.cancel, modifier, main, icon, enabled, busy, aside, true, "", emptyList(), DittoIcons.Close, null, content)

@Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
@Composable
public fun OneOffPanel(
    title: String, onMain: () -> Unit, onCancel: (() -> Unit)?, cancel: String, modifier: Modifier = Modifier, main: String = Ditto.words.apply, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false,
    aside: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit,
): Unit = OneOffPanel(title, onMain, onCancel, cancel, modifier, main, icon, enabled, busy, aside, true, "", emptyList(), DittoIcons.Close, null, content)

/** An arrow that turns over as what it heads folds. */
@Composable
internal fun FoldArrow(open: Boolean, modifier: Modifier = Modifier) {
    Icon(DittoIcons.KeyboardArrowDown, null, modifier.rotate(if (open) 0f else -90f), 14.dp, Ditto.colors.onSurfaceVariant)
}
