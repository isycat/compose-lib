package com.isycat.compose.ditto

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.clipPath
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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sign

/** Where a number stands between a least and a most: the field then fills from the left like a slider. Outside of [soft] ones, its line is yellow. */
@Stable
public class Limits(
    public val min: Double,
    public val max: Double,
    /** Typing past them is allowed: they are where dragging goes, not where the number must stay. */
    public val soft: Boolean = false,
    /** Fills the field like a slider; without, the limits only hold the number. */
    public val fills: Boolean = true,
    /**
     * For a wide range, as 0.01 to 100: dragging the same way multiplies the number by the same amount, so the small ones
     * are as easy to reach as the large. Needs a [min] above 0; else it is straight, as a [Slider] always is.
     */
    public val logarithmic: Boolean = false,
    /**
     * For a range far wider than what is mostly set, as 0 to 100 m where half a metre counts: the field still fills, but it
     * drags by its step, as one without limits does, not across its own width.
     */
    public val stepped: Boolean,
    /**
     * Marks round numbers along the field, about ten of them, and a drag holds at them and at both ends where it comes near,
     * as for a parameter whose range the person chose. With Shift it goes past them. Not for a [bent] or [stepped] one.
     */
    public val marked: Boolean,
) {
    public constructor(min: Double, max: Double, soft: Boolean = false, fills: Boolean = true, logarithmic: Boolean = false, stepped: Boolean) : this(min, max, soft, fills, logarithmic, stepped, marked = false)

    public constructor(min: Double, max: Double, soft: Boolean = false, fills: Boolean = true, logarithmic: Boolean) : this(min, max, soft, fills, logarithmic, stepped = false, marked = false)

    public constructor(min: Double, max: Double, soft: Boolean = false, fills: Boolean = true) : this(min, max, soft, fills, logarithmic = false, stepped = false, marked = false)

    internal val bent: Boolean get() = logarithmic && min > 0 && max > min

    /** How far [value] fills it. */
    internal fun filled(value: Double?): Float = when {
        value == null || max <= min -> 0f
        bent -> if (value <= min) 0f else (ln(value / min) / ln(max / min)).toFloat().coerceIn(0f, 1f)
        else -> ((value - min) / (max - min)).toFloat().coerceIn(0f, 1f)
    }

    /** How far apart its marks are: a tenth of the range, down to 1, 2 or 5 of a power of ten; 0 without marks. */
    private val mark: Double = if (!marked || !fills || stepped || bent || max <= min) 0.0 else roundBelow((max - min) / 10)

    /** Where its marks stand, 0 to 1. */
    internal val marks: List<Float> = if (mark == 0.0) emptyList() else (ceil(min / mark - 1e-9).toLong()..floor(max / mark + 1e-9).toLong()).map { filled(it * mark) }

    /** The mark or the end that a drag to [part] of the way holds at; null where it is near none. */
    internal fun held(part: Double): Double? {
        if (mark == 0.0) return null
        val raw = at(part.coerceIn(0.0, 1.0))
        return listOf(min, max, round(raw / mark) * mark).firstOrNull { abs(raw - it) <= mark * HOLD }?.coerceIn(min, max)
    }

    /** What stands at [part] of the way, 0 to 1. */
    internal fun at(part: Double): Double = if (bent) curved(min, part) else min + (max - min) * part

    /** Where a drag over [part] of the field's width brings [from], to three digits that count but no finer than [decimals]. */
    internal fun curved(from: Double, part: Double, decimals: Int = 9): Double {
        val next = from.coerceAtLeast(min) * (max / min).pow(part)
        val fine = 10.0.pow(maxOf(floor(log10(next)).toInt() - 2, -decimals))
        return round(next / fine) * fine
    }

    /** Whether [value] is outside of them, as only [soft] ones let it be. */
    internal fun past(value: Double?): Boolean = soft && value != null && (value > max || value < min)

    /** Whether its fill's end is dragged, and so stays under the pointer. */
    internal val slides: Boolean get() = fills && !stepped && max > min

    /**
     * What stands at [part] of the way for a drag over [room], in which a step may be [coarsest] at most: whole [step]s, or round
     * numbers as fine as that takes where a step is wider, so the fill's end stays under the pointer. No finer than [decimals].
     */
    internal fun slid(part: Double, room: Float, step: Double, decimals: Int, coarsest: Float): Double {
        val raw = at(part.coerceIn(0.0, 1.0))
        if (bent) return curved(raw, 0.0, decimals).coerceIn(min, max)
        val most = (max - min) * coarsest / room.coerceAtLeast(1f)
        val fine = if (step <= most) step else {
            maxOf(roundBelow(most), 10.0.pow(-decimals)).coerceAtMost(step)
        }
        return (round(raw / fine) * fine).coerceIn(min, max)
    }

    internal fun hold(value: Double) = if (soft) value else value.coerceIn(min, max)

    /** [value] as a drag that began at [from] may have it: it stops at them, also at [soft] ones, but never leaps from where it began outside. */
    internal fun stop(value: Double, from: Double) = value.coerceIn(minOf(min, from), maxOf(max, from))

    public companion object {
        /**
         * What a person set of a range, either end null for none: a drag stops at the end there is, typing goes past it, and the
         * field fills only between two. Null where neither is set, or the [max] isn't above the [min].
         */
        public fun of(min: Double?, max: Double?, marked: Boolean = false): Limits? = when {
            min == null && max == null -> null
            min != null && max != null && max <= min -> null
            else -> Limits(min ?: Double.NEGATIVE_INFINITY, max ?: Double.POSITIVE_INFINITY, soft = true, fills = min != null && max != null, logarithmic = false, stepped = false, marked = marked)
        }
    }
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
    /** Enter, once what is typed is kept: true where it was used, and then the field keeps the keyboard unless this gives it away. */
    onEnter: () -> Boolean = { false },
    /** Before the number, where a sign says it sooner than a [word]: the arrows of a padding across and down. */
    icon: ImageVector? = null,
    trail: (@Composable RowScope.() -> Unit)? = null,
) {
    NumberBox(rememberTyping(), value, onSet, name, modifier, unit, onLive, limits, step, decimals, sum, onSum, written, maths, axis, word, placeholder, steppers, enabled, error, onBlank = onBlank, onBack = onBack, onSpace = onSpace, fill = fill, say = say, typed = typed, types = types, onEnter = onEnter, icon = icon, trail = trail)
}

