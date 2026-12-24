package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sign

/** Where a number stands between a least and a most: the field then fills from the left like a slider. */
public class Limits(
    public val min: Double,
    public val max: Double,
    /** Typing past them is allowed: they are where dragging goes, not where the number must stay. */
    public val soft: Boolean = false,
    /** Fills the field like a slider; without, the limits only hold the number. */
    public val fills: Boolean = true,
) {
    internal fun hold(value: Double) = if (soft) value else value.coerceIn(min, max)
}

/**
 * Every number: typed, dragged sideways, stepped by the arrows, or worked out as a sum. [value] is null where the
 * chosen things disagree.
 *
 * [onLive] hears it while it changes (a drag, or typing that has rested 300 ms) and shows it without an undo step; it
 * gets the first value back where the change is thought better of. [onSet] takes the value once it is kept, as one step.
 *
 * With [onSum] what is typed is kept too: [sum] is the sum as typed, or null for a plain number, and shows with what it
 * comes to. [onBack] hears that a change shown live was thought better of, once the first value is back. [written] makes the [unit] a part of the text, as dittoCAD has it, rather than a mark behind it.
 */
@Composable
public fun NumberField(
    value: Double?,
    onSet: (Double) -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    unit: Measure? = null,
    onLive: (Double) -> Unit = {},
    limits: Limits? = null,
    step: Double = 1.0,
    /** The most digits shown after the point; what is typed keeps all of its own. 0 is a whole number, always. */
    decimals: Int = 2,
    sum: String? = null,
    onSum: ((String?) -> Unit)? = null,
    written: Boolean = false,
    maths: Maths = LocalMaths.current,
    axis: Color = Color.Unspecified,
    /** A small word before the number: W and H of a pair, or what a number on the model is. */
    word: String = "",
    placeholder: String = "",
    /** Minus and plus at its end, for counts alone. */
    steppers: Boolean = false,
    enabled: Boolean = true,
    error: String? = null,
    /** Takes a field left blank, where a number may be missing; elsewhere the old one comes back. */
    onBlank: (() -> Unit)? = null,
    onBack: () -> Unit = {},
    /** Hears a space typed, which no plain number has: the key is then its surroundings' to use. */
    onSpace: (() -> Unit)? = null,
    /** How far it is filled, 0 to 1, where that is not straight between its limits, as a frequency's is not. */
    fill: Float? = null,
    /** Writes the number, where a program has a way of its own, as with a language's decimal mark. */
    say: (Double) -> String = { writtenNumber(it, decimals) },
    /** What is put there to type over, where [say] says the number in words. */
    typed: String? = null,
    /** Whether it can be typed in; else a press sets it where it lands. */
    types: Boolean = true,
    /** Enter, once what is typed is kept: true where it was used. */
    onEnter: () -> Boolean = { false },
    trail: (@Composable RowScope.() -> Unit)? = null,
) {
    NumberBox(rememberTyping(), value, onSet, name, modifier, unit, onLive, limits, step, decimals, sum, onSum, written, maths, axis, word, placeholder, steppers, enabled, error, onBlank = onBlank, onBack = onBack, onSpace = onSpace, fill = fill, say = say, typed = typed, types = types, onEnter = onEnter, trail = trail)
}

