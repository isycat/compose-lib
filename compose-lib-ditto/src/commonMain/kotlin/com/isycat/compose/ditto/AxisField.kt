package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One of the numbers of an [AxisField], a [PairField] or a [TripleField]; see [NumberField], which each of them is. */
public class Part(
    public val value: Double?,
    public val onSet: (Double) -> Unit,
    public val onLive: (Double) -> Unit = {},
    public val sum: String? = null,
    public val onSum: ((String?) -> Unit)? = null,
    public val limits: Limits? = null,
    public val error: String? = null,
    /** Hears that a change shown live was thought better of, once the first value is back. */
    public val onBack: () -> Unit = {},
) {
    @Deprecated("Kept for programs built against 1.0.30", level = DeprecationLevel.HIDDEN)
    public constructor(
        value: Double?, onSet: (Double) -> Unit, onLive: (Double) -> Unit = {}, sum: String? = null, onSum: ((String?) -> Unit)? = null, limits: Limits? = null, error: String? = null,
    ) : this(value, onSet, onLive, sum, onSum, limits, error, {})
}

/**
 * A point, a turn, a size or a direction: [x], [y] and [z] in one row behind the [name], each known by the colour of its
 * left edge alone. They stand in the column of the other rows' values, as a [PairField]'s do, or go under the name. A press on the name unfolds a
 * row for each in that column, the first on the name's own row and the others under it, and another folds it again. [changed] and [onBack] are as a [PropertyRow]'s.
 */
@Composable
public fun AxisField(
    name: String, x: Part, y: Part, z: Part, modifier: Modifier = Modifier, unit: Measure? = null, step: Double = 1.0, decimals: Int = 2, written: Boolean = false, enabled: Boolean = true,
    changed: String? = null, onBack: () -> Unit = {},
) {
    AxisField(name, modifier, changed, onBack) { axis, place ->
        val part = when (axis) {
            Axis.X -> x
            Axis.Y -> y
            Axis.Z -> z
        }
        NumberField(part.value, part.onSet, "$name ${axis.name}", place, unit, part.onLive, part.limits, step, decimals, part.sum, part.onSum, written, axis = axis.color(), enabled = enabled, error = part.error, onBack = part.onBack)
    }
}

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun AxisField(
    name: String, x: Part, y: Part, z: Part, modifier: Modifier = Modifier, unit: Measure? = null, step: Double = 1.0, decimals: Int = 2, written: Boolean = false, enabled: Boolean = true,
): Unit = AxisField(name, x, y, z, modifier, unit, step, decimals, written, enabled, null)

/**
 * An [AxisField] of fields that the program makes itself, as where each keeps steps of its own to undo: [field] is given its
 * axis, whose colour ([Axis.color]) its left edge takes, and the place that it must take. [changed], [onBack], [label] and [tip] are as a [PropertyRow]'s.
 */
@Composable
public fun AxisField(
    name: String, modifier: Modifier = Modifier, changed: String? = null, onBack: () -> Unit = {}, label: Modifier = Modifier, tip: String = "", field: @Composable (axis: Axis, place: Modifier) -> Unit,
): Unit = Folding(name, Axis.entries, modifier, changed, onBack, label, tip, field)

/** An [AxisField] of only some [axes], as the X and Y of a stick or of a place on a picture. */
@Composable
public fun AxisField(
    name: String, axes: List<Axis>, modifier: Modifier = Modifier, changed: String? = null, onBack: () -> Unit = {}, label: Modifier = Modifier, tip: String = "", field: @Composable (axis: Axis, place: Modifier) -> Unit,
): Unit = Folding(name, axes, modifier, changed, onBack, label, tip, field)

/** An [AxisField] of [x] and [y] alone. */
@Composable
public fun AxisField(
    name: String, x: Part, y: Part, modifier: Modifier = Modifier, unit: Measure? = null, step: Double = 1.0, decimals: Int = 2, written: Boolean = false, enabled: Boolean = true,
    changed: String? = null, onBack: () -> Unit = {},
) {
    AxisField(name, listOf(Axis.X, Axis.Y), modifier, changed, onBack) { axis, place ->
        val part = if (axis == Axis.X) x else y
        NumberField(part.value, part.onSet, "$name ${axis.name}", place, unit, part.onLive, part.limits, step, decimals, part.sum, part.onSum, written, axis = axis.color(), enabled = enabled, error = part.error, onBack = part.onBack)
    }
}

