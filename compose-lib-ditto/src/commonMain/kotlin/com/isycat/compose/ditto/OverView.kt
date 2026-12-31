package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * What a drag has changed so far, signed, large at the top of the view: “+2 mm”, “+35°”. Only during a drag, and never a
 * value that shows elsewhere. It stands 16 under the breadcrumb, in the middle of the free view.
 */
@Composable
public fun HeadsUp(
    change: String,
    modifier: Modifier = Modifier,
    /** What holds for it, hung before it: a lock. */
    icon: ImageVector? = null,
    /** How it changes, in a word or two under it: “large steps”. Never what to do. */
    note: String = "",
) {
    Box(modifier) {
        // The halos lie under all of it, or the note's would dim the feet of the figure.
        Change(change, icon, note, Modifier.clearAndSetSemantics {}, halo = true)
        Change(change, icon, note, Modifier, halo = false)
    }
}

/** How often the halo of a small word or an icon is laid. */
private const val THIN = 5

/** What a [HeadsUp] says, or only the [halo] of it: soft round every letter, and so dense that it reads over a bright picture too, as copper. */
@Composable
private fun Change(change: String, icon: ImageVector?, note: String, modifier: Modifier, halo: Boolean) {
    val figure = Ditto.type.headsUp.copy(fontFeatureSettings = "tnum")
    val small = Ditto.type.caption
    val soft = if (halo) shadow(Color.White, 0.dp, 8.dp) else null
    fun Modifier.halo(times: Int, color: Color) = if (halo) laid(times, color) else this
    val ground = Ditto.colors.surface
    Column(modifier, Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
        Hung(icon, 24.dp, ground.takeIf { halo }) { Text(change, Modifier.halo(2, ground), figure.copy(shadow = soft), Ditto.colors.primary) }
        if (note.isNotEmpty()) Text(note, Modifier.halo(THIN, ground), small.copy(shadow = soft), Ditto.colors.onSurfaceVariant)
    }
}

/**
 * Draws it so many [times] over, so that a soft edge is denser, and all of it in [color]. It is coloured once, at the end: a
 * faint dark colour laid again and again is rounded down each time, and would leave a black cloud.
 */
private fun Modifier.laid(times: Int, color: Color) = drawWithContent {
    val paint = Paint().apply { colorFilter = ColorFilter.tint(color) }
    // As far out as the halo goes.
    val out = 16.dp.toPx()
    drawIntoCanvas { it.saveLayer(Rect(-out, -out, size.width + out, size.height + out), paint) }
    repeat(times) { drawContent() }
    drawIntoCanvas { it.restore() }
}

@Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
@Composable
public fun HeadsUp(change: String, modifier: Modifier = Modifier): Unit = HeadsUp(change, modifier, null, "")

/** One answer to a [Prompt]. One that [deletes] is red. */
public class Answer(
    public val text: String,
    public val deletes: Boolean = false,
    /** Whether Escape gives it, where that is not the first: “No” among “Never”, “No”, “Always” and “Yes”. */
    public val escapes: Boolean,
    public val onClick: () -> Unit,
) {
    public constructor(text: String, deletes: Boolean = false, onClick: () -> Unit) : this(text, deletes, false, onClick)
}

/**
 * A question over the view that does not stop the work: at its top, in the middle, all of it centred. [answers] stand
 * in one row, the likely one last. Enter gives the last and Escape the one that [Answer.escapes], else the first, and going on with other work gives [onLeft]'s.
 * What the program can simply do needs no question, and what cannot be undone needs a dialog.
 *
 * It takes the keyboard as it appears, wherever it comes from, so Enter and Escape answer it at once. Over one view stands one at a
 * time, the first asked first ([Questions]); the next comes as it goes. None shows while they are held ([Questions.held]).
 */
@Composable
public fun Prompt(question: String, answers: List<Answer>, modifier: Modifier = Modifier, about: String = "", icon: ImageVector? = null): Unit =
    Prompt(question, answers, AnnotatedString(about), modifier, icon)

@Suppress("UNUSED_PARAMETER")
@Deprecated("Kept for programs built against 1.0.61", level = DeprecationLevel.HIDDEN)
@Composable
public fun Prompt(question: String, answers: List<Answer>, modifier: Modifier = Modifier, about: String = "", icon: ImageVector? = null, takesKeys: Boolean = true): Unit =
    Prompt(question, answers, AnnotatedString(about), modifier, icon)

