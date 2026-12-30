package com.isycat.compose.ditto

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How a button stands out. A place has one [Main]. */
public enum class ButtonKind {
    /** The one main action: the light pill. */
    Main,
    Plain,
    /** Where a filled button would be noise. */
    Text,
    /** Deletes: red, and at the right end of its row. */
    Delete,
    /** The likely answer of a question over a view ([Prompt]) where that deletes: the pill, filled red. */
    MainDelete,
    /** Cannot be undone at all, or what a dialog asked about deletes ([AnswerRow]): red and outlined. */
    Danger,
    /** Runs or plays: green, in every app. */
    Run,
}

/**
 * Something that happens when pressed, named by its verb and as wide as its [text]. While its work runs ([busy]) it
 * keeps its width and turns the loading mark; pressing it then asks to stop. Where it cannot be pressed, [tip] says why.
 * Where the icon alone wouldn't tell, it takes a [picture] in its place, as a sample of the line it makes, and it shows the
 * [keys] that press it where they are what is worked with.
 */
@Composable
public fun Button(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Plain,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    busy: Boolean = false,
    tip: String = "",
    keys: List<String> = emptyList(),
    picture: (@Composable () -> Unit)? = null,
): Unit = SizedButton(text, onClick, modifier, kind, icon, enabled, busy, tip, large = false, keys, picture)

/** What puts a page of settings back, at its end: its icon begins where the page's column does, and it is [tall] where the page is all there is. */
@Composable
internal fun RestoreButton(onClick: () -> Unit, tall: Boolean, modifier: Modifier = Modifier) {
    val height = if (tall) 48.dp else Ditto.sizes.button
    SizedButton(Ditto.words.resetPage, onClick, modifier.offset(x = -Ditto.sizes.buttonPadding), ButtonKind.Text, DittoIcons.Undo, enabled = true, busy = false, tip = "", large = false, height = height)
}

@Deprecated("Kept for programs built against 1.0.8", level = DeprecationLevel.HIDDEN)
@Composable
public fun Button(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: ButtonKind = ButtonKind.Plain, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false, tip: String = "",
): Unit = SizedButton(text, onClick, modifier, kind, icon, enabled, busy, tip, large = false)

/**
 * A page's main action where there is one way of it: Material 3's standard button, 40 high, which stands at the
 * page's bottom right. With several ways it is a [SplitButton].
 */
@Composable
public fun PageButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false, tip: String = ""): Unit =
    SizedButton(text, onClick, modifier, ButtonKind.Main, icon, enabled, busy, tip, large = true)

@Composable
private fun SizedButton(
    text: String, onClick: () -> Unit, modifier: Modifier, kind: ButtonKind, icon: ImageVector?, enabled: Boolean, busy: Boolean, tip: String, large: Boolean, keys: List<String> = emptyList(),
    picture: (@Composable () -> Unit)? = null, height: Dp = if (large) 40.dp else Ditto.sizes.button,
) {
    val row = LocalButtonRow.current
    if (row != null && picture == null) {
        DisposableEffect(row) {
            row.buttons++
            onDispose { row.buttons-- }
        }
        if (icon != null && row.alone && !kind.filled) return IconAction(icon, text, onClick, modifier, kind, enabled, tip, keys)
    }
    val alone = row?.alone == true && icon != null && picture == null
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val shape = RoundedCornerShape(if (kind.filled) height / 2 else 8.dp)
    if (alone) return Tooltip(if (tip.isEmpty()) text else "$text: $tip", modifier) {
        Box(Modifier.height(height).pressable(shape, enabled, source = source, ground = kind.ground(), onClick = onClick).padding(horizontal = Ditto.sizes.buttonPadding), Alignment.Center) {
            if (busy) LoadingMark(size = Ditto.sizes.smallIcon, color = kind.ink(), atOnce = true) else Icon(icon, text, size = Ditto.sizes.smallIcon, tint = kind.ink())
        }
    }
    Tooltip(tip, modifier) {
        Box(
            Modifier.height(height).pressable(shape, enabled, source = source, ground = kind.ground(), onClick = onClick)
                .insideLine(1.dp, if (kind == ButtonKind.Danger) Ditto.colors.error else Color.Transparent, shape)
                .padding(horizontal = if (large) 16.dp else Ditto.sizes.buttonPadding),
            Alignment.Center,
        ) {
            if (keys.isEmpty() && picture == null) ButtonLabel(text, icon, kind, busy, large, pointed)
            else Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                picture?.invoke()
                ButtonLabel(text, if (picture == null) icon else null, kind, busy, large, pointed)
                if (keys.isNotEmpty() && !Ditto.touch) Keycaps(keys)
            }
        }
    }
}

