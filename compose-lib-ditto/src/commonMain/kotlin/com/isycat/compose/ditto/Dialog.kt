package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** How wide a [Dialog] is. */
public object DialogWidth {
    public val Question: Dp = 440.dp
    public val Form: Dp = 600.dp
}

/**
 * A question that must be answered before going on: its [title] asks it by the thing's name, [about] says what depends
 * on it, and [main] and [cancel] are named after what comes of them. Enter runs the first and Escape the second.
 * Another way out stands [aside] at the left and is never the default. Show it in a
 * [DialogLayer], one at a time. Try a [Prompt], a panel or undo first.
 */
@Composable
public fun Dialog(
    title: String,
    main: String,
    onMain: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    about: String = "",
    width: Dp = DialogWidth.Question,
    cancel: String = Ditto.words.cancel,
    /** The main button deletes something. */
    deletes: Boolean = false,
    enabled: Boolean = true,
    busy: Boolean = false,
    aside: @Composable RowScope.() -> Unit = {},
    /** Why the main button can't be pressed, in its tooltip while it is not [enabled]. */
    why: String = "",
    /** Whether a press beside it cancels: one that only asks does, and where something can be typed or set in it, the program says so while nothing is. */
    outside: Boolean? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    DialogFrame(
        title, onCancel, modifier.width(width), closes = true, outside = !busy && (outside ?: (content == null)), onEnter = { if (enabled && !busy) onMain() },
        foot = { AnswerRow(main, onMain, onCancel = onCancel, cancel = cancel, enabled = enabled, busy = busy, gap = 8.dp, deletes = deletes, why = why, aside = aside) },
    ) {
        // Leaves room for the focus ring of what stands at its edge.
        Column(Modifier.weight(1f, fill = false)) {
            ScrollColumn(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 4.dp), Arrangement.spacedBy(8.dp)) {
                    if (about.isNotEmpty()) NamingText(about, color = Ditto.colors.onSurfaceVariant, lines = 8)
                    if (content != null) content()
                }
            }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun Dialog(
    title: String, main: String, onMain: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier, about: String = "", width: Dp = DialogWidth.Question, cancel: String = Ditto.words.cancel, deletes: Boolean = false,
    enabled: Boolean = true, busy: Boolean = false, aside: @Composable RowScope.() -> Unit = {}, content: (@Composable ColumnScope.() -> Unit)? = null,
): Unit = Dialog(title, main, onMain, onCancel, modifier, about, width, cancel, deletes, enabled, busy, aside, "", null, content)

@Deprecated("Kept for programs built against 1.0.17", level = DeprecationLevel.HIDDEN)
@Composable
public fun Dialog(
    title: String, main: String, onMain: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier, about: String = "", width: Dp = DialogWidth.Question, cancel: String = Ditto.words.cancel, deletes: Boolean = false,
    enabled: Boolean = true, busy: Boolean = false, aside: @Composable RowScope.() -> Unit = {}, why: String = "", content: (@Composable ColumnScope.() -> Unit)? = null,
): Unit = Dialog(title, main, onMain, onCancel, modifier, about, width, cancel, deletes, enabled, busy, aside, why, null, content)

/**
 * What every dialog is: its ground, heading and [foot], over a shaded window. It is dragged by its heading, keeps the
 * focus inside, and by touch it is a sheet from the bottom. Escape gives [onClose], and Enter [onEnter] where what has the keys
 * doesn't use it. [closes] puts a cross in the heading.
 *
 * What it holds has the standard size, 40: its own fields, choices, chips and buttons, a field with a name before it standing in a
 * [DialogRow]. Settings in a [PropertyRow] are compact, 32, and so are notices and all that opens over it.
 */
@Composable
public fun DialogFrame(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    under: String = "",
    closes: Boolean = false,
    onEnter: () -> Unit = {},
    heading: @Composable RowScope.() -> Unit = {},
    /** Stands before the title, as the mark of what failed. */
    mark: (@Composable () -> Unit)? = null,
    foot: (@Composable () -> Unit)? = null,
    /** Whether a press beside it closes it too: for one in which nothing can be lost by that. */
    outside: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    DialogShell(onClose, modifier, outside = outside, onEnter = onEnter, begins = true) { head ->
        // With no title, what it holds begins at its top, under the cross.
        if (title.isEmpty()) Box {
            Column(content = content)
            if (closes) Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) { IconButton(DittoIcons.Close, Ditto.words.close, onClose) }
        } else Column {
            DialogHead(title, onClose, head, under, closes, heading, mark)
            content()
            if (foot != null) Box(Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)) { foot() }
        }
    }
}