/**
 * A [Prompt] whose line [about] it has links, as to the things it speaks of: each a [LinkAnnotation], drawn as a parameter's name is. A press on
 * one answers nothing.
 */
@Composable
public fun Prompt(question: String, answers: List<Answer>, about: AnnotatedString, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val questions = LocalQuestions.current ?: remember { Questions() }
    val here = asksHere(questions) ?: return
    val keys = remember { FocusRequester() }
    // Another question in the place of the last is asked anew. What covers this one, a dialog or another document, is answered first.
    val seen = questions.inSight && !LocalDialogsOver.current.open
    SideEffect {
        here.text = question
        here.answers = answers
        here.seen = seen
    }
    LaunchedEffect(question, seen) { if (seen) keys.requestFocus() }
    // Something else pressed has it, and once that lets go of it, this has it again.
    val free = LocalKeysPlace.current.let { it != null && (it.free || it.stoodIn) } && LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(free) { if (free && seen) keys.requestFocus() }
    Box(
        modifier.floating(Floating.OneOff).onKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
            when (it.key) {
                Key.Enter, Key.NumPadEnter -> here.accept()
                Key.Escape -> here.dismiss()
                else -> return@onKeyEvent false
            }
            true
        }.getsKeysBack().focusRequester(keys).focusTarget(),
    ) {
        FloatingContent {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                Hung(icon) { Text(question, style = Ditto.type.title, color = Ditto.colors.onSurface) }
                if (about.isNotEmpty()) Text(linked(about), style = Ditto.type.body.copy(textAlign = TextAlign.Center), color = Ditto.colors.onSurfaceVariant, lines = 3)
                Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(12.dp)) {
                    answers.forEachIndexed { at, answer ->
                        val main = at == answers.lastIndex && answers.size > 1
                        if (main && answer.deletes) Button(answer.text, answer.onClick, kind = ButtonKind.MainDelete)
                        else Button(answer.text, answer.onClick, kind = if (main || answers.size == 1) ButtonKind.Main else if (answer.deletes) ButtonKind.Delete else ButtonKind.Plain)
                    }
                }
            }
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Deprecated("Kept for programs built against 1.0.61", level = DeprecationLevel.HIDDEN)
@Composable
public fun Prompt(question: String, answers: List<Answer>, about: AnnotatedString, modifier: Modifier = Modifier, icon: ImageVector? = null, takesKeys: Boolean = true): Unit = Prompt(question, answers, about, modifier, icon)

/** [text] with its links underlined in the accent, where they have no style of their own. */
@Composable
internal fun linked(text: AnnotatedString): AnnotatedString {
    if (!text.hasLinkAnnotations(0, text.length)) return text
    val color = Ditto.colors.primary
    return remember(text, color) {
        val style = TextLinkStyles(SpanStyle(color = color, textDecoration = TextDecoration.Underline), hoveredStyle = SpanStyle(background = color.copy(alpha = 0.18f)))
        text.mapAnnotations { range ->
            when (val link = range.item) {
                is LinkAnnotation.Clickable -> if (link.styles != null) range else AnnotatedString.Range(LinkAnnotation.Clickable(link.tag, style, link.linkInteractionListener), range.start, range.end, range.tag)
                is LinkAnnotation.Url -> if (link.styles != null) range else AnnotatedString.Range(LinkAnnotation.Url(link.url, style, link.linkInteractionListener), range.start, range.end, range.tag)
                else -> range
            }
        }
    }
}

/** [text] in the middle of its room, its [icon] hung 8 to the left of it, with as much room kept at the right. */
@Composable
private fun Hung(icon: ImageVector?, size: Dp = 20.dp, halo: Color? = null, text: @Composable () -> Unit) {
    if (icon == null) return text()
    Layout({
        text()
        if (halo != null) IconShadow(icon, size, Modifier.laid(THIN, halo), Color.White, 0.dp, 4.dp) else Icon(icon, null, size = size)
    }) { (words, mark), constraints ->
        val picture = mark.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val side = picture.width + 8.dp.roundToPx()
        val said = words.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = (constraints.maxWidth - side * 2).coerceAtLeast(0)))
        val height = maxOf(said.height, picture.height)
        layout(said.width + side * 2, height) {
            said.place(side, (height - said.height) / 2)
            picture.place(0, (height - picture.height) / 2)
        }
    }
}

