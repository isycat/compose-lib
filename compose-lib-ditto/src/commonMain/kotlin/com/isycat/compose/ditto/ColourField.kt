package com.isycat.compose.ditto

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/** What a [ColourField] holds. */
public sealed interface Paint {
    public class Solid(public val color: Color) : Paint
    /** No colour at all, where there may be none. */
    public data object None : Paint
    /** The things chosen disagree. */
    public data object Mixed : Paint
}

/**
 * A colour, as a swatch and its value. A press opens the [ColourPicker] beside it, clear of the panel; what changes there
 * shows at once ([onLive]) and is one undo step for each time it is open ([onSet]). [swatches] are the document's own
 * colours. [filled] fills the whole field with the colour, its value on it in black or white, as ditto3D has it.
 */
@Composable
public fun ColourField(
    paint: Paint,
    onSet: (Color) -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    onLive: (Color) -> Unit = {},
    swatches: List<Color> = emptyList(),
    opacity: Boolean = false,
    filled: Boolean = false,
    enabled: Boolean = true,
    /** Picks a colour from the screen, where the program can; its button is left out where it is null. */
    onPipette: (() -> Unit)? = null,
    /** Takes the colour away, where there may be none. */
    onNone: (() -> Unit)? = null,
    /** Gives a first colour where there is none: the field then has a plus, and a press on it does that. */
    onAdd: (() -> Unit)? = null,
    /** What is wrong with the colour though it is kept, as one that can't be printed: a warning sign stands in the field and says it in its tooltip. */
    warning: String = "",
    /** What is written where there is no colour, and on the picker's button for it: “Not set” where one of its surroundings then holds. */
    none: String = Ditto.words.none,
) {
    val adds = onAdd.takeIf { paint == Paint.None }
    val color = (paint as? Paint.Solid)?.color
    val text = when (paint) {
        is Paint.Solid -> hexOf(paint.color, opacity && paint.color.alpha < 1f)
        Paint.None -> none
        Paint.Mixed -> ""
    }
    RowValue(text.takeIf { paint != Paint.Mixed }) { typed ->
        val read = colourOf(typed)?.let { if (opacity) it else it.copy(alpha = 1f) }
        if (!enabled) null else if (read != null) ({ onSet(read) }) else onNone?.takeIf { typed.trim() == none }
    }
    PressedField(
        name, text, modifier, enabled, null,
        picture = if (paint == Paint.Mixed || filled) null else ({ Swatch(color, 16.dp, asked = adds != null) }),
        ground = if (filled) color else null,
        trail = {
            if (warning.isNotEmpty()) Tooltip(warning) { Icon(DittoIcons.Warning, warning, size = if (Ditto.touch) 20.dp else 14.dp, tint = if (!filled || color == null) Ditto.colors.warning else if (color.luminance() > 0.35f) Color.Black else Color.White) }
            if (adds != null) Icon(DittoIcons.Add, null, size = if (Ditto.touch) 20.dp else 14.dp)
        },
        unset = paint == Paint.None, side = Side.Left, gap = 10, arrow = color != null, onPress = adds,
    ) { _, _ ->
        val picks = remember { Picks<Color?>(color) { one, other -> one == other || one != null && other != null && near(one, other) } }
        picks.follow(color)
        DisposableEffect(Unit) { onDispose { picks.last?.let(onSet) } }
        FloatingContent {
            Picker(
                picks.last ?: color ?: Color.White,
                {
                    picks.give(it)
                    onLive(it)
                },
                Modifier.floating(Floating.Panel).padding(12.dp), swatches, opacity, onPipette, onNone, null, {}, {}, none,
            ) {}
        }
    }
}

/**
 * A [ColourField] whose colour may be brighter than white: it then shows as the colour and its strength, “#FF8000 ×4”, and
 * the picker has its intensity. [linear] says that its numbers are amounts of light, as in a [LightColourField]. Null is
 * things chosen that disagree.
 */