@Deprecated("Kept for programs built against 1.0.34", level = DeprecationLevel.HIDDEN)
@Composable
public fun NumberField(
    value: Double?, onSet: (Double) -> Unit, name: String, modifier: Modifier = Modifier, unit: Measure? = null, onLive: (Double) -> Unit = {}, limits: Limits? = null, step: Double = 1.0, decimals: Int = 2,
    sum: String? = null, onSum: ((String?) -> Unit)? = null, written: Boolean = false, maths: Maths = LocalMaths.current, axis: Color = Color.Unspecified, word: String = "", placeholder: String = "",
    steppers: Boolean = false, enabled: Boolean = true, error: String? = null, onBlank: (() -> Unit)? = null, onBack: () -> Unit = {}, onSpace: (() -> Unit)? = null, fill: Float? = null,
    say: (Double) -> String = { writtenNumber(it, decimals) }, typed: String? = null, types: Boolean = true, onEnter: () -> Boolean = { false }, trail: (@Composable RowScope.() -> Unit)? = null,
): Unit = NumberField(
    value, onSet, name, modifier, unit, onLive, limits, step, decimals, sum, onSum, written, maths, axis, word, placeholder, steppers, enabled, error, onBlank, onBack, onSpace, fill, say, typed, types, onEnter, null, trail,
)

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
    /** Enter keeps the number and leaves; a refused one stays. */
    leaves: Boolean = true,
    onEnter: () -> Boolean = { false },
    onEscape: () -> Unit = {},
    onBlank: (() -> Unit)? = null,
    onBack: () -> Unit = {},
    onSpace: (() -> Unit)? = null,
    fill: Float? = null,
    say: (Double) -> String = { writtenNumber(it, decimals) },
    typed: String? = null,
    types: Boolean = true,
    icon: ImageVector? = null,
    trail: (@Composable RowScope.() -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    fun said(number: Double) = say(number) + if (written && unit != null) (if (unit.symbol.first().isLetter()) " " else "") + unit.symbol else ""
    fun held(number: Double) = (if (decimals == 0) number.roundToInt().toDouble() else number).let { limits?.hold(it) ?: it }

    var dragged by remember { mutableStateOf<Double?>(null) }
    // The first value of a change that shows already, to go back to.
    var before by remember { mutableStateOf<Double?>(null) }
    var draft by remember { mutableStateOf<String?>(null) }
    val shown = dragged ?: value
    val text = if (sum != null && dragged == null) sum else if (typed != null && typing.focused) typed else shown?.let { said(it) }.orEmpty()

    // A number said in words says its unit too, or has none: "Never", "5 minutes"; "08:30" has it.
    val behind = unit?.symbol?.takeUnless { written || typed != null && !typing.focused && text.any(Char::isLetter) }.orEmpty()

    // What [say] writes with a unit of its own, as readings from Hz to kHz do, has that as quiet as the field's.
    val units = written || behind.isEmpty()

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
    // Kept as a number of the field's own unit, whatever [say] makes of it.
    RowValue(if (sum != null) sum else value?.let { writtenNumber(it, 9) + (unit?.let { of -> (if (of.symbol.first().isLetter()) " " else "") + of.symbol }.orEmpty()) }) { typed ->
        (maths.work(typed, unit) as? Worked.Value)?.takeIf { enabled }?.let { { set(held(it.value), if (it.plain || onSum == null) null else typed.trim()) } }
    }
    AfterRest(draft) { typed -> (maths.work(typed, unit) as? Worked.Value)?.let { live(held(it.value)) } }

    /**
     * The sum [of] with [by] added to its last number, and what it then comes to: in `2 × 3` a step on the 3 is two. Where that leaves the
     * limits it goes from [had], which was within them, as far as they let it, in steps of [fine]. Null where it can't change so.
     * A drag names what it began [from]: it stops at soft limits too.
     */
    fun summed(of: String, by: Double, had: Double, fine: Double, from: Double? = null): Summed? {
        fun at(by: Double): Summed? {
            val text = lastNumberChanged(of, by)
            val worked = (maths.work(text, unit) as? Worked.Value)?.value ?: return null
            val number = writtenNumber(if (decimals == 0) round(worked) else worked, 9).toDouble()
            return Summed(number, text, by).takeIf { limits == null || (if (from == null) limits.hold(number) else limits.stop(number, from)) == number }
        }
        at(by)?.let { return it }
        if (limits == null || fine <= 0) return null
        var near = 0
        var far = round(abs(by - had) / fine).coerceAtMost(1e6).toInt()
        while (far - near > 1) {
            val middle = (near + far) / 2
            if (at(had + sign(by - had) * middle * fine) != null) near = middle else far = middle
        }
        return if (near == 0) null else at(had + sign(by - had) * near * fine)
    }

    fun nudge(by: Double) {
        if (!typing.commit()) return
        val from = latest ?: return
        val whole = by * step
        val of = sum
        if (of != null) {
            summed(of, whole, 0.0, abs(whole) / 10)?.let { set(it.value, it.text) }
            return
        }
        val next = held((from + whole).let { writtenNumber(it, 9).toDouble() })
        set(next, null)
    }

    // Dragging: the fill's end goes with the pointer where it has limits, unless they are stepped, else 4 dp a step.
    val escapes = LocalEscapes.current
    val density = LocalDensity.current
    var trailing by remember { mutableIntStateOf(0) }
    var width by remember { mutableIntStateOf(1) }
    val perPixel = if (limits?.fills == true && !limits.stepped) (limits.max - limits.min) / width else step / with(density) { 4.dp.toPx() }
    val rate by rememberUpdatedState(perPixel)
    val curve by rememberUpdatedState { from: Double, gone: Float -> limits?.takeIf { it.bent && !it.stepped }?.curved(from, gone.toDouble() / width, decimals) }
    val drags = enabled && value != null && (sum == null || LAST_NUMBER.containsMatchIn(sum))
    // A program that fills it in a way of its own, as a frequency's, says no number for a place: that one goes by the way it is dragged.
    val range by rememberUpdatedState(limits?.takeIf { fill == null || abs(fill - it.filled(value)) < EVEN })
    val stops by rememberUpdatedState { to: Double, from: Double -> limits?.stop(to, from) ?: to }
    val oneStep by rememberUpdatedState(step)
    val canType by rememberUpdatedState(types)
    val sumNow by rememberUpdatedState(sum)
    val sums by rememberUpdatedState { of: String, by: Double, had: Double, fine: Double, from: Double -> summed(of, by, had, fine, from) }
    val dragging = if (!drags) Modifier else Modifier.pointerInput(typing) {
        val edge = FILL_EDGE.toPx()
        fun room() = (size.width - 2 * edge).coerceAtLeast(1f)

        /** The number whose fill ends at [x], ten times finer if [slowly]; null where dragging doesn't move the fill's end. */
        fun under(x: Float, slowly: Boolean): Double? {
            val finer = if (slowly) 10 else 1
            val part = ((x - edge) / room()).toDouble()
            if (!slowly) range?.held(part)?.let { return it }
            return range?.takeIf { it.slides }?.slid(part, room(), oneStep / finer, decimals, 4.dp.toPx() / finer)
        }
        awaitEachGesture {
            // One that what is around has taken already is not the field's: a node picked up, a canvas zoomed with two fingers.
            val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Initial)
            // Typed in, a press is the text's, to put the caret down; one on a control at the end is that control's.
            if (typing.focused || down.position.x > size.width - trailing || down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
            down.consume()
            val slop = pressSlop(down.type)
            val from = latest ?: return@awaitEachGesture
            var gone = 0f
            // How far the fill's end stands from the pointer: only once Shift has made it go slower.
            var apart = 0f
            var now = from
            // A kept sum changes in its last number, and the field shows what it then comes to.
            val of = sumNow
            val last = of?.let(::lastNumber)
            var kept = of
            var added = 0.0
            var on = false
            var escaped = false
            // Put back as Escape is pressed: the pointer may lie still from then on.
            val escape = {
                escaped = true
                if (on) {
                    on = false
                    dragged = null
                    back()
                }
            }
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                    val moved = pointer.position.x - pointer.previousPosition.x
                    val across = pointer.position.x - down.position.x
                    // Until it is a drag, what is around may still make the movement its own, in whichever pass it hears it.
                    if (!pointer.isConsumed && !on && !escaped && pointer.pressed && abs(across) <= slop) awaitPointerEvent(PointerEventPass.Final)
                    if (pointer.isConsumed) {
                        if (on) {
                            on = false
                            dragged = null
                            back()
                        }
                        break
                    }
                    pointer.consume()
                    if (escaped) {
                        if (!pointer.pressed) break
                        continue
                    }
                    if (!pointer.pressed) {
                        if (on) {
                            dragged = null
                            set(now, kept)
                        } else if (!canType) {
                            (under(pointer.position.x, false) ?: limits?.at((pointer.position.x / size.width).coerceIn(0f, 1f).toDouble()))?.let { set(held(it), null) }
                        } else {
                            typing.requester.requestFocus()
                            typing.select(Chosen.All)
                        }
                        on = false
                        break
                    }
                    val slowly = event.keyboardModifiers.isShiftPressed
                    gone += if (slowly) moved / 10 else moved
                    if (on && slowly) apart -= moved * 0.9f
                    if (!on && abs(across) > slop) {
                        on = true
                        // It counts from where it began to be a drag.
                        gone = (across - sign(across) * slop) / if (slowly) 10 else 1
                        // With Shift it goes on from where it stood; without, the fill's end comes to the pointer.
                        if (slowly) range?.let { apart = edge + room() * it.filled(from) - pointer.position.x }
                        escapes.add(escape)
                    }
                    if (on) {
                        // Rounded to the step, so a drag comes to round numbers; what is typed is never rounded.
                        val fine = if (event.keyboardModifiers.isShiftPressed) step / 10 else step
                        val next = if (of != null && last != null) {
                            val by = curve(from, gone)?.let { it - from } ?: (round((last + gone * rate) / fine) * fine - last)
                            sums(of, by, added, fine, from)?.let {
                                kept = it.text
                                added = it.by
                                it.value
                            } ?: now
                        } else held(under(pointer.position.x + apart, slowly) ?: curve(from, gone) ?: (round((from + gone * rate) / fine) * fine)).let { stops(it, from) }.let { writtenNumber(it, 9).toDouble() }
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
    val style = Ditto.fieldText.copy(fontFeatureSettings = "tnum")
    val quiet = Ditto.colors.onSurfaceVariant
    val small = style.fontSize * 0.9f
    // With no number to drag, as where the things chosen disagree, a press only goes in to type one.
    val pressing = if (drags || !enabled || !types || typing.focused) Modifier else Modifier.pointerInput(typing) {
        detectTapGestures {
            typing.requester.requestFocus()
            typing.select(Chosen.All)
        }
    }
    if (!typing.engaged && types && sum == null && trail == null && !steppers && word.isEmpty() && icon == null && error == null) {
        val look = Resting(
            typing, name, enabled, ground, axis, fill ?: limits?.takeIf { it.fills }?.filled(shown), limits?.past(shown) == true, side,
            (if (enabled) source else null), { pointed }, { dragged != null }, limits?.marks.orEmpty(),
        )
        RestingNumber(
            text.ifEmpty { if (value == null) placeholder.ifEmpty { Ditto.words.mixed } else placeholder }, text.isEmpty(), behind, units, style, look,
            modifier, Modifier.onSizeChanged { width = it.width.coerceAtLeast(1) }.then(dragging).then(pressing).then(if (drags) Modifier.pointerHoverIcon(Resizes.Across.pointer) else if (enabled) Modifier.pointerHoverIcon(PointerIcon.Text) else Modifier)
                .then(ranged(limits, shown)),
        )
        return
    }
    // The wheel steps the field that has the keyboard, and scrolls the panel over any other.
    val wheel = Modifier.pointerInput(typing) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type != PointerEventType.Scroll || !typing.focused) continue
                val by = event.changes.first().scrollDelta.y
                event.changes.forEach { it.consume() }
                if (by != 0f) wheelStep(by, event.keyboardModifiers.isShiftPressed, event.keyboardModifiers.isAltPressed, { nudge(it) })
            }
        }
    }

    val result = if (sum != null && dragged == null && shown != null) say(shown) + (unit?.let { (if (it.symbol.first().isLetter()) " " else "") + it.symbol }.orEmpty()) else null
    // With no room for the sum and what it comes to, at rest it shows what it comes to alone, behind a small =.
    var room by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val measurer = rememberTextMeasurer()
    val short = result != null && !typing.focused && remember(text, result, room, style) {
        measurer.measure(text, style).size.width + measurer.measure("= $result", style).size.width > room
    }
    // Typed in where it doesn't fit, it asks for more; and keeps that until the keyboard leaves, or it would come and go.
    val more = LocalFieldRoom.current
    if (more != null) {
        val tight = typing.focused && (more.wanted || remember(draft, text, result, room, style) {
            measurer.measure(draft ?: text, style).size.width + (if (result == null) 0 else measurer.measure("= $result", style).size.width) > room
        })
        SideEffect { more.wanted = tight }
    }
    // Said by the number at rest, and kept while it is typed in.
    var cut by remember { mutableStateOf(false) }
    val field: @Composable () -> Unit = {
        FieldFrame(
            ringOf(typing.wrong != null || error != null, typing.focused, pointed, dragged != null),
            Modifier.fillMaxWidth().onSizeChanged { width = it.width.coerceAtLeast(1) }.then(if (types) Modifier.asksMenuAround(typing, enters = false) else Modifier.onKeyEvent { event ->
                val at: () -> Unit = when (event.key) {
                    Key.DirectionUp, Key.DirectionRight -> ({ nudge(if (event.isShiftPressed) 10.0 else 1.0) })
                    Key.DirectionDown, Key.DirectionLeft -> ({ nudge(if (event.isShiftPressed) -10.0 else -1.0) })
                    Key.MoveHome -> ({ limits?.let { set(it.min, null) } })
                    Key.MoveEnd -> ({ limits?.let { set(it.max, null) } })
                    else -> return@onKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) at()
                true
            }).then(dragging).then(pressing).then(wheel)
                .then(if (typing.focused || !drags && !(enabled && types)) Modifier else Modifier.pointerHoverIcon(if (drags) Resizes.Across.pointer else PointerIcon.Text, overrideDescendants = false))
                .then(ranged(limits, shown)),
            enabled, axis,
            fill = fill ?: limits?.takeIf { it.fills }?.filled(shown),
            gap = gap, side = side, ground = ground, past = limits?.past(shown) == true, detents = limits?.marks.orEmpty(),
            lead = {
                if (icon != null) Icon(icon, null, size = Ditto.fieldIcon, tint = quiet)
                if (word.isNotEmpty()) Text(word, style = Ditto.type.caption, color = quiet)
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
                        draw = UnitDrawn(if (sum == null) behind else "", quiet, small, units || sum != null),
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        leaves = leaves,
                        onEnter = onEnter,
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
                        onCut = { if (cut != it) cut = it },
                        selection = if (typed == null) null else ({ TextRange(0, it.length) }),
                    )
                    if (short) Text(drawnValue(result), style = style)
                }
                if (result != null && !short) Text(drawnValue("= $result"), Modifier.padding(start = 6.dp), Ditto.type.caption.copy(fontFeatureSettings = "tnum"), quiet)
            }
        }
    }
    WithReason(typing.wrong ?: error, room = false, modifier) {
        // Always in one: the field would lose the keyboard, or the drag, with a tooltip that came or went round it.
        Tooltip(if (short) text else if (cut) text + behind else "") { field() }
    }
}