/**
 * A second look at the document, floating over the first. Its heading has the [name], at most one grey [remark], then
 * the swap or the expanding, and the cross. Where it can show more than one thing, [tabs] name them in place of the name,
 * the one at [shown] lit, and [onTab] chooses another; whatever else is chosen about the view is in the menu of its
 * [ViewEye]. It is dragged by the heading ([onDrag]) and sized by its corner ([onSize]).
 *
 * A program hands over a [SecondViewPlace] instead, and wires none of that.
 */
@Composable
public fun SecondView(
    name: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    remark: String = "",
    /** Exchanges it with the main view. */
    onSwap: (() -> Unit)? = null,
    /** Makes it the main view, where there is nothing to exchange. */
    onExpand: (() -> Unit)? = null,
    onDrag: (DpOffset) -> Unit = {},
    onSize: (DpOffset) -> Unit = {},
    tabs: List<String> = emptyList(),
    shown: Int = 0,
    onTab: (Int) -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
): Unit = SecondViewFrame(name, onClose, modifier, remark, onSwap, onExpand, Modifier.carried(onDrag), Modifier.stepped(onSize), tabs, shown, onTab, content)

/** What a [SecondView] draws, its [heading] and the grip in its [corner] being what they are given to do. */
@Composable
internal fun SecondViewFrame(
    name: String, onClose: () -> Unit, modifier: Modifier, remark: String, onSwap: (() -> Unit)?, onExpand: (() -> Unit)?, heading: Modifier, corner: Modifier, tabs: List<String>, shown: Int, onTab: (Int) -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val line = Ditto.colors.outline
    Box(modifier.floating(Floating.Panel)) {
        FloatingContent {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().height(if (Ditto.touch) 48.dp else 36.dp).headingLight().then(heading).padding(start = if (tabs.isEmpty()) Ditto.sizes.padding else Ditto.sizes.padding - TAB_SIDE, end = 4.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
                    if (tabs.isEmpty()) {
                        PanelTitle(name)
                        Text(remark, Modifier.weight(1f).padding(start = 6.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant)
                    } else Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        // They scroll where they have no room; what they leave free drags the view.
                        Row(Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()).selectableGroup()) {
                            tabs.forEachIndexed { at, tab -> PanelTabItem(tab, at == shown, { onTab(at) }) }
                        }
                        if (remark.isNotEmpty()) Text(remark, Modifier.padding(start = 4.dp).widthIn(max = 120.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant)
                    }
                    HeadingButtons {
                        if (onSwap != null) IconButton(DittoIcons.SwapHoriz, Ditto.words.swapViews, onSwap)
                        if (onExpand != null) IconButton(DittoIcons.OpenInFull, Ditto.words.expandView, onExpand)
                        IconButton(DittoIcons.Close, Ditto.words.close, onClose)
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp).clip(RoundedCornerShape(8.dp)).background(Ditto.colors.surfaceLowest), content = content)
            }
            Box(Modifier.align(Alignment.BottomEnd).size(14.dp).drawBehind {
                // Two lines across the corner.
                for (long in listOf(9.dp.toPx(), 5.dp.toPx())) drawLine(line, Offset(size.width - 3.dp.toPx() - long, size.height - 3.dp.toPx()), Offset(size.width - 3.dp.toPx(), size.height - 3.dp.toPx() - long), 1.dp.toPx())
            }.then(corner))
        }
    }
}

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun SecondView(
    name: String, onClose: () -> Unit, modifier: Modifier = Modifier, remark: String = "", onSwap: (() -> Unit)? = null, onExpand: (() -> Unit)? = null,
    onDrag: (DpOffset) -> Unit = {}, onSize: (DpOffset) -> Unit = {}, content: @Composable BoxScope.() -> Unit,
): Unit = SecondView(name, onClose, modifier, remark, onSwap, onExpand, onDrag, onSize, emptyList(), content = content)

/** The grip that sizes by its steps, [onSize] hearing each. */
@Composable
private fun Modifier.stepped(onSize: (DpOffset) -> Unit): Modifier {
    var gone by remember { mutableStateOf(DpOffset.Zero) }
    return resizes(Resizes.Falling) { first, by ->
        if (first) gone = DpOffset.Zero
        onSize(by - gone)
        gone = by
    }
}