@Composable
public fun ColourField(
    colour: LightColour?, onSet: (LightColour) -> Unit, name: String, modifier: Modifier = Modifier, onLive: (LightColour) -> Unit = {}, linear: Boolean = false, swatches: List<Color> = emptyList(),
    opacity: Boolean = false, enabled: Boolean = true, onPipette: (() -> Unit)? = null,
) {
    RowValue(colour?.written(linear, opacity)) { typed -> LightColour.read(typed, linear)?.takeIf { enabled }?.let { { onSet(if (opacity) it else it.copy(alpha = colour?.alpha ?: 1f)) } } }
    PressedField(
        name, colour?.written(linear, opacity).orEmpty(), modifier, enabled, null, picture = colour?.let { { Swatch(it.drawn(linear), 16.dp) } }, side = Side.Left, gap = 10, arrow = colour != null,
    ) { _, _ -> LightPicker(colour ?: LightColour(1f, 1f, 1f), onSet, onLive, linear, swatches, opacity, onPipette) }
}

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun ColourField(
    paint: Paint, onSet: (Color) -> Unit, name: String, modifier: Modifier = Modifier, onLive: (Color) -> Unit = {}, swatches: List<Color> = emptyList(), opacity: Boolean = false,
    filled: Boolean = false, enabled: Boolean = true, onPipette: (() -> Unit)? = null, onNone: (() -> Unit)? = null,
): Unit = ColourField(paint, onSet, name, modifier, onLive, swatches, opacity, filled, enabled, onPipette, onNone, null)

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun ColourField(
    paint: Paint, onSet: (Color) -> Unit, name: String, modifier: Modifier = Modifier, onLive: (Color) -> Unit = {}, swatches: List<Color> = emptyList(), opacity: Boolean = false,
    filled: Boolean = false, enabled: Boolean = true, onPipette: (() -> Unit)? = null, onNone: (() -> Unit)? = null, onAdd: (() -> Unit)? = null,
): Unit = ColourField(paint, onSet, name, modifier, onLive, swatches, opacity, filled, enabled, onPipette, onNone, onAdd, "")

@Deprecated("Kept for programs built against 1.0.17", level = DeprecationLevel.HIDDEN)
@Composable
public fun ColourField(
    paint: Paint, onSet: (Color) -> Unit, name: String, modifier: Modifier = Modifier, onLive: (Color) -> Unit = {}, swatches: List<Color> = emptyList(), opacity: Boolean = false,
    filled: Boolean = false, enabled: Boolean = true, onPipette: (() -> Unit)? = null, onNone: (() -> Unit)? = null, onAdd: (() -> Unit)? = null, warning: String = "",
): Unit = ColourField(paint, onSet, name, modifier, onLive, swatches, opacity, filled, enabled, onPipette, onNone, onAdd, warning, Ditto.words.none)

/** The colour of a light: how much of each there is, which is more than 1 where it glows, and how opaque it is. */
public data class LightColour(val red: Float, val green: Float, val blue: Float, val alpha: Float = 1f) {
    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public constructor(red: Float, green: Float, blue: Float) : this(red, green, blue, 1f)

    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public fun copy(red: Float = this.red, green: Float = this.green, blue: Float = this.blue): LightColour = LightColour(red, green, blue, alpha)

    /** What the strongest of them is over 1, else 1. */
    internal val peak: Float get() = maxOf(red, green, blue, 1f)

    /** As it is drawn, no brighter than a screen is. */
    internal fun drawn(linear: Boolean): Color {
        val (r, g, b) = listOf(red, green, blue).map { (it / peak).coerceIn(0f, 1f) }
        return if (linear) Color(r, g, b, alpha, ColorSpaces.LinearSrgb).convert(ColorSpaces.Srgb) else Color(r, g, b, alpha)
    }

    /** As a colour's code, and over 1 how many times as strong. */
    internal fun written(linear: Boolean, opacity: Boolean): String = hexOf(drawn(linear), opacity && alpha < 1f) + if (peak > 1f) " ×${writtenNumber(peak.toDouble(), 2)}" else ""

