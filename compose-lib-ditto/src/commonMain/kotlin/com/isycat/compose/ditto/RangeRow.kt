package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** What a [RangeRow]'s button says of the range while it is folded. */
public enum class RangeLook {
    /** Neither end is set. */
    None,
    /** One end or both are. */
    Set,
    /** And the number lies outside of them. */
    Past,
    ;

    public companion object {
        /** That of [value] in [limits], as [Limits.of] makes them. */
        public fun of(limits: Limits?, value: Double?): RangeLook = if (limits == null) None else if (limits.past(value)) Past else Set
    }
}

/**
 * A number a person named, that can have a least and a most: its [name], its [value], a button that unfolds [min] and [max]
 * under it ([open], [onOpen]), what the program puts beside that ([trail], as a lock), and a cross. It has no ground of its
 * own, and nothing happens on a press beside its controls. Its name and its value stand in the columns of a [PropertyRow];
 * [min] and [max] stand under the value, from its one edge to its other, and up to the row's end where that is too narrow for two.
 *
 * [value] is a [NumberField] with [Limits.of] as its limits. While what is typed in it is wider than the field, it reaches over the name.
 * By touch the name stands above the value, with the buttons.
 *
 * A double press on the name, the rename key and [menu]'s own Rename do the same, where [menu] has one. While [naming], the name is typed; [onName] hears the new one, or null.
 */
@Composable
public fun RangeRow(
    name: String,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    min: @Composable RowScope.() -> Unit,
    max: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    range: RangeLook = RangeLook.None,
    onRemove: (() -> Unit)? = null,
    menu: () -> List<MenuEntry> = { emptyList() },
    naming: Boolean = false,
    onName: (String?) -> Unit = {},
    check: (String) -> Refusal? = { null },
    /** What opens the range. */
    icon: ImageVector = DittoIcons.Range,
    trail: (@Composable RowScope.() -> Unit)? = null,
    value: @Composable RowScope.() -> Unit,
): Unit = DittoSized(DittoSizes.Compact) {
    val room = remember { FieldRoom() }
    val entries by rememberUpdatedState(menu)
    val word = Ditto.words.rename
    fun renames() = entries().firstNotNullOfOrNull { entry -> (entry as? MenuItem)?.takeIf { it.enabled && it.text.trimEnd('…', '.') == word } }
    val renameKey = LocalRenameKey.current
    val touch = Ditto.touch
    val high = Ditto.sizes.control
    ContextMenu(menu, modifier.fillMaxWidth()) {
        Layout(
            {
                val named: @Composable () -> Unit = {
                    if (naming) NameTyping(name, onName, {}, check = check)
                    else GivenName(name, Modifier.pointerInput(word) { detectTapGestures(onDoubleTap = { renames()?.onClick?.invoke() }) })
                }
                Box(Modifier.heightIn(min = high).then(if (room.wanted && !touch) Modifier.alpha(0f) else Modifier), Alignment.CenterStart) { if (touch) named() else NameCell(name, named) }
                Row(Modifier.heightIn(min = high), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { CompositionLocalProvider(LocalFieldRoom provides room) { value() } }
                Row(Modifier.height(high), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                    IconButton(
                        icon, Ditto.words.rangeOf(name), { onOpen(!open) }, size = IconSize.Small, on = open,
                        tint = when (range) {
                            RangeLook.None -> Color.Unspecified
                            RangeLook.Set -> Ditto.colors.accentText
                            RangeLook.Past -> Ditto.colors.warning
                        },
                    )
                    trail?.invoke(this)
                    if (onRemove != null) IconButton(DittoIcons.Close, Ditto.words.remove(name), onRemove, size = IconSize.Small)
                }
                if (open) {
                    Box(Modifier.height(high), Alignment.CenterStart) { Text(Ditto.words.range, style = Ditto.type.body, color = Ditto.quietInk, lines = 1) }
                    Row(Modifier.heightIn(min = high), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                        min()
                        max()
                    }
                }
            },
            Modifier.fillMaxWidth().onKeyEvent { !naming && renameKey.pressed(it) && renames()?.onClick?.invoke() != null },
        ) { parts, given ->
            val wide = given.maxWidth
            val apart = 4.dp.roundToPx()
            val under = 4.dp.roundToPx()
            fun Int.fixed() = Constraints(minWidth = coerceAtLeast(0), maxWidth = coerceAtLeast(0))
            val buttons = parts[2].measure(Constraints())
            val before = parts[0].measure(if (touch) Constraints(maxWidth = (wide - buttons.width - apart).coerceAtLeast(0)) else Constraints(maxWidth = wide))
            val from = if (touch) 0 else before.width
            // Where the value ends: what is above and below of it ends there too.
            val end = if (touch) wide else (wide - buttons.width - apart).coerceAtLeast(from)
            val start = if (room.wanted) 0 else from
            val field = parts[1].measure((end - start).fixed())
            val first = if (touch) maxOf(before.height, buttons.height) else 0
            val line = maxOf(field.height, if (touch) 0 else maxOf(before.height, buttons.height))
            val label = parts.getOrNull(3)?.measure(Constraints(maxWidth = if (touch) wide else (from - apart).coerceAtLeast(0)))
            val limitsFrom = if (touch) (label?.width ?: 0) + 2 * apart else from
            val limitsEnd = if (end - from < NARROW.roundToPx()) wide else end
            val limits = parts.getOrNull(4)?.measure((limitsEnd - limitsFrom).fixed())
            val second = first + line + under
            val whole = if (limits == null) first + line else second + maxOf(limits.height, label?.height ?: 0)
            layout(wide, whole) {
                fun middle(height: Int, of: Int) = (of - height) / 2
                before.placeRelative(0, if (touch) middle(before.height, first) else middle(before.height, line))
                field.placeRelative(start, first + middle(field.height, line))
                buttons.placeRelative(wide - buttons.width, if (touch) middle(buttons.height, first) else middle(buttons.height, line))
                label?.placeRelative(0, second)
                limits?.placeRelative(limitsFrom, second)
            }
        }
    }
}

/** What a person named, as bright as other text; cut where its column ends, with all of it in a tooltip then. */
@Composable
private fun GivenName(name: String, modifier: Modifier) {
    var cut by remember { mutableStateOf(false) }
    Tooltip(if (cut) name else "", modifier) {
        Text(name, style = Ditto.type.body, color = Ditto.ink, lines = 1, onLayout = { it: TextLayoutResult -> cut = it.hasVisualOverflow })
    }
}

/** A value field narrower than this has no room under it for a least and a most with their units. */
private val NARROW = 150.dp
