package com.isycat.compose.ditto

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** The edge of the window a docked panel fills. */
public enum class Edge { Left, Right, Bottom }

/**
 * A titled place for one thing, floating over the view or filling a side of the window ([docked]). [title] names the
 * thing it shows, never the kind of panel. [actions] are at most two small icon buttons, which still work while it is
 * folded; whatever else its heading can do is in its [menu], on a right press. With [onFold] it folds to its heading
 * by a press anywhere on it, its arrow included.
 *
 * What it holds scrolls under a fade where it is too tall; a list or table that scrolls
 * by itself takes [scrolls] false, and then has the panel's whole width, so that its bar runs along the edge. Give the
 * panel its width: 288, from 220 to 560. In a [PanelArea] it is moved, docked and sized by hand.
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
    content: @Composable ColumnScope.() -> Unit,
) {
    PanelFrame(
        modifier, docked, folded, onFold, Modifier, actions, menu, scrolls,
        heading = {
            if (icon != null) Icon(icon, null, Modifier.padding(end = 6.dp), Ditto.sizes.smallIcon)
            PanelTitle(title, Modifier.weight(1f))
        },
        content = content,
    )
}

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
            actions()
        }
    }
}

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun PanelHeading(title: String, modifier: Modifier = Modifier, icon: ImageVector? = null, menu: () -> List<MenuEntry> = { emptyList() }, actions: @Composable RowScope.() -> Unit = {}): Unit =
    PanelHeading(title, modifier, icon, menu, Ditto.quietInk, actions)

@Composable
internal fun PanelTitle(title: String, modifier: Modifier = Modifier, quiet: Boolean = false) =
    Text(title, modifier, Ditto.type.panelTitle, if (quiet) Ditto.colors.onSurfaceVariant else Ditto.colors.primary)

/** The name in a panel's heading. A slow second press on it begins typing another, where [onRename] hears that, and leaves the panel as it was before the first. */
@Composable
internal fun PanelName(title: String, onRename: ((String) -> Unit)?, modifier: Modifier) {
    if (onRename == null) return PanelTitle(title, modifier)
    var naming by remember { mutableStateOf(false) }
    if (naming) return InlineEdit(title, onRename, { naming = false }, modifier, style = Ditto.type.panelTitle)
    Box(modifier) {
        PanelTitle(title, Modifier.pointerInput(Unit) {
            var last = 0L
            // Only watched, so that the heading still folds the panel and carries it.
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
                    if (still && since in viewConfiguration.doubleTapTimeoutMillis..SECOND_PRESS_MILLIS) naming = true
                }
            }
        })
    }
}

/**
 * A panel's heading, which folds it at one press: the hand, and the theme's step of tone over all of it. No button to the keys
 * or a screen reader, as its arrow is one, and what is typed in it must not press it.
 */
private fun Modifier.folds(onFold: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    // The newest, so that a panel drawn anew between press and release still hears it.
    val fold by rememberUpdatedState(onFold)
    pointerHoverIcon(PointerIcon.Hand).hoverable(source).indication(source, LocalIndication.current).pointerInput(source) {
        detectTapGestures(
            onPress = { at ->
                val press = PressInteraction.Press(at)
                source.tryEmit(press)
                source.tryEmit(if (tryAwaitRelease()) PressInteraction.Release(press) else PressInteraction.Cancel(press))
            },
            onTap = { fold() },
        )
    }
}

/** How long after the first press a second one on a panel's name still belongs to it. */
private const val SECOND_PRESS_MILLIS = 3000L

