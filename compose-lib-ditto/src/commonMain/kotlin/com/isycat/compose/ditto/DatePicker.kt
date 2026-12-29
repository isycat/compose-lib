package com.isycat.compose.ditto

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** The days from [from] to [to], both of them in it. */
public data class Days(val from: Day, val to: Day)

/** A range a program often wants, as a chip: “30d”, “This month”. */
public class DaysShortcut(public val name: String, public val days: Days)

/**
 * A field for a day, with a [DatePicker] under it. Its text may be typed too, as year, month and day; [say] writes a day as the program
 * does elsewhere. An [optional] date can be cleared.
 */
@Composable
public fun DateField(value: Day?, onSet: (Day?) -> Unit, name: String, today: Day, modifier: Modifier = Modifier, optional: Boolean = false, enabled: Boolean = true, placeholder: String = "", say: (Day) -> String = Day::toString) {
    var open by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf<Day?>(null) }
    val wrong = Ditto.words.notADate
    Box(modifier) {
        Field(
            value?.let(say).orEmpty(), { text -> if (text.isBlank() && optional) onSet(null) else if (value == null || text != say(value)) Day.read(text)?.let(onSet) }, name, Modifier.fillMaxWidth(), placeholder, enabled = enabled,
            check = { text -> if (text.isBlank() && optional || value != null && text == say(value) || Day.read(text) != null) null else Refusal(wrong, unfinished = true) },
            onDraft = { typed = it?.let(Day::read) },
            trail = { IconButton(DittoIcons.CalendarToday, name, { open = !open }, size = IconSize.Small, enabled = enabled) },
        )
        if (open) {
            val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
            Layer(remember(gap) { Beside(Side.Below, Along.Start, gap) }, { open = false }, focusable = true) {
                DatePicker(typed ?: value, today, {
                    open = false
                    onSet(it)
                }, { open = false }, optional = optional)
            }
        }
    }
}

/**
 * One day, picked from its month and kept by OK: what [DateField] opens. Where the date may be empty, [optional], it can
 * be cleared, which gives null.
 */
@Composable
public fun DatePicker(picked: Day?, today: Day, onPick: (Day?) -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier, optional: Boolean = false) {
    var now by remember(picked) { mutableStateOf(picked) }
    Calendar(
        now?.let { Days(it, it) }, today, { now = it }, modifier, onCancel, { now?.let(onPick) }, onEnter = onPick,
    ) {
        if (optional) Button(Ditto.words.clear, { onPick(null) }, kind = ButtonKind.Text)
        Spacer(Modifier.weight(1f))
        Button(Ditto.words.cancel, onCancel, kind = ButtonKind.Text)
        Button(Ditto.words.ok, { now?.let(onPick) }, kind = ButtonKind.Text, enabled = now != null, tip = if (now == null) Ditto.words.pickADay else "")
    }
}

/** A first and a last day, or one of the program's own [shortcuts]. */
@Composable
public fun DateRangePicker(picked: Days?, today: Day, onPick: (Days) -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier, shortcuts: List<DaysShortcut> = emptyList()) {
    var from by remember(picked) { mutableStateOf(picked?.from) }
    var to by remember(picked) { mutableStateOf(picked?.to) }
    var under by remember { mutableStateOf<Day?>(null) }
    val end = to ?: under
    val shown = from?.let { first -> if (end == null) Days(first, first) else if (end < first) Days(end, first) else Days(first, end) }
    fun keep() {
        if (to != null && shown != null) onPick(shown)
    }
    fun pick(day: Day) {
        val first = from
        if (first == null || to != null) {
            from = day
            to = null
            under = day
        } else {
            from = minOf(first, day)
            to = maxOf(first, day)
        }
    }
    Calendar(
        shown, today, { pick(it) }, modifier, onCancel, { keep() }, { if (to != null && (it == from || it == to)) keep() else pick(it) }, onPoint = { under = it }, jumpsTo = picked?.to,
        chips = if (shortcuts.isEmpty()) null else {
            {
                shortcuts.forEach { ready ->
                    Chip(ready.name, to != null && ready.days == shown, {
                        from = ready.days.from
                        to = ready.days.to
                    })
                }
            }
        },
    ) {
        Spacer(Modifier.weight(1f))
        Button(Ditto.words.cancel, onCancel, kind = ButtonKind.Text)
        Button(Ditto.words.apply, { keep() }, kind = ButtonKind.Text, enabled = to != null, tip = if (to == null) Ditto.words.pickBothDays else "")
    }
}

