package com.isycat.compose.ditto

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** One of a few to choose from: its [name], and its [icon] beside it, or alone where [iconOnly], the name then its tooltip. */
public class Choice<T>(
    public val value: T,
    public val name: String,
    public val icon: ImageVector? = null,
    public val iconOnly: Boolean = false,
    /** A colour that says something of its own, as an axis's or what an operation does; else the row's. */
    public val color: Color = Color.Unspecified,
    public val enabled: Boolean = true,
    /** What choosing it does, in a tooltip. */
    public val tip: String = "",
)

/**
 * Two to six [choices] side by side with one [chosen], for compact views: the narrow panels of dense rows beside or over
 * the work. One track with a line round it. [fill] shares out the width it is given by the length of the names.
 *
 * Settings pages and dialogs take a [ButtonGroup] instead, and how a document is shown a [ViewSwitch].
 */
@Composable
public fun <T> SegmentedChoice(choices: List<Choice<T>>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier = Modifier, fill: Boolean = false) {
    RowChoice(choices.filter { it.enabled }.map { it.name to it.value }, choices.firstOrNull { it.value == chosen }?.name, true, onChoose)
    ChoiceTrack(modifier.selectableGroup().arrowsMove(choices, chosen, onChoose), fill) {
        choices.forEach { choice ->
            val on = choice.value == chosen
            Segment(choice, on, fill, Modifier.choosable(TRACK, on, choice.enabled, ground = segmentGround(on)) { onChoose(choice.value) })
        }
    }
}

/** [SegmentedChoice] where each is on or off by itself, as symmetry planes are. */
@Composable
public fun <T> SegmentedToggles(choices: List<Choice<T>>, on: Set<T>, onChange: (Set<T>) -> Unit, modifier: Modifier = Modifier, fill: Boolean = false) {
    RowValue(choices.filter { it.value in on }.joinToString(", ") { it.name }) { text ->
        val names = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val found = names.map { name -> choices.firstOrNull { it.enabled && it.name.equals(name, ignoreCase = true) } }
        if (null in found) null else ({ onChange(found.mapNotNullTo(LinkedHashSet()) { it?.value }) })
    }
    ChoiceTrack(modifier, fill) {
        choices.forEach { choice ->
            val lit = choice.value in on
            Segment(choice, lit, fill, Modifier.switchable(TRACK, lit, choice.enabled, ground = segmentGround(lit)) { onChange(if (it) on + choice.value else on - choice.value) })
        }
    }
}

private val TRACK = RoundedCornerShape(8.dp)

@Composable
private fun segmentGround(on: Boolean) = if (on) Ditto.colors.secondaryContainer else Color.Transparent

@Composable
private fun ChoiceTrack(modifier: Modifier, fill: Boolean, content: @Composable () -> Unit) {
    // Inside, as a panel's body cuts off what a first row draws above itself.
    val drawn = modifier.background(Ditto.colors.surfaceContainer, TRACK).drawInsideLine(TRACK, 1.dp, Ditto.colors.outlineVariant)
    Shared(drawn, fill, 0, content)
}

@Composable
private fun <T> Segment(choice: Choice<T>, on: Boolean, fill: Boolean, pressed: Modifier) =
    ChoiceFace(choice, on, pressed.height(Ditto.sizes.control).padding(horizontal = if (fill) 6.dp else if (Ditto.touch) 18.dp else 10.dp))

@Composable
private fun <T> ChoiceFace(choice: Choice<T>, on: Boolean, modifier: Modifier) {
    val quiet = if (on) Ditto.colors.onSecondaryContainer else Ditto.colors.onSurfaceVariant
    // Beside an icon the colour is the icon's alone, and the word stays plain.
    val colored = choice.color != Color.Unspecified
    val ink = if (!colored) quiet else if (choice.icon == null) choice.color else if (on) quiet else Ditto.colors.onSurface
    Tooltip(choice.tip.ifEmpty { if (choice.iconOnly) choice.name else "" }) {
        Row(modifier, Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            choice.icon?.let { Icon(it, choice.name.takeIf { choice.iconOnly }, size = Ditto.controlIcon, tint = if (colored) choice.color else quiet) }
            if (!choice.iconOnly) Text(choice.name, style = Ditto.controlLabel, color = ink)
        }
    }
}

/**
 * Two to six [choices] as buttons side by side with one [chosen]: Material 3's connected button group, for settings
 * pages and dialogs, and wherever such buttons stand already. Compact views take a [SegmentedChoice].
 */
@Composable
public fun <T> ButtonGroup(choices: List<Choice<T>>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier = Modifier, fill: Boolean = false) {
    RowChoice(choices.filter { it.enabled }.map { it.name to it.value }, choices.firstOrNull { it.value == chosen }?.name, true, onChoose)
    val height = Ditto.sizes.control
    val round = 16.dp.coerceAtMost(height / 2)
    Shared(modifier.selectableGroup().arrowsMove(choices, chosen, onChoose), fill, 2) {
        choices.forEachIndexed { at, choice ->
            val on = choice.value == chosen
            val start = if (on || at == 0) round else 4.dp
            val end = if (on || at == choices.lastIndex) round else 4.dp
            ChoiceFace(
                choice, on,
                Modifier.choosable(RoundedCornerShape(start, end, end, start), on, choice.enabled, ground = if (on) Ditto.colors.secondaryContainer else Ditto.unchosen) { onChoose(choice.value) }
                    .height(height).padding(horizontal = if (fill) 6.dp else if (Ditto.touch) 18.dp else 10.dp),
            )
        }
    }
}

