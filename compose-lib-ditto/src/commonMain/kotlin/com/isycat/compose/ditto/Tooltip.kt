package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.node.traverseAncestors
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.time.TimeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Names [content] while the pointer rests on it or the keys are on it: [text] in at most six words, and its [keys].
 * Keys written in the text after it, “Reload (Ctrl+R)”, are drawn as keys too. An empty [text] shows none. Any press or key hides it, and the pointer never lands on it. A long value that a control
 * cuts short breaks into lines.
 */
@Composable
public fun Tooltip(text: String, modifier: Modifier = Modifier, keys: List<String> = emptyList(), side: Side = Side.Below, content: @Composable () -> Unit) {
    Tipped(modifier, side, warmed = true, shows = text.isNotEmpty(), tip = { TooltipBody(text, keys) }, content = content)
}

/** The tooltip of what is known by its [name] alone: while it is off, [why] stands after that. */
internal fun namedTip(name: String, enabled: Boolean, why: String): String = if (enabled || why.isEmpty()) name else "$name: $why"

/** A [Tooltip] whose surface holds [tip], as words with a picture beside them, after [wait] milliseconds of rest; [shows] false shows none. */
@Composable
public fun Tooltip(
    tip: @Composable () -> Unit, modifier: Modifier = Modifier, side: Side = Side.Below, shows: Boolean = true, wait: Long = DittoMotion.TIP, content: @Composable () -> Unit,
): Unit = Tipped(modifier, side, warmed = wait == DittoMotion.TIP, shows, wait, tip = { TooltipSurface(tip = tip) }, content = content)

/** The surface a tooltip stands on, for words a view shows in its own place, as over a line of code. */
@Composable
public fun TooltipSurface(modifier: Modifier = Modifier, tip: @Composable () -> Unit) {
    Box(modifier.floating(Floating.Tooltip).padding(horizontal = 8.dp, vertical = 5.dp)) { FloatingContent(tip) }
}

/** A tooltip's words on their surface, broken into lines where they are long. */
@Composable
public fun TooltipSurface(text: String): Unit = TooltipBody(text, emptyList())

/** What a [Tooltip] draws. */
@Composable
internal fun TooltipBody(text: String, keys: List<String>) {
    val (words, own) = remember(text, keys) { if (keys.isEmpty()) keysAtEnd(text) else text to null }
    Row(
        Modifier.floating(Floating.Tooltip).padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FloatingContent {
            KeyedText(words, Modifier.weight(1f, fill = false).widthIn(max = WIDEST), Ditto.type.small)
            if (keys.isNotEmpty()) Keycaps(keys) else if (own != null) Keycaps(listOf(own))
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
            KeyedText(about, style = Ditto.type.small, color = Ditto.quietInk, lines = 8)
        }
    }
}

/** How long a plain tooltip stands before it explains, in milliseconds. */
private const val EXPLAIN_AFTER = 900L

/** How wide a tooltip's words run before they break. */
private val WIDEST = 480.dp

/** When a tooltip last closed: another shows sooner while the pointer goes from one thing to the next. */
private var lastClosed: TimeSource.Monotonic.ValueTimeMark? = null

/** A tooltip on [content]. One that is [told] opens without the pointer or the keyboard on it, as a row lit by the keys of the search over it. */
@Composable
internal fun Tipped(modifier: Modifier, side: Side, warmed: Boolean, shows: Boolean, wait: Long = DittoMotion.TIP, told: Boolean = false, tip: @Composable () -> Unit, content: @Composable () -> Unit) {
    val open = remember { mutableStateOf(false) }
    Box(modifier.then(Rests(open, shows, warmed, wait, told)), propagateMinConstraints = true) {
        // One call for both: as another it would make the content anew, and a field in it would lose the keyboard as it takes it.
        CompositionLocalProvider(LocalCutTexts provides if (shows) null else LocalCutTexts.current, content)
        if (open.value) {
            DisposableEffect(Unit) { onDispose { lastClosed = TimeSource.Monotonic.markNow() } }
            val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
            Layer(remember(side, gap) { Beside(side, Along.Middle, gap, gap) }) { tip() }
        }
    }
}