/**
 * One of a grid of things to make of what is chosen, as what a line is for: its [sample] and [text] at the left, and the
 * letter that does the same, its [key], quietly at the right. [on] is the one it is already.
 */
@Composable
public fun SampleButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, key: String = "", on: Boolean = false, enabled: Boolean = true, tip: String = "", sample: @Composable () -> Unit) {
    val colors = Ditto.colors
    val ink = if (on) colors.onPrimaryContainer else Ditto.ink
    Tooltip(tip, modifier) {
        Row(
            Modifier.fillMaxWidth().height(Ditto.sizes.button).switchable(RoundedCornerShape(8.dp), on, enabled, Role.Button, if (on) colors.primaryContainer else Ditto.raised) { onClick() }.padding(horizontal = 8.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            sample()
            Text(text, Modifier.weight(1f), Ditto.type.body, ink)
            if (key.isNotEmpty() && !Ditto.touch) Text(key, style = Ditto.type.small, color = if (on) ink else Ditto.quietInk)
        }
    }
}

@Composable
internal fun <T> settle(): FiniteAnimationSpec<T> = if (Ditto.motion.reduced) snap() else spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)

@Composable
private fun ButtonKind.ground(): Color = when (this) {
    ButtonKind.Main -> Ditto.colors.primary
    ButtonKind.MainDelete -> Ditto.colors.error
    ButtonKind.Run -> Ditto.colors.success.copy(alpha = 0.18f)
    ButtonKind.Text, ButtonKind.Danger -> Color.Transparent
    ButtonKind.Plain, ButtonKind.Delete -> Ditto.raised
}

@Composable
private fun ButtonKind.ink(): Color = when (this) {
    ButtonKind.Main -> Ditto.colors.onPrimary
    ButtonKind.MainDelete -> if (Ditto.colors.error.luminance() > 0.3f) ON_ERROR else Color.White
    ButtonKind.Run -> Ditto.colors.success
    ButtonKind.Text -> Ditto.colors.primary
    ButtonKind.Delete, ButtonKind.Danger -> Ditto.colors.error
    ButtonKind.Plain -> Ditto.ink
}

@Composable
private fun ButtonLabel(text: String, icon: ImageVector?, kind: ButtonKind, busy: Boolean, large: Boolean, pointed: Boolean = false) {
    // Words with no ground of their own are brighter under the pointer, as icons are.
    val ink = if (pointed && kind == ButtonKind.Text) Ditto.ink else kind.ink()
    var style = if (large) Ditto.type.largeLabel else Ditto.controlLabel
    if (kind.filled || kind == ButtonKind.Run) style = style.copy(fontWeight = FontWeight.SemiBold)
    val picture = if (large) 20.dp else Ditto.sizes.smallIcon
    Row(horizontalArrangement = Arrangement.spacedBy(if (large) 8.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) if (busy) LoadingMark(size = picture, color = ink, atOnce = true) else Icon(icon, null, size = picture, tint = ink)
        Box(contentAlignment = Alignment.Center) {
            Text(text, style = style, color = if (busy && icon == null) Color.Transparent else ink)
            if (busy && icon == null) LoadingMark(size = picture, color = ink, atOnce = true)
        }
    }
}

/**
 * A main action with other ways of the same thing behind its arrow: Material 3's split button. The left half does what
 * it says; the program makes the way last chosen in [ways] the left half's from then on. [large] is a page's main
 * action, at its bottom right; otherwise it is the small one, for panels. Where it cannot be pressed, [why] says so.
 */