    internal companion object {
        fun of(color: Color, linear: Boolean, peak: Float = 1f): LightColour {
            val own = if (linear) color.convert(ColorSpaces.LinearSrgb) else color
            return LightColour(own.red * peak, own.green * peak, own.blue * peak, own.alpha)
        }

        /** Three numbers, one for all three, or a colour as a [ColourField] takes it. */
        fun typed(text: String, linear: Boolean): LightColour? {
            val one = text.trim().takeIf { it.length < 6 }?.let(::amount)
            return if (one != null) LightColour(one, one, one) else read(text, linear)
        }

        /** A colour as a [ColourField] takes it, with how many times as strong it is behind a cross where it says so; or [numbers]. */
        fun read(text: String, linear: Boolean): LightColour? {
            numbers(text)?.let { return it }
            val strength = STRENGTH.find(text)
            val times = if (strength == null) 1f else amount(strength.groupValues[1]) ?: return null
            return colourOf(if (strength == null) text else text.take(strength.range.first))?.let { of(it, linear, times) }
        }

        private val STRENGTH = Regex("\\s*[×x*]\\s*([0-9.]+)\\s*$")

        /** Three numbers, and how opaque it is where there is a fourth. */
        fun numbers(text: String): LightColour? {
            val parts = text.split(',', ' ', ';').filter { it.isNotBlank() }.map { amount(it) ?: return null }
            return if (parts.size !in 3..4) null else LightColour(parts[0], parts[1], parts[2], parts.getOrElse(3) { 1f }.coerceAtMost(1f))
        }

        private fun amount(text: String) = text.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 }
    }
}

/**
 * The colour of a light, or of anything given by three numbers: a swatch that opens the [ColourPicker], and the numbers to
 * type, which may be above 1. The picker changes the colour and leaves how bright it is. [linear] says that they are
 * amounts of light, and not the numbers of a colour as a screen has it. With [opacity] it may let light through: a fourth
 * number says how opaque it is, where it is not wholly.
 */
@Composable
public fun LightColourField(
    colour: LightColour, onSet: (LightColour) -> Unit, name: String, modifier: Modifier = Modifier, onLive: (LightColour) -> Unit = {}, linear: Boolean = false, swatches: List<Color> = emptyList(),
    enabled: Boolean = true, decimals: Int = 2, /** Picks a colour from the screen, where the program can. */ onPipette: (() -> Unit)? = null,
    opacity: Boolean = false,
) {
    val no = Ditto.words.notALight
    // How opaque it is stays as it is where that can't be set.
    val set = { to: LightColour -> onSet(if (opacity) to else to.copy(alpha = colour.alpha)) }
    val live = { to: LightColour -> onLive(if (opacity) to else to.copy(alpha = colour.alpha)) }
    Field(
        listOfNotNull(colour.red, colour.green, colour.blue, colour.alpha.takeIf { opacity && it < 1f }).joinToString(", ") { writtenNumber(it.toDouble(), decimals) }, { LightColour.typed(it, linear)?.let(set) }, name, modifier, enabled = enabled,
        check = { if (LightColour.typed(it, linear) == null) Refusal(no, true) else null },
        lead = { LightSwatch(colour, set, name, live, linear, swatches, enabled, opacity, onPipette) },
    )
}

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun LightColourField(
    colour: LightColour, onSet: (LightColour) -> Unit, name: String, modifier: Modifier = Modifier, onLive: (LightColour) -> Unit = {}, linear: Boolean = false, swatches: List<Color> = emptyList(),
    enabled: Boolean = true, decimals: Int = 2, onPipette: (() -> Unit)? = null,
): Unit = LightColourField(colour, onSet, name, modifier, onLive, linear, swatches, enabled, decimals, onPipette, false)

