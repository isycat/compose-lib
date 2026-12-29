package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
 * left edge alone. All are as wide as each other, and where they don't fit beside the name they stand on the line under it, as a [PairField]'s do. A press on the name unfolds a
 * row for each, the first on the name's own row and the others under it, and another folds it again. [changed] and [onBack] are as a [PropertyRow]'s.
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
 * [linked], where they can keep their proportions, says whether they do. Both are always
 * as wide as each other: in the column of the other rows' values where numbers and units fit there, else on the line under
 * the name from edge to edge, with the link at the end of the name's own line, and only then a line for each.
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
        Alike(label, LocalLabelColumn.current?.width ?: Ditto.sizes.label, 2, modifier, if (linked == null) null else ({ Box(Modifier.height(Ditto.sizes.control), Alignment.Center) { link() } })) { field(it, Modifier) }
    } }
}

/**
 * Three numbers that belong together but have no axis: width, height and depth. Small grey letters ([words]) mark them, and
 * they stand closer than others do. All are as wide as
 * each other, beside the [name] or without room there on the line under it, as a [PairField]'s are.
 */
@Composable
public fun TripleField(
    name: String, words: Triple<String, String, String>, first: Part, second: Part, third: Part, modifier: Modifier = Modifier, unit: Measure? = null, step: Double = 1.0, decimals: Int = 2, written: Boolean = false,
    enabled: Boolean = true,
): Unit = DittoSized(DittoSizes.Compact) { WithRowValues { values ->
    val label: @Composable () -> Unit = {
        Box(Modifier.height(Ditto.sizes.control).padding(end = 4.dp), Alignment.CenterStart) { RowMenu(values, Modifier, null, "", {}, null) { RowName(name, modifier = it) } }
    }
    Alike(label, LocalLabelColumn.current?.width ?: Ditto.sizes.label, 3, modifier, null) { at ->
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
    val column = LocalLabelColumn.current?.width ?: Ditto.sizes.label
    val height = Ditto.sizes.control
    // Tab goes from number to number, past the name: unfolding only lays them out in another way.
    val label: @Composable () -> Unit = {
        val says = if (open) Ditto.words.fold(name) else Ditto.words.unfold(name)
        RowMenu(values, Modifier, changed, "", onBack, null, heading) { pressed -> Tooltip(tip) {
            Row(
                (if (changed == null) Modifier else Modifier.changedLine()).then(pressed).widthIn(min = column).height(height).focusProperties { canFocus = false }.wordsPressable(RoundedCornerShape(4.dp)) { open = !open }.semantics { contentDescription = says }.padding(end = 4.dp),
                Arrangement.spacedBy(1.dp), Alignment.CenterVertically,
            ) {
                Text(name, style = if (changed != null) Ditto.type.body.changed() else Ditto.type.body, color = if (changed != null) Ditto.ink else Ditto.quietInk)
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
        OneUnderAnother(label, column, 6.dp, axes.size, Modifier.weight(1f)) { at -> field(axes[at], Modifier) }
        back()
    } else Alike(label, column, axes.size, modifier, if (changed == null) null else back) { at -> field(axes[at], Modifier) }
} }

/**
 * [count] fields [apart] in a column beside the [label], the first on its row and nothing under it. Only beside a label that
 * leaves too little room for them does the first go under it too, and then all start at the label's [column].
 */
@Composable
private fun OneUnderAnother(label: @Composable () -> Unit, column: Dp, apart: Dp, count: Int, modifier: Modifier, field: @Composable (Int) -> Unit) {
    val kept = remember { Kept() }
    Layout({
        label()
        repeat(count) { field(it) }
    }, modifier.fillMaxWidth().onFocusChanged { kept.typing = it.hasFocus }) { measurables, constraints ->
        val gap = apart.roundToPx()
        val room = constraints.maxWidth
        val named = measurables.first().measure(Constraints(maxWidth = room))
        val boxes = measurables.drop(1)
        val needs = kept.needs?.takeIf { kept.typing && it.size == boxes.size } ?: boxes.map { it.maxIntrinsicWidth(Constraints.Infinity) }.also { kept.needs = it }
        val beside = named.width + needs.max() <= room
        val from = if (beside) named.width else minOf(column.roundToPx(), (room - needs.max()).coerceAtLeast(0))
        val placed = boxes.map { it.measure(Constraints.fixedWidth(room - from)) }
        val top = if (beside) 0 else named.height + gap
        layout(room, maxOf(named.height, top + placed.sumOf { it.height } + gap * (placed.size - 1))) {
            named.place(0, 0)
            var y = top
            placed.forEach {
                it.place(from, y)
                y += it.height + gap
            }
        }
    }
}

/**
 * [count] fields, always as wide as each other: in the value column with [after] behind them, else on the line under the
 * [label], from edge to edge with [after] at the end of the label's own line, else a line for each.
 */
@Composable
private fun Alike(label: @Composable () -> Unit, column: Dp, count: Int, modifier: Modifier, after: (@Composable () -> Unit)?, field: @Composable (Int) -> Unit) {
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
        val gap = 4.dp.roundToPx()
        val gaps = gap * (count - 1)
        val boxes = measurables.subList(1, count + 1)
        val needs = kept.needs?.takeIf { typing || held } ?: boxes.map { it.maxIntrinsicWidth(Constraints.Infinity) }.also { kept.needs = it }
        val end = measurables.getOrNull(count + 1)?.measure(Constraints())
        val behind = if (end == null) 0 else end.width + 6.dp.roundToPx()
        val from = column.roundToPx()
        val each = (room - from - behind - gaps) / count
        val beside = needs.max() <= each && measurables.first().maxIntrinsicWidth(Constraints.Infinity) <= from
        val named = measurables.first().measure(Constraints(maxWidth = if (beside) from else (room - behind).coerceAtLeast(0)))
        val under = (room - gaps) / count
        val stacked = !beside && needs.max() > under
        val wide = if (beside) each else if (stacked) room else under
        val placed = boxes.map { it.measure(Constraints.fixedWidth(wide.coerceAtLeast(0))) }
        val top = if (beside) 0 else named.height + gap
        layout(room, maxOf(named.height, top + if (stacked) placed.sumOf { it.height } + gaps else placed.maxOf { it.height })) {
            named.place(0, 0)
            end?.place(room - end.width, 0)
            placed.forEachIndexed { at, it -> it.place((if (beside) from else 0) + if (stacked) 0 else at * (wide + gap), top + if (stacked) at * (it.height + gap) else 0) }
        }
    }
}

private class Kept {
    var typing = false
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