@Composable
public fun SplitButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, large: Boolean = false, enabled: Boolean = true, busy: Boolean = false,
    why: String = "", ways: () -> List<MenuEntry>,
) {
    var open by remember { mutableStateOf(false) }
    val height = if (large) 40.dp else Ditto.sizes.button
    val outer = height / 2
    val kind = ButtonKind.Main
    @Composable fun inner(source: MutableInteractionSource): Dp {
        val hovered by source.collectIsHoveredAsState()
        val pressed by source.collectIsPressedAsState()
        return if (!hovered && !pressed) 4.dp else if (large) 12.dp else 8.dp
    }
    Tooltip(if (enabled) "" else why, modifier) { Row(
        Modifier.onKeyEvent {
            val opens = it.type == KeyEventType.KeyDown && it.key == Key.DirectionDown && it.isAltPressed
            if (opens) open = true
            opens
        },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val main = remember { MutableInteractionSource() }
        val near by animateDpAsState(inner(main), settle())
        Box(
            Modifier.height(height).pressable(RoundedCornerShape(outer, near, near, outer), enabled, source = main, ground = kind.ground(), onClick = onClick)
                .padding(start = if (large) 16.dp else 12.dp, end = if (large) 12.dp else 10.dp),
            Alignment.Center,
        ) { ButtonLabel(text, icon, kind, busy, large) }
        val more = remember { MutableInteractionSource() }
        val far by animateDpAsState(if (open) outer else inner(more), settle())
        Box {
            Box(
                Modifier.size(48.dp, height).pressable(RoundedCornerShape(far, outer, outer, far), enabled, source = more, ground = kind.ground()) { open = !open },
                Alignment.Center,
            ) {
                // Closed, the arrow sits a little toward the main half, as the outer corners leave more room at the right.
                Icon(
                    if (open) DittoIcons.KeyboardArrowUp else DittoIcons.KeyboardArrowDown, Ditto.words.moreWays(text),
                    Modifier.offset(x = if (open) 0.dp else (-1).dp), 22.dp, kind.ink(),
                )
            }
            if (open) Menu({ open = false }, along = Along.End, entries = ways)
        }
    } }
}

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun SplitButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, large: Boolean = false, enabled: Boolean = true, busy: Boolean = false, ways: () -> List<MenuEntry>,
): Unit = SplitButton(text, onClick, modifier, icon, large, enabled, busy, "", ways)

/** What can be done to the thing a panel shows, by its [name]. */
@Stable
public class Action(
    public val name: String,
    public val icon: ImageVector,
    public val kind: ButtonKind = ButtonKind.Plain,
    public val enabled: Boolean = true,
    public val keys: List<String> = emptyList(),
    /** Says more in a tooltip, as why it can't be done now. */
    public val tip: String = "",
    /** Goes on its button, as a tag for tests. */
    public val modifier: Modifier = Modifier,
    public val onClick: () -> Unit,
) {
    @Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
    public constructor(name: String, icon: ImageVector, kind: ButtonKind = ButtonKind.Plain, enabled: Boolean = true, keys: List<String> = emptyList(), onClick: () -> Unit) :
        this(name, icon, kind, enabled, keys, "", Modifier, onClick)
}

/**
 * A row of [actions] on one line and never two: where their names do not all fit, every one of them becomes its icon,
 * its name the tooltip. All start at the left; what deletes stands alone at the right end. [icons] stand beside the names
 * too; without them the names are alone while they fit, as those of the answers in an [AnswerRow],
 * for two or more of one weight.
 */