/** How a number field asks the row it stands in for more room, while what is typed in it is wider than it is. */
@Stable
internal class FieldRoom {
    var wanted by mutableStateOf(false)
}

internal val LocalFieldRoom: ProvidableCompositionLocal<FieldRoom?> = staticCompositionLocalOf { null }

private fun ranged(limits: Limits?, shown: Double?): Modifier =
    if (limits?.fills == true && shown != null) Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo(shown.toFloat(), limits.min.toFloat()..limits.max.toFloat()) } else Modifier

private class Resting(
    val typing: Typing, val name: String, val enabled: Boolean, val ground: Color, val axis: Color, val fill: Float?, val past: Boolean, val side: Dp, val source: MutableInteractionSource?, val pointed: () -> Boolean,
    val dragged: () -> Boolean, val marks: List<Float>,
)

/**
 * A number's field while the keyboard is elsewhere, as one element that draws all of it the way [FieldFrame] would: a panel
 * shows hundreds of them, and every one changes as time or a drag goes on. Cut short, it says its number whole in a tooltip.
 */
@Composable
private fun RestingNumber(text: String, quietly: Boolean, unit: String, units: Boolean, style: TextStyle, look: Resting, modifier: Modifier, pressed: Modifier) {
    val quiet = Ditto.colors.onSurfaceVariant
    val ink = if (quietly) quiet else Ditto.colors.onSurface
    val lines = LocalLines.current ?: rememberLines()
    // Drawn as the text field would, so that nothing moves as the keyboard comes.
    val drawn = UnitDrawn(if (quietly) "" else unit, quiet, style.fontSize * 0.9f, units)
    val whole = remember(text, drawn) { drawn.filter(AnnotatedString(text)).text }
    val unitAt = remember(text, drawn) { if (quietly) null else drawn.unitAt(text) }
    // What stands for a number has no unit, as "Mixed".
    val said = if (quietly) text else text + unit
    var cut by remember { mutableStateOf(false) }
    val measured = look.axis != Color.Unspecified
    val side = look.side
    val field: @Composable (Modifier) -> Unit = { place ->
        Spacer(
            place.fillMaxWidth().keepsPress().then(pressed).then(if (look.source == null) Modifier else Modifier.hoverable(look.source)).engages(look.typing, look.name, look.enabled)
                .semantics { this[SemanticsProperties.Text] = listOf(AnnotatedString(said)) }
                .alpha(if (look.enabled) 1f else OFF).height(Ditto.sizes.control).fieldDrawn(look, Ditto.colors, Ditto.sizes.fieldRadius)
                .padding(start = if (measured) side + 3.dp else side, end = side)
                .wrapContentHeight().numberDrawn(lines, whole, unitAt, ink, style) { if (cut != it) cut = it },
        )
    }
    if (cut) Tooltip(said, modifier) { field(Modifier) } else field(modifier)
}