/**
 * A colour as its swatch alone, for where a whole field has no room, as a row of a [NodeCard]. A press opens the picker a
 * [ColourField] of a [LightColour] opens, with its intensity; its value shows as the pointer rests on it. What changes
 * there shows at once ([onLive]) and is one undo step for each time it is open ([onSet]). [linear] says that its numbers
 * are amounts of light.
 */
@Composable
public fun ColourSwatch(
    colour: LightColour, onSet: (LightColour) -> Unit, name: String, modifier: Modifier = Modifier, onLive: (LightColour) -> Unit = {}, linear: Boolean = false, swatches: List<Color> = emptyList(),
    opacity: Boolean = false, enabled: Boolean = true, onPipette: (() -> Unit)? = null,
): Unit = Tooltip(colour.written(linear, opacity), modifier) { LightSwatch(colour, onSet, name, onLive, linear, swatches, enabled, opacity, onPipette) }

@Composable
private fun LightSwatch(colour: LightColour, onSet: (LightColour) -> Unit, name: String, onLive: (LightColour) -> Unit, linear: Boolean, swatches: List<Color>, enabled: Boolean, opacity: Boolean, onPipette: (() -> Unit)?) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(4.dp)
    val away = with(LocalDensity.current) { 10.dp.roundToPx() }
    val panel = LocalPanelAround.current
    Box {
        Swatch(colour.drawn(linear), 16.dp, Modifier.semantics { contentDescription = name }.pressable(shape, enabled, Role.DropdownList) { open = true })
        if (open) Layer(remember(away, panel) { Beside(Side.Left, Along.Start, away, clear = panel) }, { open = false }, focusable = true) {
            LightPicker(colour, onSet, onLive, linear, swatches, opacity, onPipette)
        }
    }
}

/**
 * What was picked since a picker opened, over a program's value that may follow each pick at once, late, rounded, or only
 * as the picker closes. Where the value becomes anything else, as by an undo, the picks are over and the value counts.
 */
private class Picks<T>(private var value: T, private val near: (T, T) -> Boolean) {
    var last: T? by mutableStateOf(null)
        private set
    private var from = value
    private val given = mutableSetOf<T>()

    fun give(to: T) {
        last = to
        given += to
    }

    /** Hears the program's value, and says whether it ended the picks. */
    fun follow(now: T): Boolean {
        if (now == value) return false
        value = now
        val picked = last
        if (picked != null && (near(now, picked) || now != from && given.any { near(now, it) })) return false
        last = null
        from = now
        given.clear()
        return true
    }
}

/** The same but for a program's rounding. */
private fun near(one: Color, other: Color): Boolean =
    abs(one.red - other.red) < 0.006f && abs(one.green - other.green) < 0.006f && abs(one.blue - other.blue) < 0.006f && abs(one.alpha - other.alpha) < 0.006f

private fun near(one: LightColour, other: LightColour): Boolean {
    val most = 0.006f * maxOf(one.peak, other.peak)
    return abs(one.red - other.red) < most && abs(one.green - other.green) < most && abs(one.blue - other.blue) < most && abs(one.alpha - other.alpha) < 0.006f
}