@Composable
private fun Modifier.carried(onDrag: (DpOffset) -> Unit): Modifier {
    val told by rememberUpdatedState(onDrag)
    return pointerInput(Unit) {
        awaitEachGesture {
            drag(awaitFirstDown().id) {
                val by = it.positionChange()
                it.consume()
                told(DpOffset(by.x.toDp(), by.y.toDp()))
            }
        }
    }
}

/**
 * The bare floating eye at a view's bottom right, which opens its view menu: shading, overlays, the channel shown. No box and no ground, only the
 * icon's own shadow. A choice, and a tick set or taken, shows at once and leaves the menu open, so that one after another can be looked at. What is
 * done once, as resetting the view, closes it. A row that comes or goes with a tick moves none of those above it.
 *
 * In a narrow window it gives way to the action bar at [bar]: it stands above one that lies where it would, and left of one that stands upright there.
 * It has to be aligned to the view's bottom right for that.
 */
@Composable
public fun ViewEye(modifier: Modifier = Modifier, small: Boolean = false, bar: BarPlace? = null, entries: () -> List<MenuEntry>) {
    var open by remember { mutableStateOf(false) }
    Box((if (bar != null) modifier.clearOf(bar) else modifier).opensMenu()) {
        IconButton(DittoIcons.Visibility, Ditto.words.view, { open = !open }, size = if (small) IconSize.Small else IconSize.Tool, tipSide = Side.Left, bare = true)
        if (open) {
            val away = with(LocalDensity.current) { 4.dp.roundToPx() }
            MenuPopup(remember(away) { KeepsTop(Beside(Side.Above, Along.End, away)) }, { open = false }, entries, 200.dp, Int.MAX_VALUE, ticksStay = true) { open = false }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.21", level = DeprecationLevel.HIDDEN)
@Composable
public fun ViewEye(modifier: Modifier = Modifier, small: Boolean = false, entries: () -> List<MenuEntry>): Unit = ViewEye(modifier, small, null, entries)

/**
 * The eye in a panel's heading, for a panel whose list can be shown in more than one way: the last of its `actions`, so that it stands
 * between the plus and the fold arrow. Its menu holds that panel's view settings and nothing else: how the list is grouped or sorted, and
 * which types of row it shows. One that is on or off is a [MenuItem] with a tick, a set of choices is a submenu. A tick and a choice leave the
 * menu open, and the eye is lit while it is. What the view itself shows is in the [ViewEye]'s menu.
 *
 * The program keeps what is chosen, for each panel.
 */
@Composable
public fun PanelEye(modifier: Modifier = Modifier, entries: () -> List<MenuEntry>) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(DittoIcons.Visibility, Ditto.words.view, { open = !open }, on = open, opensMenu = true)
        if (open) {
            val away = with(LocalDensity.current) { 4.dp.roundToPx() }
            MenuPopup(remember(away) { KeepsTop(Beside(Side.Below, Along.End, away)) }, { open = false }, entries, 200.dp, Int.MAX_VALUE, ticksStay = true) { open = false }
        }
    }
}

/** Room under or right of what it is on, as much as keeps that clear of the [bar]. The bottom right corner stays where it is. */
@Composable
private fun Modifier.clearOf(bar: BarPlace): Modifier {
    var corner by remember { mutableStateOf<Offset?>(null) }
    return onGloballyPositioned { corner = it.positionInWindow() + Offset(it.size.width.toFloat(), it.size.height.toFloat()) }.layout { measurable, constraints ->
        val eye = measurable.measure(constraints)
        val apart = 8.dp.toPx()
        val meets = corner?.let { at ->
            bar.covers?.takeIf { it.left - apart < at.x && it.right + apart > at.x - eye.width && it.top - apart < at.y && it.bottom + apart > at.y - eye.height }
        }
        val under = if (meets != null && !bar.upright) (corner!!.y - meets.top + apart).roundToInt() else 0
        val beside = if (meets != null && bar.upright) (corner!!.x - meets.left + apart).roundToInt() else 0
        layout(eye.width + beside, eye.height + under) { eye.place(0, 0) }
    }
}