private fun Modifier.fieldDrawn(look: Resting, colors: DittoColors, radius: Dp): Modifier = drawBehind {
    val round = CornerRadius(radius.toPx())
    drawRoundRect(look.ground, cornerRadius = round)
    val measured = look.axis != Color.Unspecified
    val dragged = look.dragged()
    val pointed = look.pointed()
    if (look.fill != null && look.fill > 0f || measured || look.past) {
        val in2 = 2.dp.toPx()
        val inside = Path().apply { addRoundRect(RoundRect(in2, in2, size.width - in2, size.height - in2, CornerRadius((radius - 2.dp).toPx()))) }
        clipPath(inside) {
            if (look.fill != null && look.fill > 0f) {
                val across = (size.width - 2 * in2) * look.fill.coerceIn(0f, 1f)
                drawRect(colors.fieldFill.copy(alpha = if (dragged) FIELD_FILL_DRAGGED else FIELD_FILL), Offset(in2, in2), Size(across, size.height - 2 * in2))
                val start = 4.dp.toPx()
                if (across > start && !look.past) drawRect(if (pointed || dragged) colors.fieldLineLit else colors.fieldLine, Offset(in2 + start, size.height - 2 * in2), Size(across - start, in2))
            }
            // Under all of it: below a least there is no fill to stand under.
            if (look.past) drawRect(colors.warning, Offset(in2 + 4.dp.toPx(), size.height - 2 * in2), Size(size.width - 2 * in2 - 4.dp.toPx(), in2))
            if (measured) drawRect(look.axis, Offset(in2, in2), Size(3.dp.toPx(), size.height - 2 * in2))
        }
    }
    if (look.marks.isNotEmpty()) drawDetents(look.marks, colors, 2.dp.toPx())
    val line = 1.dp.toPx()
    drawRoundRect(if (dragged) (if (measured) look.axis else colors.primary) else if (pointed) colors.outline else colors.edge, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), CornerRadius(radius.toPx() - line / 2), Stroke(line))
}