@Composable
public fun ActionRow(actions: List<Action>, modifier: Modifier = Modifier, icons: Boolean = true) {
    // Anew where the names are others, which may fit.
    val row = remember(actions.map { it.name }, icons) { ButtonRow() }
    Layout({
        CompositionLocalProvider(LocalButtonRow provides null) {
            // One or the other, never both: what isn't seen is no stop of Tab's and nothing a screen reader says.
            actions.forEach {
                if (row.icons) IconAction(it.icon, it.name, it.onClick, it.modifier, it.kind, it.enabled, it.tip, it.keys)
                else Button(it.name, it.onClick, it.modifier, kind = it.kind, icon = it.icon.takeIf { icons }, enabled = it.enabled, tip = it.tip)
            }
        }
    }, modifier) { parts, constraints ->
        // Answers of one weight stand as far apart as those in an [AnswerRow].
        val gap = (if (icons) 6.dp else 12.dp).roundToPx()
        val placed = parts.map { it.measure(Constraints(maxHeight = constraints.maxHeight)) }
        val needed = placed.sumOf { it.width } + gap * (placed.size - 1).coerceAtLeast(0)
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else needed
        val turns = row.fits(needed, width)
        val height = placed.maxOfOrNull { it.height } ?: 0
        layout(width, height) {
            var x = 0
            placed.forEachIndexed { at, part ->
                val last = at == placed.lastIndex && at > 0 && actions[at].kind.deletes
                // For the one frame until it has turned nothing shows cut.
                part.placeWithLayer(if (last) width - part.width else x, (height - part.height) / 2) { alpha = if (turns) 0f else 1f }
                x += part.width + gap
            }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.62", level = DeprecationLevel.HIDDEN)
@Composable
public fun ActionRow(actions: List<Action>, modifier: Modifier = Modifier): Unit = ActionRow(actions, modifier, icons = true)

/** An action whose name has no room: its icon, the name its tooltip. */
@Composable
private fun IconAction(icon: ImageVector, name: String, onClick: () -> Unit, modifier: Modifier, kind: ButtonKind, enabled: Boolean, tip: String, keys: List<String>) {
    val tint = if (kind.deletes) Ditto.colors.error else Color.Unspecified
    if (tip.isEmpty()) IconButton(icon, name, onClick, modifier, keys = keys, enabled = enabled, tint = tint)
    // Its name first, as nothing else says that here.
    else RichTooltip(name, tip, modifier, keys) {
        val source = remember { MutableInteractionSource() }
        IconButtonFace(icon, name, IconSize.Normal, on = false, opensMenu = false, tint, source, Modifier.pressable(IconSize.Normal.shape(), enabled, source = source, onClick = onClick))
    }
}

/** A row whose buttons become [icons] together where their words have no room, and how many [buttons] a program put in it beside its [answers]. */
private class ButtonRow {
    var icons by mutableStateOf(false)
        private set
    var buttons = 0

    /** How wide the words were that had no room. */
    private var words = 0

    /** The part of the row whose buttons are its own, and are not counted. */
    val answers: ButtonRow by lazy { ButtonRow(this) }
    private var of: ButtonRow = this

    constructor()
    private constructor(row: ButtonRow) { of = row }

    val alone: Boolean get() = of.icons

    /** Takes that what it has now needs [needed] of [room]; whether it turns from words to icons or back for that. */
    fun fits(needed: Int, room: Int): Boolean {
        val turns = if (icons) words <= room else needed > room
        if (turns) {
            if (!icons) words = needed
            icons = !icons
        }
        return turns
    }
}

private val LocalButtonRow = compositionLocalOf<ButtonRow?> { null }

private val ON_ERROR = Color(0xFF2A0006)

private val ButtonKind.filled get() = this == ButtonKind.Main || this == ButtonKind.MainDelete

private val ButtonKind.deletes get() = this == ButtonKind.Delete || this == ButtonKind.MainDelete || this == ButtonKind.Danger

/**
 * The foot of what ends in an answer: whatever is offered [aside] at the left, then at the right Cancel, any [others] and the main button, never
 * joined. Where their words do not all fit, all of them become icons with the words in tooltips: those of the [others], [cancelIcon], the [icon]
 * of the main one, or a tick, and those of the buttons that stand [aside], which need one for that.
 */
@Composable
public fun AnswerRow(
    main: String, onMain: () -> Unit, modifier: Modifier = Modifier, onCancel: (() -> Unit)? = null, cancel: String = Ditto.words.cancel,
    enabled: Boolean = true, busy: Boolean = false, gap: Dp = if (Ditto.sizes == DittoSizes.Standard) 8.dp else 12.dp, icon: ImageVector? = null,
    /** What it answers yes to deletes something: the main button is outlined in red, and no pill. */
    deletes: Boolean = false,
    /** Why the main button can't be pressed, in its tooltip while it is not [enabled]. */
    why: String = "",
    /** Answers between the way out and the main one, as “Keep anyway”. Their icons show only where words have no room. */
    others: List<Action> = emptyList(),
    cancelIcon: ImageVector = DittoIcons.Close,
    aside: @Composable RowScope.() -> Unit = {},
) {
    val start = LocalDialogStart.current
    val keys = remember(start) { FocusRequester().also { start?.main(it) } }
    val kind = if (deletes) ButtonKind.Danger else ButtonKind.Main
    // Anew where the words are others, which may fit.
    val row = remember(main, cancel, onCancel == null, others.map { it.name }, icon) { ButtonRow() }
    Layout({
        CompositionLocalProvider(LocalButtonRow provides row) {
            Row(Modifier, Arrangement.spacedBy(gap), Alignment.CenterVertically, aside)
            CompositionLocalProvider(LocalButtonRow provides row.answers) {
                if (onCancel != null) Button(cancel, onCancel, icon = cancelIcon.takeIf { row.icons })
                others.forEach { Button(it.name, it.onClick, it.modifier, it.kind, it.icon.takeIf { row.icons }, it.enabled, tip = it.tip) }
                Button(main, onMain, Modifier.focusRequester(keys), kind = kind, icon = icon ?: DittoIcons.Check.takeIf { row.icons }, enabled = enabled, busy = busy, tip = if (enabled) "" else why)
            }
        }
    }, modifier.fillMaxWidth()) { parts, constraints ->
        val between = gap.roundToPx()
        val free = Constraints(maxHeight = constraints.maxHeight)
        val answers = parts.drop(1).map { it.measure(free) }
        val taken = answers.sumOf { it.width } + between * (answers.size - 1)
        // Only buttons there make icons of all; words, as of a box to tick, give way themselves.
        val gives = row.icons || row.buttons == 0
        val beside = parts[0].measure(if (gives && constraints.hasBoundedWidth) free.copy(maxWidth = (constraints.maxWidth - taken - between).coerceAtLeast(0)) else free)
        val needed = taken + if (beside.width > 0 && (!gives || row.icons || !constraints.hasBoundedWidth)) between + beside.width else 0
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else needed
        val turns = row.fits(needed, width)
        val height = maxOf(answers.maxOf { it.height }, beside.height)
        layout(width, height.coerceAtLeast(constraints.minHeight)) {
            // For the one frame until it has turned nothing shows cut.
            fun Placeable.at(x: Int) = placeRelativeWithLayer(x, (height - this.height) / 2) { alpha = if (turns) 0f else 1f }
            beside.at(0)
            var x = width - taken
            answers.forEach {
                it.at(x)
                x += it.width + between
            }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.49", level = DeprecationLevel.HIDDEN)
@Composable
public fun AnswerRow(
    main: String, onMain: () -> Unit, modifier: Modifier = Modifier, onCancel: (() -> Unit)? = null, cancel: String = Ditto.words.cancel, enabled: Boolean = true, busy: Boolean = false,
    gap: Dp = if (Ditto.sizes == DittoSizes.Standard) 8.dp else 12.dp, icon: ImageVector? = null, deletes: Boolean = false, why: String = "", aside: @Composable RowScope.() -> Unit = {},
): Unit = AnswerRow(main, onMain, modifier, onCancel, cancel, enabled, busy, gap, icon, deletes, why, emptyList(), DittoIcons.Close, aside)

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun AnswerRow(
    main: String, onMain: () -> Unit, modifier: Modifier = Modifier, onCancel: (() -> Unit)? = null, cancel: String = Ditto.words.cancel, enabled: Boolean = true, busy: Boolean = false,
    gap: Dp = if (Ditto.sizes == DittoSizes.Standard) 8.dp else 12.dp, icon: ImageVector? = null, deletes: Boolean = false, aside: @Composable RowScope.() -> Unit = {},
): Unit = AnswerRow(main, onMain, modifier, onCancel, cancel, enabled, busy, gap, icon, deletes, "", emptyList(), DittoIcons.Close, aside)