/**
 * Opens a tooltip as the pointer or the keys rest on what it is on. One node of its own hears all it takes, since nearly
 * every control has one and few ever open. Of one inside another only the innermost opens.
 */
internal data class Rests(val open: MutableState<Boolean>, val shows: Boolean, val warmed: Boolean, val wait: Long, val told: Boolean) : ModifierNodeElement<RestsNode>() {
    override fun create() = RestsNode(open, shows, warmed, wait, told)
    override fun update(node: RestsNode) {
        node.shows = shows
        node.warmed = warmed
        node.wait = wait
        node.told = told
        node.look()
    }
}

internal class RestsNode(private val open: MutableState<Boolean>, var shows: Boolean, var warmed: Boolean, var wait: Long, var told: Boolean) : Modifier.Node(),
    PointerInputModifierNode, FocusEventModifierNode, KeyInputModifierNode, UnplacedAwareModifierNode, CompositionLocalConsumerModifierNode, ObserverModifierNode, TraversableNode {
    override val traverseKey: Any get() = RestsNode

    private var hovered = false
    private var focused = false
    private var byKeys = false

    /** Put away by a press or a key, until the pointer has left. */
    private var put = false

    /** No longer placed, as in a document behind another: it then hears nothing of the pointer going. */
    private var gone = false
    private var opening: Job? = null

    /** Whether this is what is rested on, for the ones round it to stay closed. */
    private var rested = false

    /** How many inside this one are rested on. */
    private var inside = 0

    private fun tellsOuter(now: Boolean) {
        if (rested == now) return
        rested = now
        traverseAncestors(RestsNode) {
            (it as RestsNode).inside += if (now) 1 else -1
            it.look()
            true
        }
    }

    fun look() {
        // One put away gives its place to none: a press is heard by those round it too.
        tellsOuter(shows && !gone && (told || hovered || focused && byKeys && !put))
        val wanted = isAttached && shows && !gone && (told || inside == 0 && !put && (hovered || focused && byKeys))
        if (!wanted) {
            opening?.cancel()
            opening = null
            open.value = false
        } else if (opening == null) opening = coroutineScope.launch {
            val warm = warmed && lastClosed?.let { it.elapsedNow().inWholeMilliseconds < DittoMotion.TIP_WARM_FOR } == true
            delay(if (warm) DittoMotion.TIP_WARM else wait)
            open.value = true
        }
    }

    private fun left() {
        hovered = false
        put = false
        look()
    }

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass != PointerEventPass.Initial) return
        when (pointerEvent.type) {
            PointerEventType.Press -> put = true
            PointerEventType.Enter -> {
                hovered = true
                gone = false
            }
            PointerEventType.Move -> gone = false
            PointerEventType.Exit -> return left()
            else -> return
        }
        look()
    }

    override fun onCancelPointerInput() = left()

    override fun onFocusEvent(focusState: FocusState) {
        if (focused == focusState.hasFocus) return
        focused = focusState.hasFocus
        // As with the pointer: what put it away is over once the keyboard has left.
        if (!focused && !hovered) put = false
        if (focused) onObservedReadsChanged() else look()
    }

    override fun onObservedReadsChanged() {
        if (!focused) return
        observeReads { byKeys = currentValueOf(LocalInputModeManager).inputMode == InputMode.Keyboard }
        look()
    }

    override fun onPreKeyEvent(event: KeyEvent): Boolean {
        // Letting go of the Tab that brought the keyboard here is heard here too, and hides nothing.
        if (event.type != KeyEventType.KeyDown) return false
        put = true
        look()
        return false
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = false

    override fun onUnplaced() {
        gone = true
        look()
    }

    override fun onDetach() {
        tellsOuter(false)
        hovered = false
        focused = false
        put = false
        opening = null
        open.value = false
    }

    private companion object
}