@Composable
internal fun NumberBox(
    typing: Typing,
    value: Double?,
    onSet: (Double) -> Unit,
    name: String,
    modifier: Modifier,
    unit: Measure?,
    onLive: (Double) -> Unit,
    limits: Limits?,
    step: Double,
    decimals: Int,
    sum: String?,
    onSum: ((String?) -> Unit)?,
    written: Boolean,
    maths: Maths,
    axis: Color,
    word: String,
    placeholder: String,
    steppers: Boolean,
    enabled: Boolean,
    error: String?,
    gap: Dp = 6.dp,
    side: Dp = Ditto.sizes.fieldPadding,
    ground: Color = Ditto.colors.well,
    onEnter: () -> Boolean = { false },
    onEscape: () -> Unit = {},
    onBlank: (() -> Unit)? = null,
    onBack: () -> Unit = {},
    onSpace: (() -> Unit)? = null,
    fill: Float? = null,
    say: (Double) -> String = { writtenNumber(it, decimals) },
    typed: String? = null,
    types: Boolean = true,
    trail: (@Composable RowScope.() -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val behind = unit?.symbol?.takeUnless { written || typed != null && !typing.focused }.orEmpty()
    fun said(number: Double) = say(number) + if (written && unit != null) (if (unit.symbol.first().isLetter()) " " else "") + unit.symbol else ""
    fun held(number: Double) = (if (decimals == 0) number.roundToInt().toDouble() else number).let { limits?.hold(it) ?: it }

    var dragged by remember { mutableStateOf<Double?>(null) }
    // The first value of a change that shows already, to go back to.
    var before by remember { mutableStateOf<Double?>(null) }
    var draft by remember { mutableStateOf<String?>(null) }
    val shown = dragged ?: value
    val text = if (sum != null && dragged == null) sum else if (typed != null && typing.focused) typed else shown?.let(::said).orEmpty()

    val latest by rememberUpdatedState(value)
    val live by rememberUpdatedState { number: Double ->
        if (before == null) before = latest
        onLive(number)
    }
    fun back() {
        draft = null
        if (before == null) return
        before?.let(onLive)
        before = null
        onBack()
    }
    val set by rememberUpdatedState { number: Double, of: String? ->
        // Shown live, the program has it already: it is still told that it is kept, or that it came to nothing.
        val from = before
        before = null
        draft = null
        if (onSum != null && of != sum) onSum(of)
        if (from != null && number == from && of == sum) {
            onLive(from)
            onBack()
        } else if (number != latest || of != sum || from != null) onSet(number)
    }
    AfterRest(draft) { typed -> (maths.work(typed, unit) as? Worked.Value)?.let { live(held(it.value)) } }

    fun nudge(by: Double) {
        if (!typing.commit()) return
        val from = latest ?: return
        val whole = by * step
        val next = held((from + whole).let { writtenNumber(it, 9).toDouble() })
        set(next, (sum?.let { lastNumberChanged(it, whole) }))
    }

    // Dragging: across its own width where it has limits, else 4 dp a step.
    val escapes = LocalEscapes.current
    val density = LocalDensity.current
    var trailing by remember { mutableIntStateOf(0) }
    var width by remember { mutableIntStateOf(1) }
    val perPixel = if (limits?.fills == true) (limits.max - limits.min) / width else step / with(density) { 4.dp.toPx() }
    val rate by rememberUpdatedState(perPixel)
    val drags = enabled && value != null && (sum == null || LAST_NUMBER.containsMatchIn(sum))
    val canType by rememberUpdatedState(types)
    val sumNow by rememberUpdatedState(sum)
    val dragging = if (!drags) Modifier else Modifier.pointerInput(typing) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // Typed in, a press is the text's, to put the caret down; one on a control at the end is that control's.
            if (typing.focused || down.position.x > size.width - trailing || down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
            down.consume()
            val slop = pressSlop(down.type)
            val from = latest ?: return@awaitEachGesture
            var gone = 0f
            var now = from
            var on = false
            var escaped = false
            val escape = { escaped = true }
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                    val moved = pointer.position.x - pointer.previousPosition.x
                    pointer.consume()
                    if (escaped) {
                        if (on) {
                            on = false
                            dragged = null
                            back()
                        }
                        if (!pointer.pressed) break
                        continue
                    }
                    if (!pointer.pressed) {
                        if (on) {
                            dragged = null
                            set(now, sumNow?.let { lastNumberChanged(it, now - from) })
                        } else if (!canType) {
                            limits?.let { set(held(it.min + (it.max - it.min) * (pointer.position.x / size.width).coerceIn(0f, 1f)), null) }
                        } else {
                            typing.requester.requestFocus()
                            typing.select(Chosen.All)
                        }
                        on = false
                        break
                    }
                    gone += if (event.keyboardModifiers.isShiftPressed) moved / 10 else moved
                    val across = pointer.position.x - down.position.x
                    if (!on && abs(across) > slop) {
                        on = true
                        // It counts from where it began to be a drag.
                        gone = across - sign(across) * slop
                        escapes.add(escape)
                    }
                    if (on) {
                        // Rounded to the step, so a drag comes to round numbers; what is typed is never rounded.
                        val fine = if (event.keyboardModifiers.isShiftPressed) step / 10 else step
                        val next = held(((from + gone * rate) / fine).let { round(it) } * fine).let { writtenNumber(it, 9).toDouble() }
                        if (next != now) {
                            now = next
                            dragged = next
                            live(next)
                        }
                    }
                }
            } finally {
                escapes.remove(escape)
                dragged = null
            }
        }
    }
    // The wheel steps the field that has the keyboard, and scrolls the panel over any other.
    val wheel = Modifier.pointerInput(typing) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type != PointerEventType.Scroll || !typing.focused) continue
                val by = event.changes.first().scrollDelta.y
                event.changes.forEach { it.consume() }
                if (by != 0f) wheelStep(by, event.keyboardModifiers.isShiftPressed, event.keyboardModifiers.isAltPressed, ::nudge)
            }
        }
    }

    val style = Ditto.type.body.copy(fontFeatureSettings = "tnum")
    val quiet = Ditto.colors.onSurfaceVariant
    val small = style.fontSize * 0.9f
    val result = if (sum != null && dragged == null && shown != null) say(shown) + (unit?.let { (if (it.symbol.first().isLetter()) " " else "") + it.symbol }.orEmpty()) else null
    // With no room for the sum and what it comes to, at rest it shows what it comes to alone, behind a small =.
    var room by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val measurer = rememberTextMeasurer()
    val short = result != null && !typing.focused && remember(text, result, room, style) {
        measurer.measure(text, style).size.width + measurer.measure("= $result", style).size.width > room
    }
    val field: @Composable () -> Unit = {
        FieldFrame(
            ringOf(typing.wrong != null || error != null, typing.focused, pointed || dragged != null),
            Modifier.fillMaxWidth().onSizeChanged { width = it.width.coerceAtLeast(1) }.then(if (types) Modifier else Modifier.onKeyEvent { event ->
                val at: () -> Unit = when (event.key) {
                    Key.DirectionUp, Key.DirectionRight -> ({ nudge(if (event.isShiftPressed) 10.0 else 1.0) })
                    Key.DirectionDown, Key.DirectionLeft -> ({ nudge(if (event.isShiftPressed) -10.0 else -1.0) })
                    Key.MoveHome -> ({ limits?.let { set(it.min, null) } })
                    Key.MoveEnd -> ({ limits?.let { set(it.max, null) } })
                    else -> return@onKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) at()
                true
            }).then(dragging).then(wheel)
                .then(if (typing.focused || !drags) Modifier else Modifier.pointerHoverIcon(PointerIcon.Hand, overrideDescendants = false))
                .then(if (limits?.fills == true && shown != null) Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo(shown.toFloat(), limits.min.toFloat()..limits.max.toFloat()) } else Modifier),
            enabled, axis,
            fill = fill ?: limits?.takeIf { it.fills }?.let { if (shown == null || it.max <= it.min) 0f else ((shown - it.min) / (it.max - it.min)).toFloat().coerceIn(0f, 1f) },
            gap = gap, side = side, ground = ground,
            lead = {
                if (word.isNotEmpty()) Text(word, style = if (word.length > 1) style else Ditto.type.caption, color = quiet)
                if (short) Text("=", style = style.copy(fontWeight = FontWeight.SemiBold), color = Ditto.colors.accentText)
            },
            trail = {
                if (steppers || trail != null) Row(Modifier.onSizeChanged { trailing = it.width + with(density) { side.roundToPx() } }, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    if (steppers) {
                        FieldButton(DittoIcons.Remove, "−") { nudge(-1.0) }
                        FieldButton(DittoIcons.Add, "+") { nudge(1.0) }
                    }
                    trail?.invoke(this)
                }
            },
        ) {
            if (!types) Text(text, Modifier.weight(1f).focusable(enabled, source).semantics { contentDescription = name }, style)
            else Row(Modifier.weight(1f).onSizeChanged { room = it.width }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    // Behind what it comes to, the sum stays to be typed in.
                    TypedText(
                        typing, text, name,
                        keep = { typed ->
                            if (typed.isBlank() && onBlank != null) onBlank()
                            val worked = maths.work(typed, unit)
                            if (worked is Worked.Value) set(held(worked.value), typed.trim().takeUnless { onSum == null || worked.plain })
                        },
                        modifier = Modifier.fillMaxWidth().then(if (short) Modifier.alpha(0f) else Modifier),
                        check = { typed -> if (typed.isBlank() && onBlank != null) null else (maths.work(typed, unit) as? Worked.Wrong)?.let { Refusal(it.why, it.unfinished) } },
                        onDraft = { typed -> if (typed == null) back() else draft = typed },
                        placeholder = if (value == null) placeholder.ifEmpty { Ditto.words.mixed } else placeholder,
                        enabled = enabled,
                        style = style,
                        draw = UnitDrawn(if (sum == null) behind else "", quiet, small, written || sum != null),
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        onEnter = {
                            // Kept already, a sum gives way to what it comes to.
                            val had = sum != null && !typing.typed && draft == null
                            if (had && onSum != null) onSum(null)
                            onEnter() || had
                        },
                        onKey = { event ->
                            val by = if (event.isShiftPressed) 10.0 else if (event.isAltPressed) 0.1 else 1.0
                            when (event.key) {
                                Key.DirectionUp -> true.also { nudge(by) }
                                Key.DirectionDown -> true.also { nudge(-by) }
                                Key.Escape -> if (typing.typed) false else false.also { onEscape() }
                                else -> false
                            }
                        },
                        source = source, rests = true, onSpace = onSpace,
                        selection = if (typed == null) null else ({ TextRange(0, it.length) }),
                    )
                    if (short) Text(drawnValue(result), style = style)
                }
                if (result != null && !short) Text(drawnValue("= $result"), Modifier.padding(start = 6.dp), Ditto.type.caption.copy(fontFeatureSettings = "tnum"), quiet)
            }
        }
    }
    WithReason(typing.wrong ?: error, room = false, modifier) { if (short) Tooltip(text) { field() } else field() }
}

