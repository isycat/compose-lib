package com.isycat.compose.popups

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.isycat.compose.actions.Keycaps
import com.isycat.compose.behaviour.Along
import com.isycat.compose.behaviour.Beside
import com.isycat.compose.behaviour.Side
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoMotion
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.floating
import kotlin.time.TimeSource
import kotlinx.coroutines.delay

/**
 * Names [content] while the pointer rests on it or the keys are on it: [text] in at most six words, and its [keys].
 * An empty [text] shows none. Any press or key hides it, and the pointer never lands on it.
 */
@Composable
public fun Tooltip(text: String, modifier: Modifier = Modifier, keys: List<String> = emptyList(), side: Side = Side.Below, content: @Composable () -> Unit) {
    Tipped(modifier, side, warmed = true, shows = text.isNotEmpty(), tip = { TooltipBody(text, keys) }, content = content)
}

/** What a [Tooltip] draws. */
@Composable
internal fun TooltipBody(text: String, keys: List<String>) {
    Row(
        Modifier.floating(Floating.Tooltip).padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FloatingContent {
            Text(text, style = Ditto.type.small)
            if (keys.isNotEmpty()) Keycaps(keys)
        }
    }
}

/**
 * A larger tooltip that explains: the plain one first, grown into this after [EXPLAIN_AFTER] more. [about] is one or two
 * sentences; [picture], where there is one, stands above it.
 */
@Composable
public fun RichTooltip(
    text: String,
    about: String,
    modifier: Modifier = Modifier,
    keys: List<String> = emptyList(),
    side: Side = Side.Below,
    width: Dp = 260.dp,
    picture: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Tipped(
        modifier, side, warmed = true, shows = true,
        tip = {
            var grown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(EXPLAIN_AFTER)
                grown = true
            }
            if (grown) RichTooltipBody(text, about, keys, width, picture) else TooltipBody(text, keys)
        },
        content = content,
    )
}

/** What a grown [RichTooltip] draws. */
@Composable
internal fun RichTooltipBody(text: String, about: String, keys: List<String>, width: Dp, picture: (@Composable () -> Unit)?) {
    Column(Modifier.floating(Floating.Panel).widthIn(width, width).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FloatingContent {
            if (picture != null) Box(Modifier.fillMaxWidth().height(64.dp), Alignment.Center) { picture() }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text, Modifier.weight(1f, fill = false), Ditto.type.heading)
                if (keys.isNotEmpty()) Keycaps(keys)
            }
            Text(about, style = Ditto.type.small, color = Ditto.quietInk, lines = 8)
        }
    }
}

/** How long a plain tooltip stands before it explains, in milliseconds. */
private const val EXPLAIN_AFTER = 900L

/** When a tooltip last closed: another shows sooner while the pointer goes from one thing to the next. */
private var lastClosed: TimeSource.Monotonic.ValueTimeMark? = null

@Composable
internal fun Tipped(modifier: Modifier, side: Side, warmed: Boolean, shows: Boolean, tip: @Composable () -> Unit, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    var put by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    val byKeys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val wanted = shows && !put && (hovered || focused && byKeys)
    LaunchedEffect(hovered) { if (!hovered) put = false }
    LaunchedEffect(wanted) {
        if (!wanted) {
            open = false
            return@LaunchedEffect
        }
        val warm = warmed && lastClosed?.let { it.elapsedNow().inWholeMilliseconds < DittoMotion.TIP_WARM_FOR } == true
        delay(if (warm) DittoMotion.TIP_WARM else DittoMotion.TIP)
        open = true
    }
    Box(
        modifier
            .hoverable(source)
            .onFocusChanged { focused = it.hasFocus }
            .onPreviewKeyEvent { put = true; false }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) put = true
                }
            },
        propagateMinConstraints = true,
    ) {
        content()
        if (open) {
            DisposableEffect(Unit) { onDispose { lastClosed = TimeSource.Monotonic.markNow() } }
            val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
            Popup(remember(side, gap) { Beside(side, Along.Middle, gap, gap) }, properties = PopupProperties(focusable = false, clippingEnabled = false)) { tip() }
        }
    }
}