/**
 * What to make or how to cut, each of the [choices] known by its shape: tiles with a large icon over the name, [across] in
 * a line, of which one is [chosen]. For the head of a tool's panel; where words say as much it is a [SegmentedChoice].
 */
@Composable
public fun <T> ChoiceTiles(choices: List<Choice<T>>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier = Modifier, across: Int = 3) {
    RowChoice(choices.filter { it.enabled }.map { it.name to it.value }, choices.firstOrNull { it.value == chosen }?.name, true, onChoose)
    val style = Ditto.type.small.copy(fontWeight = FontWeight.Medium)
    Column(modifier.fillMaxWidth().selectableGroup().arrowsMove(choices, chosen, onChoose, across), Arrangement.spacedBy(6.dp)) {
        choices.chunked(across).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                line.forEach { choice ->
                    val on = choice.value == chosen
                    val ink = if (on) Ditto.colors.accentText else Ditto.colors.onSurfaceVariant
                    Tooltip(choice.tip.ifEmpty { if (choice.iconOnly) choice.name else "" }, Modifier.weight(1f)) {
                        Column(
                            Modifier.fillMaxWidth().height(64.dp).choosable(TILE, on, choice.enabled, ground = if (on) Ditto.colors.primaryContainer else Ditto.colors.well) { onChoose(choice.value) }.padding(top = 8.dp, bottom = 6.dp),
                            Arrangement.SpaceBetween, Alignment.CenterHorizontally,
                        ) {
                            choice.icon?.let { Icon(it, choice.name.takeIf { choice.iconOnly }, size = 24.dp, tint = if (choice.color != Color.Unspecified) choice.color else ink) }
                            if (!choice.iconOnly) Text(choice.name, style = style, color = ink)
                        }
                    }
                }
                repeat(across - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private val TILE = RoundedCornerShape(10.dp)

/** Left and Right move the choice and apply it at once, and Up and Down where there are lines of them, [across] in each. */
private fun <T> Modifier.arrowsMove(choices: List<Choice<T>>, chosen: T, onChoose: (T) -> Unit, across: Int = 0): Modifier = onKeyEvent { event ->
    val by = when (event.key) {
        Key.DirectionLeft -> -1
        Key.DirectionRight -> 1
        Key.DirectionUp -> if (across > 0) -across else return@onKeyEvent false
        Key.DirectionDown -> if (across > 0) across else return@onKeyEvent false
        else -> return@onKeyEvent false
    }
    if (event.type != KeyEventType.KeyDown) return@onKeyEvent true
    var at = choices.indexOfFirst { it.value == chosen } + by
    while (at in choices.indices && !choices[at].enabled) at += by
    choices.getOrNull(at)?.let { onChoose(it.value) }
    true
}

/** Lays parts out in a row [gap] dp apart: each as wide as it asks, or, where they [fill] a width, sharing what is left alike. */
@Composable
private fun Shared(modifier: Modifier, fill: Boolean, gap: Int, content: @Composable () -> Unit) {
    Layout(content, modifier) { parts, constraints ->
        val between = gap.dp.roundToPx()
        val asked = parts.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val gaps = between * (parts.size - 1).coerceAtLeast(0)
        val room = constraints.maxWidth - gaps
        val total = asked.sum()
        val widths = when {
            !constraints.hasBoundedWidth || parts.isEmpty() || !fill && total <= room -> asked
            // Too narrow for the names: each gives way by its own share.
            total > room -> asked.map { (it.toLong() * room / total).toInt() }
            else -> asked.mapIndexed { at, it -> it + (room - total) / parts.size + if (at < (room - total) % parts.size) 1 else 0 }
        }
        val placed = parts.mapIndexed { at, part -> part.measure(Constraints.fixedWidth(widths[at].coerceAtLeast(0))) }
        layout((widths.sum() + gaps).coerceAtLeast(constraints.minWidth), placed.maxOfOrNull { it.height } ?: 0) {
            var x = 0
            placed.forEach { it.place(x, 0); x += it.width + between }
        }
    }
}

/**
 * Changes how one document is shown (Live, Source, Split, Preview; Design, Code), floating at the top right of its pane.
 * What the whole program does is changed by a [ModeSelector]: the two share no code, so a
 * change to one never reaches the other.
 */
@Composable
public fun <T> ViewSwitch(views: List<Choice<T>>, shown: T, onShow: (T) -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    var within by remember { mutableStateOf(false) }
    val keyed = within && LocalInputModeManager.current.inputMode == InputMode.Keyboard
    // At rest it lets what it floats over show through.
    val strength by animateFloatAsState(if (pointed || keyed || Ditto.touch) 1f else 0.5f, tween(Ditto.motion.fast))
    Row(modifier.graphicsLayer { alpha = strength }.hoverable(source).onFocusChanged { within = it.hasFocus }.floating(Floating.Bar).height(if (Ditto.touch) 48.dp else 34.dp).padding(horizontal = 6.dp).selectableGroup().arrowsMove(views, shown, onShow), Arrangement.spacedBy(2.dp)) {
        FloatingContent {
            views.forEach { view ->
                val on = view.value == shown
                Tooltip(view.tip) {
                    Box(
                        Modifier.fillMaxHeight().choosable(RectangleShape, on, view.enabled, Role.Tab) { onShow(view.value) }.padding(horizontal = 10.dp).width(IntrinsicSize.Max),
                        Alignment.Center,
                    ) {
                        LitWord(view.name, on)
                        if (on) Box(Modifier.align(Alignment.BottomCenter).lineUnder(Ditto.colors.primary))
                    }
                }
            }
        }
    }
}