/** A panel, [headed] being the gestures its heading has beyond folding. */
@Composable
internal fun PanelFrame(
    modifier: Modifier,
    docked: Edge?,
    folded: Boolean,
    onFold: ((Boolean) -> Unit)?,
    headed: Modifier,
    actions: @Composable RowScope.() -> Unit,
    menu: () -> List<MenuEntry>,
    scrolls: Boolean,
    heading: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val line = Ditto.colors.outlineVariant
    val around = remember { PanelAround() }
    val placed = modifier.tellsWhere(around)
    Box(if (docked == null) placed.floating(Floating.Panel) else placed.background(Ditto.colors.glass)) {
        PanelContent(around) {
            Column(Modifier.fillMaxWidth()) {
                ContextMenu(menu) {
                    Row(
                        Modifier.fillMaxWidth().height(if (Ditto.touch) 48.dp else 36.dp)
                            // The taps outside the drag: they keep each press to themselves, and the drag must see it first.
                            .then(if (onFold == null) Modifier else Modifier.folds { onFold(!folded) }).then(headed)
                            .padding(start = Ditto.sizes.padding, end = 4.dp),
                        Arrangement.spacedBy(2.dp), Alignment.CenterVertically,
                    ) {
                        heading()
                        actions()
                        if (onFold != null) IconButton(if (folded) DittoIcons.KeyboardArrowDown else DittoIcons.KeyboardArrowUp, if (folded) Ditto.words.open else Ditto.words.fold, { onFold(!folded) })
                    }
                }
                Unfolding(!folded) {
                    val inside = Modifier.fillMaxWidth()
                    if (scrolls) ScrollColumn(inside) { PanelBody(content) } else Column(inside.clip(if (docked == null) RoundedCornerShape(bottomStart = Floating.Panel.radius, bottomEnd = Floating.Panel.radius) else RectangleShape), content = content)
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
private fun PanelContent(around: PanelAround, content: @Composable () -> Unit) =
    FloatingContent { CompositionLocalProvider(LocalPanelAround provides around, content) }

@Composable
private fun PanelBody(content: @Composable ColumnScope.() -> Unit) =
    PropertyRows(Modifier.fillMaxWidth().padding(start = Ditto.sizes.padding, end = Ditto.sizes.padding, bottom = Ditto.sizes.padding), content = content)

/** [content] while [open], which folds away to nothing: at once with reduced motion. */
@Composable
internal fun Unfolding(open: Boolean, content: @Composable () -> Unit) {
    val time = tween<IntSize>(Ditto.motion.standard)
    AnimatedVisibility(open, enter = expandVertically(time, Alignment.Top), exit = shrinkVertically(time, Alignment.Top)) { content() }
}

/** The surface of a panel with no heading, for the small things that float beside what they are about: a rename box, a card, a legend. */
@Composable
public fun Popover(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.floating(Floating.Panel)) { FloatingContent { Column(Modifier.padding(Ditto.sizes.padding), Arrangement.spacedBy(Ditto.sizes.gap), content = content) } }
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
    content: @Composable ColumnScope.() -> Unit,
): Unit = OneOffPanel(title, onMain, onCancel, Ditto.words.cancel, modifier, main, icon, enabled, busy, aside, content)

/** A [OneOffPanel] whose way out is called [cancel], such as Close where [onMain] mends what the panel found and leaving changes nothing. */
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
    content: @Composable ColumnScope.() -> Unit,
) {
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { keys.requestFocus() }
    val around = remember { PanelAround() }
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
        PanelContent(around) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().height(if (Ditto.touch) 48.dp else 36.dp).padding(horizontal = Ditto.sizes.padding), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    if (icon != null) Icon(icon, null, size = Ditto.sizes.smallIcon)
                    PanelTitle(title, Modifier.weight(1f))
                }
                Column(Modifier.weight(1f, fill = false)) { ScrollColumn(Modifier.fillMaxWidth()) { PropertyRows(Modifier.fillMaxWidth().padding(horizontal = Ditto.sizes.padding), content = content) } }
                AnswerRow(main, onMain, Modifier.padding(start = Ditto.sizes.padding, top = 16.dp, end = Ditto.sizes.padding, bottom = Ditto.sizes.padding), onCancel, cancel, enabled = enabled, busy = busy, aside = aside)
            }
        }
    }
}

/** An arrow that turns over as what it heads folds. */
@Composable
internal fun FoldArrow(open: Boolean, modifier: Modifier = Modifier) {
    val turn by animateFloatAsState(if (open) 0f else -90f, tween(Ditto.motion.standard))
    Icon(DittoIcons.KeyboardArrowDown, null, modifier.rotate(turn), 14.dp, Ditto.colors.onSurfaceVariant)
}