/** The [ColourPicker] of a light, with how strong it is. What is set in it is one undo step for each time it is open. */
@Composable
internal fun LightPicker(colour: LightColour, onSet: (LightColour) -> Unit, onLive: (LightColour) -> Unit, linear: Boolean, swatches: List<Color>, opacity: Boolean, onPipette: (() -> Unit)?) {
    val picks = remember { Picks(colour, ::near) }
    // Held apart, so that a darker colour picked leaves the strength where it was set.
    var picked by remember { mutableStateOf<Color?>(null) }
    var strength by remember { mutableStateOf(colour.peak) }
    if (picks.follow(colour)) {
        picked = null
        strength = colour.peak
    }
    DisposableEffect(Unit) { onDispose { picks.last?.let(onSet) } }
    fun change(to: LightColour, color: Color = to.drawn(linear), times: Float = to.peak) {
        val alpha = if (opacity) to.alpha else colour.alpha
        picked = color.copy(alpha = alpha)
        strength = times
        to.copy(alpha = alpha).let {
            picks.give(it)
            onLive(it)
        }
    }
    val color = picked ?: colour.drawn(linear)
    FloatingContent {
        Picker(
            color, { change(LightColour.of(it, linear, strength), it, strength) }, Modifier.floating(Floating.Panel).padding(12.dp), swatches, opacity, onPipette, null,
            { typed ->
                // A code alone changes the colour, as the square does, and leaves how strong it is.
                val code = colourOf(typed)
                if (code != null) ({ change(LightColour.of(code, linear, strength), code, strength) }) else LightColour.read(typed, linear)?.let { { change(it) } }
            },
        ) {
            val set = { to: Double -> change(LightColour.of(color, linear, to.toFloat()), color, to.toFloat()) }
            PropertyRow(Ditto.words.intensity) { NumberField(strength.toDouble(), set, Ditto.words.intensity, Modifier.weight(1f), onLive = set, limits = Limits(1.0, 100.0, soft = true, fills = false), decimals = 2) }
        }
    }
}

/** [color] on a small square, over a checker where it lets light through; null is no colour: a line across, or a dashed edge where one is to be [asked] for. */
@Composable
internal fun Swatch(color: Color?, size: Dp, modifier: Modifier = Modifier, asked: Boolean = false) {
    val line = Ditto.colors.outline
    val shape = RoundedCornerShape(4.dp)
    Spacer(
        modifier.size(size).clip(shape).drawBehind {
            if (color == null && !asked) return@drawBehind drawLine(line, Offset(this.size.width, 0f), Offset(0f, this.size.height), 1.5.dp.toPx())
            if (color == null) {
                val edge = 1.5.dp.toPx()
                val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx()))
                return@drawBehind drawRoundRect(line, Offset(edge / 2, edge / 2), Size(this.size.width - edge, this.size.height - edge), CornerRadius(4.dp.toPx() - edge / 2), Stroke(edge, pathEffect = dash))
            }
            if (color.alpha < 1f) checker(4.dp.toPx())
            drawRect(color)
        }.then(if (color == null && asked) Modifier else Modifier.insideLine(1.dp, if (color == null) line else Ditto.colors.edge, shape)),
    )
}

/** One colour among others to choose, called [name], with a line round the one [chosen]. */
@Composable
public fun SwatchButton(color: Color, chosen: Boolean, onChoose: () -> Unit, name: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Tooltip(name, modifier) {
        Box(
            Modifier.size(24.dp).semantics { contentDescription = name }.then(if (chosen) Modifier.insideLine(2.dp, Ditto.colors.primary, shape) else Modifier)
                .choosable(shape, chosen, onClick = onChoose),
            Alignment.Center,
        ) { Swatch(color, 16.dp) }
    }
}

private fun DrawScope.checker(cell: Float) {
    drawRect(Color.White)
    var y = 0
    while (y * cell < size.height) {
        var x = y % 2
        while (x * cell < size.width) {
            drawRect(Color(0xFFBDBDBD), Offset(x * cell, y * cell), Size(cell, cell))
            x += 2
        }
        y++
    }
}

/**
 * The square of strength and light, the bar of hues, and the value to type: the one colour picker, laid open only in
 * what a [ColourField] opens or a panel of its own. [onLive] hears every change. [onStart] comes before the first of a
 * change made in one go, as a drag over the square or a colour typed, and [onEnd] after its last, so that a program can make each one step.
 */
@Composable
public fun ColourPicker(
    color: Color, onLive: (Color) -> Unit, modifier: Modifier = Modifier, swatches: List<Color> = emptyList(), opacity: Boolean = false, onPipette: (() -> Unit)? = null, onNone: (() -> Unit)? = null,
    onStart: () -> Unit = {}, onEnd: () -> Unit = {},
): Unit = Picker(color, onLive, modifier, swatches, opacity, onPipette, onNone, null, onStart, onEnd) {}

@Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
@Composable
public fun ColourPicker(
    color: Color, onLive: (Color) -> Unit, modifier: Modifier = Modifier, swatches: List<Color> = emptyList(), opacity: Boolean = false, onPipette: (() -> Unit)? = null, onNone: (() -> Unit)? = null,
): Unit = ColourPicker(color, onLive, modifier, swatches, opacity, onPipette, onNone, {}, {})

/** [ColourPicker], with what a program's field [reads] besides of what is typed for a colour, as what then sets it, and [more] under the value. */
@Composable
private fun Picker(
    color: Color, onLive: (Color) -> Unit, modifier: Modifier, swatches: List<Color>, opacity: Boolean, onPipette: (() -> Unit)?, onNone: (() -> Unit)?, reads: ((String) -> (() -> Unit)?)?,
    onStart: () -> Unit = {}, onEnd: () -> Unit = {}, none: String = Ditto.words.none, more: @Composable ColumnScope.() -> Unit,
) {
    // Held as hue, strength and light, so a grey keeps the hue it was made from.
    var held by remember { mutableStateOf(Hsv.of(color)) }
    if (held.color(color.alpha).toArgb() != color.toArgb()) held = Hsv.of(color, held)
    val started by rememberUpdatedState(onStart)
    val ended by rememberUpdatedState(onEnd)
    val changing = remember { booleanArrayOf(false) }
    fun begin() {
        if (changing[0]) return
        changing[0] = true
        started()
    }
    fun end() {
        if (!changing[0]) return
        changing[0] = false
        ended()
    }
    DisposableEffect(Unit) { onDispose { end() } }
    fun change(to: Hsv, alpha: Float = color.alpha) {
        begin()
        held = to
        onLive(to.color(alpha))
    }
    fun once(to: Hsv, alpha: Float = color.alpha) {
        change(to, alpha)
        end()
    }
    val start = {
        val (was, alpha) = held to color.alpha
        { change(was, alpha) }
    }
    var way by remember { mutableStateOf(0) }
    Column(modifier.width(216.dp), Arrangement.spacedBy(6.dp)) {
        Pad(Ditto.words.brightness, Modifier.fillMaxWidth().height(96.dp), RoundedCornerShape(4.dp), start, { end() }, { x, y -> change(held.copy(strength = x, light = 1 - y)) }, {
            once(held.copy(strength = (held.strength + it.x * 0.01f).coerceIn(0f, 1f), light = (held.light - it.y * 0.01f).coerceIn(0f, 1f)))
        }) {
            drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(held.hue, 1f, 1f))))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            val at = Offset(size.width * held.strength, size.height * (1 - held.light))
            drawCircle(Color.Black, 8.5.dp.toPx(), at, style = Stroke(1.dp.toPx()))
            drawCircle(held.color(1f), 7.dp.toPx(), at)
            drawCircle(Color.White, 7.dp.toPx(), at, style = Stroke(2.dp.toPx()))
        }
        Pad(Ditto.words.hue, Modifier.fillMaxWidth().height(12.dp), CircleShape, start, { end() }, { x, _ -> change(held.copy(hue = x * 360)) }, { once(held.copy(hue = (held.hue + it.x * 3.6f).coerceIn(0f, 360f))) }) {
            drawRect(Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360, 1f, 1f) }))
            mark(held.hue / 360)
        }
        if (opacity) Pad(Ditto.words.opacity, Modifier.fillMaxWidth().height(12.dp), CircleShape, start, { end() }, { x, _ -> change(held, x) }, { once(held, (color.alpha + it.x * 0.01f).coerceIn(0f, 1f)) }) {
            checker(4.dp.toPx())
            drawRect(Brush.horizontalGradient(listOf(held.color(0f), held.color(1f))))
            mark(color.alpha)
        }
        SegmentedChoice(listOf(Choice(0, "Hex"), Choice(1, "RGB"), Choice(2, "HSV")), way, { way = it })
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            if (way == 0) {
                val no = if (reads == null) Ditto.words.notAColour else Ditto.words.notALight
                // A change to hear, or null where it is no colour.
                fun read(typed: String): (() -> Unit)? = if (reads != null) reads(typed) else colourOf(typed)?.let { to -> { once(Hsv.of(to, held), to.alpha) } }
                Field(hexOf(color, opacity), { read(it)?.invoke() }, "Hex", Modifier.weight(1f), check = { if (read(it) == null) Refusal(no, reads != null || it.length < 7) else null })
            } else {
                val argb = color.toArgb()
                val parts = if (way == 1) listOf("R" to (argb shr 16 and 255), "G" to (argb shr 8 and 255), "B" to (argb and 255))
                else listOf("H" to held.hue.roundToInt(), "S" to (held.strength * 100).roundToInt(), "V" to (held.light * 100).roundToInt())
                parts.forEachIndexed { at, (letter, value) ->
                    val most = if (way == 1) 255.0 else if (at == 0) 360.0 else 100.0
                    val set = { to: Double ->
                        val now = parts.map { it.second }.toMutableList().also { it[at] = to.roundToInt() }
                        if (way == 1) change(Hsv.of(Color(now[0], now[1], now[2]), held)) else change(Hsv(now[0].toFloat(), now[1] / 100f, now[2] / 100f))
                    }
                    val keep = { to: Double ->
                        set(to)
                        end()
                    }
                    NumberField(value.toDouble(), keep, letter, Modifier.weight(1f), onLive = set, limits = Limits(0.0, most), decimals = 0, onBack = { end() })
                }
            }
            if (onPipette != null) IconButton(DittoIcons.Colorize, Ditto.words.pickFromScreen, onPipette)
        }
        more()
        if (swatches.isNotEmpty() || onNone != null) FlowRow(Modifier.padding(top = 2.dp), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(6.dp)) {
            if (onNone != null) Tooltip(none) { Swatch(null, 20.dp, Modifier.pressable(RoundedCornerShape(4.dp), onClick = onNone)) }
            swatches.forEach { swatch -> Tooltip(hexOf(swatch, swatch.alpha < 1f)) { Swatch(swatch, 20.dp, Modifier.pressable(RoundedCornerShape(4.dp)) { once(Hsv.of(swatch, held), swatch.alpha) }) } }
        }
    }
}