/** A [DialogFrame] that a press beside it leaves open. */
@Composable
public fun DialogFrame(
    title: String, onClose: () -> Unit, modifier: Modifier = Modifier, under: String = "", closes: Boolean = false, onEnter: () -> Unit = {}, heading: @Composable RowScope.() -> Unit = {}, mark: (@Composable () -> Unit)? = null,
    foot: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
): Unit = DialogFrame(title, onClose, modifier, under, closes, onEnter, heading, mark, foot, false, content)

/**
 * A dialog with a [list] at its left, as Open, Save and Export are: places, or what to export. Head and foot, the list and
 * the work at its right ([content]) each have a ground of their own, from the lightest to the darkest, edge to edge. [tools]
 * stand under the title, on its ground. The list is [listWidth] wide, and pads itself, as the work does. [answers] stand in the
 * foot, mostly an [AnswerRow], and [above] them what else belongs there, as a file's name.
 *
 * Its size comes from [modifier]; the rest is as in a [DialogFrame].
 */
@Composable
public fun ListDialogFrame(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    listWidth: Dp = 204.dp,
    onEnter: () -> Unit = {},
    heading: @Composable RowScope.() -> Unit = {},
    tools: (@Composable () -> Unit)? = null,
    above: (@Composable ColumnScope.() -> Unit)? = null,
    answers: @Composable () -> Unit,
    list: @Composable () -> Unit,
    content: @Composable () -> Unit,
): Unit = ListDialog(title, onClose, modifier, listWidth, onEnter, heading, tools, above, answers, 16.dp, { it() }, list, content)

/** [ListDialogFrame] with something [around] its list and its work together, as what takes files dropped on them, and its answers [apart] from what is above them. */
@Composable
internal fun ListDialog(
    title: String, onClose: () -> Unit, modifier: Modifier, listWidth: Dp, onEnter: () -> Unit, heading: @Composable RowScope.() -> Unit, tools: (@Composable () -> Unit)?,
    above: (@Composable ColumnScope.() -> Unit)?, answers: @Composable () -> Unit, apart: Dp, around: @Composable (@Composable () -> Unit) -> Unit, list: @Composable () -> Unit, content: @Composable () -> Unit,
) {
    val colors = Ditto.colors
    val share = if (colors.dialog.alpha == 1f || !LocalBlurDialogs.current && colors.glass.alpha == 1f) 1f else REGION
    fun Modifier.ground(color: Color) = background(color.copy(alpha = share))
    val line = colors.outlineVariant.copy(alpha = 0.76f)
    DialogShell(onClose, modifier, bare = true, onEnter = onEnter) { head ->
        Column {
            Column(Modifier.ground(colors.surfaceHigh)) {
                CompositionLocalProvider(LocalLifted provides true) {
                    DialogHead(title, onClose, head, "", closes = true, heading, null)
                    tools?.invoke()
                }
            }
            Box(Modifier.weight(1f), propagateMinConstraints = true) {
                around {
                    Row(Modifier.fillMaxSize().drawWithContent {
                        drawContent()
                        // Hardly there above and below, where the grounds differ enough by themselves.
                        for (y in listOf(0f, size.height - 1.dp.toPx())) drawRect(line.copy(alpha = 0.08f), Offset(0f, y), Size(size.width, 1.dp.toPx()))
                    }) {
                        Box(Modifier.width(listWidth).fillMaxHeight().ground(colors.surfaceContainer).drawWithContent {
                            drawContent()
                            val wide = 1.dp.toPx()
                            drawRect(line, Offset(if (layoutDirection == LayoutDirection.Ltr) size.width - wide else 0f, 0f), Size(wide, size.height))
                        }) { list() }
                        Box(Modifier.weight(1f).fillMaxHeight().ground(colors.surface)) { content() }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().ground(colors.surfaceHigh)) {
                CompositionLocalProvider(LocalLifted provides true) {
                    if (above != null) Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = 16.dp), Arrangement.spacedBy(14.dp), content = above)
                    Box(Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = if (above == null) 22.dp else apart, bottom = 20.dp)) { answers() }
                }
            }
        }
    }
}

