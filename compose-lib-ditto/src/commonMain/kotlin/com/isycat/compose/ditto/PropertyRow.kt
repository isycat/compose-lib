package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How wide the names of a panel's rows stand, which dragging the line between a name and its value changes for all of
 * them. [PropertyRows] gives one to its rows.
 */
@Stable
public class LabelColumn(
    internal val standard: Dp,
    width: Dp = standard,
    /** How far it is dragged; from a width to the same one, not at all. */
    internal val range: ClosedRange<Dp> = 48.dp..280.dp,
    /** Hears each width it is given by hand, for a program that keeps it. */
    private val onWidth: (Dp) -> Unit = {},
) {
    /** Its width: the standard one until it is dragged. */
    public var width: Dp by mutableStateOf(width)

    internal fun drag(to: Dp) {
        width = to.coerceIn(range)
        onWidth(width)
    }

    internal val names = mutableMapOf<Any, String>()
}

public val LocalLabelColumn: ProvidableCompositionLocal<LabelColumn?> = staticCompositionLocalOf { null }

/** Rows one under another, 6 apart and 12 by touch, with their names in one column. */
@Composable
public fun PropertyRows(modifier: Modifier = Modifier, column: LabelColumn = Ditto.sizes.label.let { remember(it) { LabelColumn(it) } }, content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalLabelColumn provides column) { Column(modifier, Arrangement.spacedBy(Ditto.sizes.gap), content = content) }
}

/**
 * A [name] and its value on one line; by touch the name stands above. [changed] is what a value set here by hand would
 * go back to, as it reads: it has a dot before its name and a button back. [about] explains it on a second line, on
 * pages. [menu] is what a right press on the name offers, and [label] goes on the name where a program hears that press
 * itself. [tip] explains the name in a tooltip. Values that [wraps] make the row taller, the name beside their first line.
 * On a page of settings ([onPage]) a name is as bright as other text and takes a second line where it is long.
 */
@Composable
public fun PropertyRow(
    name: String,
    modifier: Modifier = Modifier,
    changed: String? = null,
    onBack: () -> Unit = {},
    about: String = "",
    menu: (() -> List<MenuEntry>)? = null,
    label: Modifier = Modifier,
    tip: String = "",
    wraps: Boolean = false,
    onPage: Boolean = false,
    value: @Composable RowScope.() -> Unit,
) {
    val named: @Composable (Modifier) -> Unit = { place ->
        if (menu == null) RowName(name, changed != null, tip, place.then(label), onPage) else ContextMenu(menu, place.then(label)) { RowName(name, changed != null, tip, onPage = onPage) }
    }
    val end: @Composable RowScope.() -> Unit = {
        value()
        if (changed != null) FieldButton(DittoIcons.Undo, "${Ditto.words.backToDefault}: $changed", onClick = onBack)
    }
    Column(modifier.fillMaxWidth()) {
        if (Ditto.touch) {
            named(Modifier.padding(bottom = 4.dp))
            Row(Modifier.fillMaxWidth().heightIn(min = Ditto.sizes.control), Arrangement.spacedBy(6.dp), Alignment.CenterVertically, end)
        } else Row(Modifier.fillMaxWidth().heightIn(min = Ditto.sizes.control), verticalAlignment = if (wraps) Alignment.Top else Alignment.CenterVertically) {
            NameCell(name) { named(if (wraps) Modifier.height(Ditto.sizes.control).wrapContentHeight() else Modifier) }
            Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically, end)
        }
        if (about.isNotEmpty()) Text(about, Modifier.padding(top = 2.dp, bottom = 2.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant, lines = 6)
    }
}

/** A [name] with its switch at the row's end; the whole row presses it. [on] is null where the things chosen disagree. */
@Composable
public fun SwitchRow(
    name: String, on: Boolean?, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, about: String = "", changed: String? = null, onBack: () -> Unit = {},
    /** A value that can be switched off stands before its switch, in the same row. */
    value: (@Composable RowScope.() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = Ditto.sizes.control).then(if (value == null) Modifier.switchable(RoundedCornerShape(8.dp), on == true, enabled, onChange = onChange) else Modifier),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            if (value == null) Box(Modifier.weight(1f)) { RowName(name, changed != null) }
            else Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                NameCell(name) { RowName(name, changed != null) }
                Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically, value)
            }
            if (changed != null) FieldButton(DittoIcons.Undo, "${Ditto.words.backToDefault}: $changed", onClick = onBack)
            // Dimmed once, by the row where the row is what is pressed.
            Switch(on, onChange, name, enabled = enabled || value == null)
        }
        if (about.isNotEmpty()) Text(about, Modifier.padding(top = 2.dp, bottom = 2.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant, lines = 6)
    }
}

/** A row's name: cut where its column ends, with all of it in a tooltip then. */
@Composable
internal fun RowName(name: String, changed: Boolean = false, tip: String = "", modifier: Modifier = Modifier, onPage: Boolean = false) {
    var cut by remember { mutableStateOf(false) }
    Tooltip(if (!cut) tip else if (tip.isEmpty()) name else "$name: $tip", modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            // On a page the button back after its value says so alone.
            if (changed && !onPage) ChangedDot()
            Text(name, color = if (onPage) Ditto.colors.onSurface else Ditto.colors.onSurfaceVariant, lines = if (onPage) 2 else 1, onLayout = { it: TextLayoutResult -> cut = it.hasVisualOverflow })
        }
    }
}

/** The column a row's [name] stands in. The line at its end is dragged to make it wider; a double press there fits the longest name. */
@Composable
internal fun NameCell(name: String, content: @Composable () -> Unit) {
    val column = LocalLabelColumn.current
    if (column == null) {
        Box(Modifier.width(Ditto.sizes.label).padding(end = 4.dp)) { content() }
        return
    }
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = Ditto.type.body
    val key = remember { Any() }
    DisposableEffect(name) {
        column.names[key] = name
        onDispose { column.names -= key }
    }
    Box(Modifier.width(column.width), Alignment.CenterStart) {
        Box(Modifier.padding(end = 6.dp)) { content() }
        if (column.range.start < column.range.endInclusive) Box(Modifier.matchParentSize(), Alignment.CenterEnd) {
            Spacer(
                Modifier.width(6.dp).fillMaxHeight().acrossPointer().pointerInput(column) {
                    detectTapGestures(onDoubleTap = {
                        val widest = column.names.values.maxOfOrNull { measurer.measure(it, style, maxLines = 1).size.width } ?: 0
                        column.drag(with(density) { widest.toDp() } + 12.dp)
                    })
                }.pointerInput(column) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        drag(down.id) {
                            column.drag(column.width + it.positionChange().x.toDp())
                            it.consume()
                        }
                    }
                },
            )
        }
    }
}