private fun DrawScope.mark(share: Float) {
    val x = (size.width * share).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
    drawCircle(Color.White, 5.dp.toPx(), Offset(x, size.height / 2), style = Stroke(2.dp.toPx()))
}

/** Something dragged about in: [onMove] hears where the pointer is, 0 to 1 each way, and [onStep] the arrows, ten at a time with Shift. [start]
 * comes first, and gives what puts all back where the drag turns out to be for what is around. [end] comes last. */
@Composable
private fun Pad(name: String, modifier: Modifier, shape: Shape, start: () -> () -> Unit, end: () -> Unit, onMove: (Float, Float) -> Unit, onStep: (Offset) -> Unit, draw: DrawScope.() -> Unit) {
    val move by rememberUpdatedState(onMove)
    val begin by rememberUpdatedState(start)
    val done by rememberUpdatedState(end)
    val source = remember { MutableInteractionSource() }
    Canvas(
        modifier.keepsPress().focusRing(shape, source).semantics { contentDescription = name }.onKeyEvent {
            val by = when (it.key) {
                Key.DirectionLeft -> Offset(-1f, 0f)
                Key.DirectionRight -> Offset(1f, 0f)
                Key.DirectionUp -> Offset(0f, -1f)
                Key.DirectionDown -> Offset(0f, 1f)
                else -> return@onKeyEvent false
            }
            if (it.type == KeyEventType.KeyDown) onStep(if (it.isShiftPressed) by * 10f else by)
            true
        }.focusable(true, source).pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                fun at(place: Offset) = move((place.x / size.width).coerceIn(0f, 1f), (place.y / size.height).coerceIn(0f, 1f))
                down.consume()
                val back = begin()
                at(down.position)
                val whole = drag(down.id) {
                    it.consume()
                    at(it.position)
                }
                if (!whole) back()
                done()
            }
        },
    ) {
        val clip = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@Canvas)) }
        // The ground is cut to its shape, the mark on it is not.
        clipPath(clip) { draw() }
    }
}