/** How solid each ground of a dialog with a list is. */
private const val REGION = 0.88f

/** Where the keyboard begins in a dialog: at its first field, or with none at its main button. Each says so as it is first composed. */
internal class DialogStart(private val begins: Boolean) {
    private var field: FocusRequester? = null
    private var main: FocusRequester? = null

    private var fields = 0

    fun field(asked: FocusRequester) {
        if (field == null) field = asked
        fields++
    }

    /** Whether nothing else is typed in a short dialog, so that Enter there ends the dialog too, as in one for a name. */
    fun endsBy(asked: FocusRequester): Boolean = begins && fields == 1 && field === asked

    /** Whether the dialog opened in it: with nothing typed there, Escape is the dialog's at once. */
    fun opensIn(asked: FocusRequester): Boolean = begins && field === asked

    fun main(asked: FocusRequester) {
        main = asked
    }

    /** Never by touch at a field, which would bring the keys up over the sheet. */
    fun begin(touch: Boolean) {
        (if (field != null) field.takeUnless { touch } else main)?.requestFocus()
    }
}

internal val LocalDialogStart = staticCompositionLocalOf<DialogStart?> { null }

/** Runs the main button of the dialog this stands in, for a part whose rows would take Enter as a press of their own. */
internal val LocalDialogEnter = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Where every dialog stands, how it opens, moves and keeps the keys. [content] is given what makes a part of it the one it is dragged by. */
@Composable
private fun DialogShell(onClose: () -> Unit, modifier: Modifier, bare: Boolean = false, outside: Boolean = false, onEnter: () -> Unit, begins: Boolean = false, content: @Composable (head: Modifier) -> Unit) {
    val touch = Ditto.touch
    val keys = remember { FocusRequester() }
    val close by rememberUpdatedState(if (outside) onClose else null)
    val start = remember { DialogStart(begins) }
    LocalDialogsOver.current.Counts()
    val place = LocalKeysPlace.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    // After all that is in it, for the time of going round backwards.
    val last = remember { FocusRequester() }
    val round = remember { booleanArrayOf(false) }
    fun toLast() {
        round[0] = true
        last.requestFocus()
        scope.launch {
            focus.moveFocus(FocusDirection.Previous)
            round[0] = false
        }
    }
    // Shift Tab from the first thing in it comes to the dialog itself, which is no stop.
    val back = remember { booleanArrayOf(false) }
    val enters by rememberUpdatedState(onEnter)
    // What was typed has to have arrived in the program: it is composed after the first frame begins.
    val enter: () -> Unit = remember {
        {
            scope.launch {
                repeat(2) { withFrameNanos {} }
                enters()
            }
        }
    }
    // Asked before the keyboard comes here.
    val had = remember { place?.at }
    DisposableEffect(place) { onDispose { place?.back = had } }
    LaunchedEffect(Unit) {
        keys.requestFocus()
        if (begins) start.begin(touch)
    }
    var by by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var room by remember { mutableStateOf(IntSize.Zero) }
    Box(
        Modifier.fillMaxSize().onSizeChanged { room = it }.shade(Ditto.colors.scrim).pointerInput(touch) {
            detectTapGestures { at ->
                val stands = Offset((room.width - size.width) / 2f, if (touch) (room.height - size.height).toFloat() else (room.height - size.height) / 2f) + by
                if (!Rect(stands, size.toSize()).contains(at)) close?.invoke()
            }
        }
            .padding(if (touch) 0.dp else 16.dp),
        if (touch) Alignment.BottomCenter else Alignment.Center,
    ) {
        CompositionLocalProvider(LocalShade provides Ditto.colors.scrim, LocalDialogStart provides start, LocalDialogEnter provides enter, LocalRings provides null, LocalOpeners provides remember { Openers() }, LocalDialogsOver provides remember { DialogsOver() }, LocalQuestions provides null) {
            Box(
                Modifier.offset { IntOffset(by.x.roundToInt(), by.y.roundToInt()) }.onSizeChanged { size = it }.onKeyEvent {
                    if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (it.key) {
                        Key.Enter, Key.NumPadEnter -> enter()
                        Key.Escape -> onClose()
                        else -> return@onKeyEvent false
                    }
                    true
                }.focusProperties {
                    // Tab goes round in it, and a field that lets go of the keyboard leaves it to the dialog.
                    onExit = {
                        when (requestedFocusDirection) {
                            FocusDirection.Exit -> keys.requestFocus()
                            FocusDirection.Next -> {
                                keys.requestFocus()
                                scope.launch { focus.moveFocus(FocusDirection.Next) }
                            }
                            FocusDirection.Previous -> toLast()
                            else -> cancelFocusChange()
                        }
                    }
                }.keepsKeyboard { keys.requestFocus() }.onPreviewKeyEvent {
                    if (it.type == KeyEventType.KeyDown) back[0] = it.key == Key.Tab && it.isShiftPressed
                    false
                }.focusGroup().focusRequester(keys).onFocusChanged {
                    if (it.isFocused && back[0]) {
                        back[0] = false
                        scope.launch {
                            // Not while it is still on its way here.
                            withFrameNanos {}
                            toLast()
                        }
                    }
                }.focusTarget()
                    .floating(Floating.Dialog, if (touch) RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp) else RoundedCornerShape(18.dp), bare)
                    .then(if (touch) Modifier.fillMaxWidth() else modifier.widthIn(max = 1400.dp)),
            ) {
                val head = if (touch) Modifier else Modifier.pointerInput(Unit) {
                    detectDragGestures { change, moved ->
                        change.consume()
                        // Its heading stays where it can be taken hold of again.
                        val far = Offset((room.width - size.width) / 2f, (room.height - size.height) / 2f)
                        by = Offset((by.x + moved.x).coerceIn(-far.x.coerceAtLeast(0f), far.x.coerceAtLeast(0f)), (by.y + moved.y).coerceIn(-far.y.coerceAtLeast(0f), far.y.coerceAtLeast(0f)))
                    }
                }
                DialogContent { DittoSized(DittoSizes.Standard) { content(head) } }
                Spacer(Modifier.focusRequester(last).focusProperties { canFocus = round[0] }.focusTarget())
            }
        }
    }
}