/**
 * Two numbers that belong together but have no axis: U and V, width and height. Small grey letters ([words]) mark them.
 * [linked], where they can keep their proportions, says whether they do. Both are
 * as wide as each other and fill the column of the other rows' values, or each is as wide as its number asks. Only where
 * that column is too narrow for both do they go on the line under the name, with the link at the end of the name's own line.
 */
@Composable
public fun PairField(
    name: String, words: Pair<String, String>, first: Part, second: Part, modifier: Modifier = Modifier, unit: Measure? = null, step: Double = 1.0, decimals: Int = 2, written: Boolean = false,
    enabled: Boolean = true, linked: Boolean? = null, onLinked: (Boolean) -> Unit = {},
) {
    val field: @Composable (Int, Modifier) -> Unit = { at, place ->
        val part = if (at == 0) first else second
        val word = if (at == 0) words.first else words.second
        NumberField(part.value, part.onSet, "$name $word", place, unit, part.onLive, part.limits, step, decimals, part.sum, part.onSum, written, word = word, enabled = enabled, error = part.error, onBack = part.onBack)
    }
    val link: @Composable () -> Unit = {
        if (linked != null) IconButton(
            if (linked) DittoIcons.Link else DittoIcons.LinkOff, if (linked) Ditto.words.proportionsKept else Ditto.words.keepProportions, { onLinked(!linked) }, size = IconSize.Small, on = linked, enabled = enabled,
        )
    }
    // By touch the name stands above them anyway.
    if (Ditto.touch) PropertyRow(name, modifier) {
        repeat(2) { field(it, Modifier.weight(1f)) }
        link()
    } else DittoSized(DittoSizes.Compact) { WithRowValues { values ->
        val label: @Composable () -> Unit = { Box(Modifier.height(Ditto.sizes.control).padding(end = 6.dp), Alignment.CenterStart) { RowMenu(values, Modifier, null, "", {}, null) { RowName(name, modifier = it) } } }
        // Its link too, 20 wide and 6 from it.
        ColumnName(name, values = PAIRED * 2 + BETWEEN + if (linked == null) 0.dp else 26.dp)
        Alike(label, 2, modifier, if (linked == null) null else ({ Box(Modifier.height(Ditto.sizes.control), Alignment.Center) { link() } })) { field(it, Modifier) }
    } }
}

/**
 * Three numbers that belong together but have no axis: width, height and depth. Small grey letters ([words]) mark them, and
 * they stand closer than others do. They take their room beside the [name] as a [PairField]'s do.
 */
@Composable
public fun TripleField(
    name: String, words: Triple<String, String, String>, first: Part, second: Part, third: Part, modifier: Modifier = Modifier, unit: Measure? = null, step: Double = 1.0, decimals: Int = 2, written: Boolean = false,
    enabled: Boolean = true,
): Unit = DittoSized(DittoSizes.Compact) { WithRowValues { values ->
    val label: @Composable () -> Unit = {
        Box(Modifier.height(Ditto.sizes.control).padding(end = 4.dp), Alignment.CenterStart) { RowMenu(values, Modifier, null, "", {}, null) { RowName(name, modifier = it) } }
    }
    ColumnName(name, values = LETTERED * 3 + BETWEEN * 2)
    Alike(label, 3, modifier, null) { at ->
        val part = listOf(first, second, third)[at]
        val word = words.toList()[at]
        NumberBox(
            rememberTyping(), part.value, part.onSet, "$name $word", Modifier, unit, part.onLive, part.limits, step, decimals, part.sum, part.onSum, written, LocalMaths.current, Color.Unspecified, word,
            placeholder = "", steppers = false, enabled = enabled, error = part.error, gap = 4.dp, side = 6.dp, onBack = part.onBack,
        )
    }
} }

/** A least and a most in one row, named Range: either may be null, and then reads “min” or “max”. A blank takes it away. */
@Composable
public fun RangeField(
    min: Double?, max: Double?, onMin: (Double?) -> Unit, onMax: (Double?) -> Unit, modifier: Modifier = Modifier, name: String = Ditto.words.range, unit: Measure? = null, step: Double = 1.0, decimals: Int = 2, enabled: Boolean = true,
) {
    PropertyRow(name, modifier) {
        NumberField(min, onMin, "$name ${Ditto.words.min}", Modifier.weight(1f), unit, step = step, decimals = decimals, placeholder = Ditto.words.min, enabled = enabled, onBlank = { onMin(null) })
        NumberField(max, onMax, "$name ${Ditto.words.max}", Modifier.weight(1f), unit, step = step, decimals = decimals, placeholder = Ditto.words.max, enabled = enabled, onBlank = { onMax(null) })
    }
}

