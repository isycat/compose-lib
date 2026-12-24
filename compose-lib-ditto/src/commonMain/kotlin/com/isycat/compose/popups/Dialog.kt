package com.isycat.compose.popups

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.AnswerRow
import com.isycat.compose.actions.IconButton
import com.isycat.compose.lists.ScrollColumn
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.floating
import kotlin.math.roundToInt

/** How wide a [Dialog] is. */
public object DialogWidth {
    public val Question: Dp = 440.dp
    public val Form: Dp = 600.dp
}

/**
 * A question that must be answered before going on: its [title] asks it by the thing's name, [about] says what depends
 * on it, and [main] and [cancel] are named after what comes of them. Enter runs the first and Escape the second.
 * Another way out stands [aside] at the left and is never the default. Show it in a
 * [com.isycat.compose.theme.DialogLayer], one at a time. Try a [com.isycat.compose.window.Prompt], a panel or undo first.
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
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    DialogFrame(
        title, onCancel, modifier.width(width), onEnter = { if (enabled && !busy) onMain() },
        foot = { AnswerRow(main, onMain, onCancel = onCancel, cancel = cancel, enabled = enabled, busy = busy, gap = 8.dp, deletes = deletes, aside = aside) },
    ) {
        // Leaves room for the focus ring of what stands at its edge.
        Column(Modifier.weight(1f, fill = false)) {
            ScrollColumn(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 4.dp), Arrangement.spacedBy(8.dp)) {
                    if (about.isNotEmpty()) Text(about, color = Ditto.colors.onSurfaceVariant, lines = 8)
                    if (content != null) content()
                }
            }
        }
    }
}

/**
 * What every dialog is: its ground, heading and [foot], over a shaded window. It is dragged by its heading, keeps the
 * focus inside, and by touch it is a sheet from the bottom. Escape gives [onClose], and Enter [onEnter] where what has the keys
 * doesn't use it. [closes] puts a cross in the heading, where the foot has no Cancel.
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
    foot: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val touch = Ditto.touch
    val keys = remember { FocusRequester() }
    val opened = remember { Animatable(0f) }
    val slow = Ditto.motion.standard
    LaunchedEffect(Unit) {
        keys.requestFocus()
        opened.animateTo(1f, tween(slow))
    }
    var by by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var room by remember { mutableStateOf(IntSize.Zero) }
    Box(
        Modifier.fillMaxSize().onSizeChanged { room = it }.graphicsLayer { alpha = opened.value }.background(Ditto.colors.scrim).pointerInput(Unit) { detectTapGestures {} }
            .padding(if (touch) 0.dp else 16.dp),
        if (touch) Alignment.BottomCenter else Alignment.Center,
    ) {
        Box(
            Modifier.offset { IntOffset(by.x.roundToInt(), by.y.roundToInt()) }.onSizeChanged { size = it }.graphicsLayer {
                val scale = 0.96f + 0.04f * opened.value
                scaleX = scale
                scaleY = scale
            }.onKeyEvent {
                if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (it.key) {
                    Key.Enter, Key.NumPadEnter -> onEnter()
                    Key.Escape -> onClose()
                    else -> return@onKeyEvent false
                }
                true
            }.focusProperties {
                // Tab goes round in it, and a field that lets go of the keyboard leaves it to the dialog.
                onExit = { if (requestedFocusDirection == FocusDirection.Exit) keys.requestFocus() else cancelFocusChange() }
            }.focusGroup().focusRequester(keys).focusTarget()
                .floating(Floating.Dialog, if (touch) RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp) else RoundedCornerShape(18.dp))
                .then(if (touch) Modifier.fillMaxWidth() else modifier.widthIn(max = 1400.dp)),
        ) {
            FloatingContent {
                Column {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).then(
                            if (touch) Modifier else Modifier.pointerInput(Unit) {
                                detectDragGestures { change, moved ->
                                    change.consume()
                                    // Its heading stays where it can be taken hold of again.
                                    val far = Offset((room.width - size.width) / 2f, (room.height - size.height) / 2f)
                                    by = Offset((by.x + moved.x).coerceIn(-far.x.coerceAtLeast(0f), far.x.coerceAtLeast(0f)), (by.y + moved.y).coerceIn(-far.y.coerceAtLeast(0f), far.y.coerceAtLeast(0f)))
                                }
                            },
                        ).padding(start = 24.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
                        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(title, style = Ditto.type.headline, color = Ditto.colors.onSurface, lines = 3)
                            if (under.isNotEmpty()) Text(under, color = Ditto.colors.onSurfaceVariant)
                        }
                        heading()
                        if (closes) IconButton(DittoIcons.Close, Ditto.words.close, onClose)
                    }
                    content()
                    if (foot != null) Box(Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)) { foot() }
                }
            }
        }
    }
}