/** Hue 0 to 360, strength and light 0 to 1. */
internal data class Hsv(val hue: Float, val strength: Float, val light: Float) {
    fun color(alpha: Float): Color = Color.hsv(hue.coerceIn(0f, 360f), strength, light, alpha)

    companion object {
        /** [color], with the hue and strength of [before] where it has none of its own to tell. */
        fun of(color: Color, before: Hsv? = null): Hsv {
            val most = maxOf(color.red, color.green, color.blue)
            val spread = most - minOf(color.red, color.green, color.blue)
            val hue = when {
                spread < 0.002f -> before?.hue ?: 0f
                most == color.red -> ((color.green - color.blue) / spread * 60 + 360) % 360
                most == color.green -> (color.blue - color.red) / spread * 60 + 120
                else -> (color.red - color.green) / spread * 60 + 240
            }
            return Hsv(hue, if (most == 0f) before?.strength ?: 0f else spread / most, most)
        }
    }
}

/** `#RRGGBB`, with the opacity last where it is asked for: `#RRGGBBAA`. */
internal fun hexOf(color: Color, opacity: Boolean = false): String {
    val argb = color.toArgb()
    fun two(part: Int) = (part and 255).toString(16).padStart(2, '0').uppercase()
    return "#" + two(argb shr 16) + two(argb shr 8) + two(argb) + if (opacity) two(argb ushr 24) else ""
}

/** A colour as typed: `#RGB`, `#RRGGBB`, `#RRGGBBAA` with or without the sign, `rgb(217, 122, 53)`, or one of the plain names. */
internal fun colourOf(typed: String): Color? {
    val text = typed.trim().lowercase()
    NAMED[text]?.let { return Color(0xFF000000 or it) }
    Regex("rgba?\\(([^)]*)\\)").matchEntire(text)?.let { found ->
        val parts = found.groupValues[1].split(',', ' ', '/').filter { it.isNotBlank() }.map { it.toFloatOrNull() ?: return null }
        if (parts.size !in 3..4 || parts.take(3).any { it !in 0f..255f }) return null
        return Color(parts[0] / 255, parts[1] / 255, parts[2] / 255, parts.getOrElse(3) { 1f }.coerceIn(0f, 1f))
    }
    val hex = text.removePrefix("#")
    if (hex.any { it !in "0123456789abcdef" }) return null
    val full = if (hex.length in 3..4) hex.map { "$it$it" }.joinToString("") else hex
    val number = full.toLongOrNull(16) ?: return null
    return when (full.length) {
        6 -> Color(0xFF000000 or number)
        8 -> Color((number and 255 shl 24) or (number ushr 8))
        else -> null
    }
}

private val NAMED: Map<String, Long> = mapOf(
    "black" to 0x000000, "white" to 0xFFFFFF, "red" to 0xFF0000, "green" to 0x008000, "blue" to 0x0000FF, "yellow" to 0xFFFF00, "cyan" to 0x00FFFF, "magenta" to 0xFF00FF,
    "orange" to 0xFFA500, "purple" to 0x800080, "pink" to 0xFFC0CB, "brown" to 0xA52A2A, "grey" to 0x808080, "gray" to 0x808080, "silver" to 0xC0C0C0, "gold" to 0xFFD700,
    "navy" to 0x000080, "teal" to 0x008080, "olive" to 0x808000, "maroon" to 0x800000, "lime" to 0x00FF00,
)