/**
 * Has [take] take the keyboard where nothing in this has it any longer, as once a button that had it is gone or turned off: no key
 * would arrive at all. While the window itself is not in use it waits.
 */
@Composable
internal fun Modifier.keepsKeyboard(take: () -> Unit): Modifier {
    val takes by rememberUpdatedState(take)
    var has by remember { mutableStateOf(false) }
    val used = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(has, used) {
        if (has || !used) return@LaunchedEffect
        // What comes next may take it by itself, and a window in use again gives it back.
        withFrameNanos {}
        if (!has) takes()
    }
    return onFocusChanged { has = it.hasFocus }
}

/** The line a dialog begins with, 56 high, or more under a long title. */
@Composable
private fun DialogHead(title: String, onClose: () -> Unit, drags: Modifier, under: String, closes: Boolean, heading: @Composable RowScope.() -> Unit, mark: (@Composable () -> Unit)?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).then(drags).padding(start = 24.dp, end = 14.dp, top = if (under.isEmpty()) 8.dp else 14.dp, bottom = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        if (mark != null) Box(Modifier.padding(end = 4.dp)) { mark() }
        Column(Modifier.weight(1f)) {
            Text(title, style = Ditto.type.title, color = Ditto.colors.onSurface, lines = 3)
            if (under.isNotEmpty()) NamingText(under, color = Ditto.colors.onSurfaceVariant)
        }
        heading()
        if (closes) IconButton(DittoIcons.Close, Ditto.words.close, onClose)
    }
}

/**
 * One of a dialog's own fields with its [name] before it, as in a short form that asks for a name: standard, 40 high. By touch the name
 * stands above. The settings a dialog lists, as Export's, are [PropertyRow]s instead, 32 high. [column] is how wide the name stands.
 */
@Composable
public fun DialogRow(name: String, modifier: Modifier = Modifier, column: Dp = 110.dp, value: @Composable RowScope.() -> Unit): Unit = DittoSized(DittoSizes.Standard) {
    val values: @Composable (Modifier) -> Unit = { Row(it.heightIn(min = Ditto.sizes.control), Arrangement.spacedBy(8.dp), Alignment.CenterVertically, value) }
    if (Ditto.touch) Column(modifier.fillMaxWidth()) {
        RowName(name, modifier = Modifier.padding(bottom = 4.dp))
        values(Modifier.fillMaxWidth())
    } else Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(column).padding(end = 8.dp)) { RowName(name) }
        values(Modifier.weight(1f))
    }
}