@Composable
private fun Folding(name: String, axes: List<Axis>, modifier: Modifier, changed: String?, onBack: () -> Unit, heading: Modifier, tip: String, field: @Composable (Axis, Modifier) -> Unit) = DittoSized(DittoSizes.Compact) { WithRowValues { values ->
    var open by rememberSaveable(name) { mutableStateOf(false) }
    val height = Ditto.sizes.control
    var cut by remember { mutableStateOf(false) }
    // The arrow and what is around it.
    ColumnName(name, 13.dp, THREE * axes.size + BETWEEN * (axes.size - 1))
    // Tab goes from number to number, past the name: unfolding only lays them out in another way.
    val label: @Composable () -> Unit = {
        val says = if (open) Ditto.words.fold(name) else Ditto.words.unfold(name)
        RowMenu(values, Modifier, changed, "", onBack, null, heading) { pressed -> Tooltip(if (!cut) tip else if (tip.isEmpty()) name else "$name: $tip") {
            Row(
                (if (changed == null) Modifier else Modifier.changedLine()).then(pressed).height(height).focusProperties { canFocus = false }.wordsPressable(RoundedCornerShape(4.dp)) { open = !open }.semantics { contentDescription = says }.padding(end = 4.dp),
                Arrangement.spacedBy(1.dp), Alignment.CenterVertically,
            ) {
                Text(
                    name, Modifier.weight(1f, fill = false), if (changed != null) Ditto.type.body.changed() else Ditto.type.body, if (changed != null) Ditto.ink else Ditto.quietInk, lines = 1,
                    onLayout = { it: TextLayoutResult -> cut = it.hasVisualOverflow },
                )
                Icon(if (open) DittoIcons.KeyboardArrowDown else DittoIcons.KeyboardArrowRight, null, size = 14.dp)
            }
        } }
    }
    val back: @Composable () -> Unit = {
        if (changed != null) Box(Modifier.height(height), Alignment.Center) { FieldButton(DittoIcons.Undo, "${Ditto.words.backToDefault}: $changed", tint = Ditto.quietInk, onClick = onBack) }
    }
    // By touch the name stands above them anyway.
    if (open && Ditto.touch) Column(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            label()
            back()
        }
        axes.forEach { axis -> field(axis, Modifier.fillMaxWidth()) }
    } else if (open) Row(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        OneUnderAnother(label, 6.dp, axes.size, Modifier.weight(1f)) { at -> field(axes[at], Modifier) }
        back()
    } else Alike(label, axes.size, modifier, if (changed == null) null else back) { at -> field(axes[at], Modifier) }
} }

/** [count] fields [apart] in the value column, one under another, the first on the [label]'s own row. */
@Composable
private fun OneUnderAnother(label: @Composable () -> Unit, apart: Dp, count: Int, modifier: Modifier, field: @Composable (Int) -> Unit) {
    val begin = valuesBegin()
    Layout({
        label()
        repeat(count) { field(it) }
    }, modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = apart.roundToPx()
        val room = constraints.maxWidth
        val from = begin().roundToPx().coerceAtMost(room)
        val named = measurables.first().measure(Constraints(maxWidth = from))
        val placed = measurables.drop(1).map { it.measure(Constraints.fixedWidth(room - from)) }
        layout(room, maxOf(named.height, placed.sumOf { it.height } + gap * (placed.size - 1))) {
            named.place(0, 0)
            var y = 0
            placed.forEach {
                it.place(from, y)
                y += it.height + gap
            }
        }
    }
}

/**
 * [count] fields that fill the value column beside the [label], with [after] behind them: as wide as each other, or where a
 * long number asks for more, each as wide as its own and alike in what is left over. They never reach out of the column, so that all of a
 * panel's values begin and end at one place. Where it is too narrow for them, and by touch as every row's value, they stand
 * on the line under the label, in the same order of trying and from edge to edge with [after] at the end of the label's own line, else a line for each.
 */