/** How far a press goes and is still one: a pen slides a little as it taps, and a finger rolls. */
private fun AwaitPointerEventScope.pressSlop(type: PointerType): Float = when (type) {
    PointerType.Mouse -> 3.dp.toPx()
    PointerType.Stylus, PointerType.Eraser -> 8.dp.toPx()
    else -> viewConfiguration.touchSlop
}

/** The largest 1, 2 or 5 of a power of ten that is no more than [size]. */
private fun roundBelow(size: Double): Double {
    val power = 10.0.pow(floor(log10(size)))
    return NICE.first { it * power <= size * (1 + 1e-9) } * power
}

/** How near a mark a drag holds at it, of the way between two. */
private const val HOLD = 0.15

/** The round numbers of each power of ten, the largest first. */
private val NICE = listOf(5.0, 2.0, 1.0)

/** How far off a fill is still the one its limits make: as far as rounding takes it. */
private const val EVEN = 0.005f

/** What [fieldDrawn] and [FieldFrame] leave free around the fill. */
private val FILL_EDGE = 2.dp

/** The maths number fields under it read, where an app has names or maths of its own. */
public val LocalMaths: ProvidableCompositionLocal<Maths> = staticCompositionLocalOf { Sums() }

@Composable
internal fun drawnValue(text: String): AnnotatedString =
    UnitDrawn("", Ditto.colors.onSurfaceVariant, Ditto.fieldText.fontSize * 0.9f, written = true).filter(AnnotatedString(text)).text

private fun wheelStep(by: Float, more: Boolean, fine: Boolean, nudge: (Double) -> Unit) = nudge((if (by < 0) 1.0 else -1.0) * if (more) 10.0 else if (fine) 0.1 else 1.0)

/** A sum as a drag has it: what it comes to, how it is written, and how much its last number has been changed [by]. */
private class Summed(val value: Double, val text: String, val by: Double)

/** A sum's last number, which dragging changes: with none at the end, it does not drag. The digits of a name are none. */
private val LAST_NUMBER = Regex("(?<![\\p{L}\\d_])(\\d+[.,]?\\d*|[.,]\\d+)(?=\\s*[\\p{L}°%×]*\\s*\\)*\\s*$)")

private fun lastNumber(sum: String): Double? = LAST_NUMBER.find(sum)?.value?.replace(',', '.')?.toDoubleOrNull()

private fun lastNumberChanged(sum: String, by: Double): String {
    val found = LAST_NUMBER.find(sum) ?: return sum
    return sum.replaceRange(found.range, writtenNumber(found.value.replace(',', '.').toDouble() + by, 9))
}