/** How far a press goes and is still one: a pen slides a little as it taps, and a finger rolls. */
private fun AwaitPointerEventScope.pressSlop(type: PointerType): Float = when (type) {
    PointerType.Mouse -> 3.dp.toPx()
    PointerType.Stylus, PointerType.Eraser -> 8.dp.toPx()
    else -> viewConfiguration.touchSlop
}

/** The maths number fields under it read, where an app has names or maths of its own. */
public val LocalMaths: ProvidableCompositionLocal<Maths> = staticCompositionLocalOf { Sums() }

@Composable
internal fun drawnValue(text: String): AnnotatedString =
    UnitDrawn("", Ditto.colors.onSurfaceVariant, Ditto.type.body.fontSize * 0.9f, written = true).filter(AnnotatedString(text)).text

private fun wheelStep(by: Float, more: Boolean, fine: Boolean, nudge: (Double) -> Unit) = nudge((if (by < 0) 1.0 else -1.0) * if (more) 10.0 else if (fine) 0.1 else 1.0)

/** A sum's last number, which dragging changes: with none at the end, it does not drag. */
private val LAST_NUMBER = Regex("(\\d+[.,]?\\d*|[.,]\\d+)(?=\\s*[\\p{L}°%×]*\\s*\\)*\\s*$)")

private fun lastNumberChanged(sum: String, by: Double): String {
    val found = LAST_NUMBER.find(sum) ?: return sum
    return sum.replaceRange(found.range, writtenNumber(found.value.replace(',', '.').toDouble() + by, 9))
}