@Composable
private fun Alike(label: @Composable () -> Unit, count: Int, modifier: Modifier, after: (@Composable () -> Unit)?, field: @Composable (Int) -> Unit) {
    val begin = valuesBegin()
    val above = Ditto.touch
    // While one is typed in or dragged they stay as they stand: a field must not leave from under its caret or the pointer.
    var typing by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    val kept = remember { Kept() }
    Layout({
        label()
        repeat(count) { field(it) }
        after?.invoke()
    }, modifier.fillMaxWidth().onFocusChanged { typing = it.hasFocus }.pointerInput(Unit) {
        awaitPointerEventScope { while (true) held = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed } }
    }) { measurables, constraints ->
        val room = constraints.maxWidth
        val gap = BETWEEN.roundToPx()
        val boxes = measurables.subList(1, count + 1)
        val needs = kept.needs?.takeIf { typing || held } ?: boxes.map { it.maxIntrinsicWidth(Constraints.Infinity) }.also { kept.needs = it }
        val end = measurables.getOrNull(count + 1)?.measure(Constraints())
        val behind = if (end == null) 0 else end.width + 6.dp.roundToPx()
        val from = begin().roundToPx()
        val beside = if (above) null else shared(room - behind - from - gap * (count - 1), needs)
        val under = if (beside != null) null else shared(room - gap * (count - 1), needs)
        val stacked = beside == null && under == null
        val wide = beside ?: under ?: List(count) { room }
        val named = measurables.first().measure(Constraints(maxWidth = (if (beside != null) from else room - behind).coerceAtLeast(0)))
        val placed = boxes.mapIndexed { at, it -> it.measure(Constraints.fixedWidth(wide[at])) }
        val top = if (beside != null) 0 else named.height + gap
        layout(room, maxOf(named.height, top + if (stacked) placed.sumOf { it.height } + gap * (count - 1) else placed.maxOf { it.height })) {
            named.place(0, 0)
            end?.place(room - end.width, 0)
            var x = if (beside == null) 0 else from
            var y = top
            placed.forEach {
                it.place(x, y)
                if (stacked) y += it.height + gap else x += it.width + gap
            }
        }
    }
}

/** All of [room] shared out: alike where that is enough for each of [needs], else what each needs and alike in the rest; null where it is too little. */
private fun shared(room: Int, needs: List<Int>): List<Int>? {
    val alike = room >= needs.max() * needs.size
    val spare = if (alike) room else room - needs.sum()
    if (spare < 0) return null
    // What doesn't divide goes a pixel each to the first, so that the last still ends at the edge.
    return needs.mapIndexed { at, need -> (if (alike) 0 else need) + spare / needs.size + if (at < spare % needs.size) 1 else 0 }
}

/** What stands between fields that share a line, and what each asks for in a narrow panel: one of three, one of three with a letter, one of two with a letter. */
private val BETWEEN = 4.dp
private val THREE = 72.dp
private val LETTERED = 80.dp
private val PAIRED = 104.dp

private class Kept {
    var needs: List<Int>? = null
}

/** An axis, or a plane by the axis it is square to. A lone axis letter never names a plane. */
public enum class Axis(internal val letter: String, internal val plane: String) {
    X("X", "YZ"), Y("Y", "XZ"), Z("Z", "XY");

    /** Its colour in every program, for what stands for it: a field's edge, an arrow. */
    @Composable
    public fun color(): Color = when (this) {
        X -> Ditto.colors.axisX
        Y -> Ditto.colors.axisY
        Z -> Ditto.colors.axisZ
    }
}

/** One axis of three, or with [planes] one plane: YZ, XZ, XY. */
@Composable
public fun AxisChoice(chosen: Axis?, onChoose: (Axis) -> Unit, modifier: Modifier = Modifier, planes: Boolean = false, fill: Boolean = false) {
    SegmentedChoice<Axis?>(axes(planes), chosen, { if (it != null) onChoose(it) }, modifier, fill)
}

/** One plane of three, or one [picked] in the scene, which stands last as “Picked”. */
@Composable
public fun PlaneChoice(chosen: Axis?, picked: Boolean, onChoose: (Axis) -> Unit, onPick: () -> Unit, modifier: Modifier = Modifier, fill: Boolean = false) {
    SegmentedChoice<Axis?>(axes(planes = true) + Choice(null, Ditto.words.picked), if (picked) null else chosen, { if (it != null) onChoose(it) else onPick() }, modifier, fill)
}

/** Any of the three axes at once, or with [planes] of the three planes, as symmetry has them. */
@Composable
public fun AxisToggles(on: Set<Axis>, onChange: (Set<Axis>) -> Unit, modifier: Modifier = Modifier, planes: Boolean = false, fill: Boolean = false) {
    SegmentedToggles(axes(planes), on, { changed -> onChange(changed.filterNotNull().toSet()) }, modifier, fill)
}

@Composable
private fun axes(planes: Boolean): List<Choice<Axis?>> = Axis.entries.map { Choice(it, if (planes) it.plane else it.letter, color = it.color()) }