@Composable
private fun Calendar(
    shown: Days?, today: Day, onDay: (Day) -> Unit, modifier: Modifier, onCancel: () -> Unit, onKeep: () -> Unit, /** Enter on a day. */ onEnter: (Day) -> Unit,
    onPoint: (Day) -> Unit = {}, jumpsTo: Day? = shown?.from,
    chips: (@Composable () -> Unit)? = null, foot: @Composable RowScope.() -> Unit,
) {
    var month by remember { mutableStateOf((jumpsTo ?: today).let { Day(it.year, it.month, 1) }) }
    LaunchedEffect(jumpsTo) { if (jumpsTo != null) month = Day(jumpsTo.year, jumpsTo.month, 1) }
    val words = Ditto.words
    // The days are one stop for Tab, at the day the arrows went to last, or the first of a month turned to since.
    var cursor by remember { mutableStateOf(jumpsTo ?: today) }
    var moves by remember { mutableStateOf(0) }
    val keys = remember { FocusRequester() }
    val stop = if (cursor.year == month.year && cursor.month == month.month) cursor else month
    LaunchedEffect(moves) { keys.requestFocus() }
    fun go(to: Day) {
        cursor = to
        month = Day(to.year, to.month, 1)
        moves++
        onPoint(to)
    }
    Box(
        modifier.floating(Floating.Menu).onKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
            when (it.key) {
                Key.Escape -> onCancel()
                Key.PageUp -> go(stop.plusMonths(-1))
                Key.PageDown -> go(stop.plusMonths(1))
                Key.Enter, Key.NumPadEnter -> onKeep()
                else -> return@onKeyEvent false
            }
            true
        },
    ) {
        FloatingContent {
            Column(Modifier.width(CELL * 7 + 24.dp).padding(horizontal = 12.dp, vertical = 4.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Turner(words.months[month.month - 1], words.previousMonth, words.nextMonth, { month = month.plusMonths(it) }) {
                        words.months.mapIndexed { at, name -> MenuItem(name, checked = at + 1 == month.month) { month = Day(month.year, at + 1, 1) } }
                    }
                    Turner(month.year.toString(), words.previousYear, words.nextYear, { month = month.plusMonths(it * 12) }) {
                        (month.year - 10..month.year + 10).map { year -> MenuItem(year.toString(), checked = year == month.year) { month = Day(year, month.month, 1) } }
                    }
                }
                Row { words.weekdays.forEach { Box(Modifier.size(CELL, 40.dp), Alignment.Center) { Text(it) } } }
                val first = month + -month.weekday
                val weeks = (month.weekday + Day.lengthOf(month.year, month.month) + 6) / 7
                Column(
                    Modifier.onPreviewKeyEvent {
                        if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (it.key) {
                            Key.DirectionLeft -> go(stop + -1)
                            Key.DirectionRight -> go(stop + 1)
                            Key.DirectionUp -> go(stop + -7)
                            Key.DirectionDown -> go(stop + 7)
                            Key.Enter, Key.NumPadEnter -> onEnter(stop)
                            else -> return@onPreviewKeyEvent false
                        }
                        true
                    },
                ) {
                    for (week in 0 until weeks) Row {
                        for (at in 0..6) {
                            val day = first + (week * 7 + at)
                            val stops = if (day == stop) Modifier.focusRequester(keys) else Modifier.focusProperties { canFocus = false }
                            DayCell(day, month, shown, today, stops, {
                                cursor = it
                                onDay(it)
                            }, onPoint)
                        }
                    }
                }
                if (chips != null) FlowRow(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) { chips() }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically, foot)
            }
        }
    }
}

/** A month or a year between its two arrows, which opens the list of them. */
@Composable
private fun Turner(name: String, before: String, after: String, onTurn: (Int) -> Unit, all: () -> List<MenuEntry>) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(DittoIcons.KeyboardArrowLeft, before, { onTurn(-1) }, size = IconSize.Small)
        Box {
            Row(Modifier.height(32.dp).pressable(CircleShape) { open = true }.padding(start = 8.dp, end = 4.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
                Text(name, style = Ditto.type.label, color = Ditto.colors.onSurfaceVariant)
                Icon(DittoIcons.ArrowDropDown, null, size = 18.dp)
            }
            if (open) Menu({ open = false }, least = 100.dp, most = 12, entries = all)
        }
        IconButton(DittoIcons.KeyboardArrowRight, after, { onTurn(1) }, size = IconSize.Small)
    }
}

@Composable
private fun DayCell(day: Day, month: Day, shown: Days?, today: Day, stops: Modifier, onDay: (Day) -> Unit, onPoint: (Day) -> Unit) {
    val colors = Ditto.colors
    val end = shown != null && (day == shown.from || day == shown.to)
    val between = shown != null && shown.from != shown.to && day >= shown.from && day <= shown.to
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    LaunchedEffect(pointed) { if (pointed) onPoint(day) }
    Box(
        Modifier.size(CELL).drawBehind {
            // One band from the middle of the first day to the middle of the last.
            if (between) {
                val from = if (day == shown.from) size.width / 2 else 0f
                val to = if (day == shown.to) size.width / 2 else size.width
                val high = 40.dp.toPx()
                drawRect(colors.secondaryContainer, Offset(from, (size.height - high) / 2), Size(to - from, high))
            }
        }, Alignment.Center,
    ) {
        Box(
            Modifier.size(40.dp).semantics {
                contentDescription = day.toString()
                selected = end || between
            }.alpha(if (day.month == month.month) 1f else 0.38f).then(stops).pressable(CircleShape, source = source, ground = if (end) colors.primary else Color.Transparent) { onDay(day) }
                .insideLine(1.dp, if (day == today && !end) colors.primary else Color.Transparent, CircleShape),
            Alignment.Center,
        ) {
            Text(
                day.day.toString(), style = if (end) Ditto.type.body.copy(fontWeight = FontWeight.SemiBold) else Ditto.type.body,
                color = if (end) colors.onPrimary else if (between) colors.onSecondaryContainer else if (day == today) colors.primary else colors.onSurface,
            )
        }
    }
}

private val CELL = 48.dp
