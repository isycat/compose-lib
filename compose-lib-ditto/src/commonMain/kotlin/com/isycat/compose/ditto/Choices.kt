package com.isycat.compose.ditto

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * One of a few to choose from: its [name], and its [icon] beside it, or alone where [iconOnly], the name then its tooltip. A
 * [picture] stands in the icon's place and size, in its own colours, for what is told by its looks, as a game's symbols.
 */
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
    public val picture: (@Composable () -> Unit)? = null,
    /**
     * What having chosen it means, for a level such as Error, Warning or Off: while it is chosen its ground, icon and word
     * are in the colours of this tone, and [Tone.Quiet] is grey. In a [SegmentedChoice] or a [ButtonGroup]; else it is as any other.
     */
    public val tone: Tone? = null,
) {
    @Deprecated("Kept for programs built against 1.0.46", level = DeprecationLevel.HIDDEN)
    public constructor(value: T, name: String, icon: ImageVector? = null, iconOnly: Boolean = false, color: Color = Color.Unspecified, enabled: Boolean = true, tip: String = "", picture: (@Composable () -> Unit)? = null) :
        this(value, name, icon, iconOnly, color, enabled, tip, picture, null)

    @Deprecated("Kept for programs built against 1.0.17", level = DeprecationLevel.HIDDEN)
    public constructor(value: T, name: String, icon: ImageVector? = null, iconOnly: Boolean = false, color: Color = Color.Unspecified, enabled: Boolean = true, tip: String = "") :
        this(value, name, icon, iconOnly, color, enabled, tip, null, null)
}

/** The picture or icon of [choice], [size] large; it says the name where that is not written beside it. */
@Composable
private fun <T> ChoiceMark(choice: Choice<T>, size: Dp, tint: Color) {
    val said = choice.name.takeIf { choice.iconOnly }
    if (choice.picture == null) choice.icon?.let { Icon(it, said, size = size, tint = tint) }
    else Box(Modifier.size(size).alpha(if (choice.enabled) 1f else 0.38f).then(if (said == null) Modifier else Modifier.semantics { contentDescription = said }), Alignment.Center) { choice.picture() }
}

/**
 * Two to six [choices] side by side with one [chosen], for compact views: the narrow panels of dense rows beside or over
 * the work. One track with a line round it. [fill] shares out the width it is given by the length of the names.
 *
 * Where the names don't fit side by side it is a [SelectField] instead, for as long as that is so: a name is never cut.
 *
 * Settings pages and dialogs take a [ButtonGroup] instead, and how a document is shown a [ViewSwitch].
 */
@Composable
public fun <T> SegmentedChoice(choices: List<Choice<T>>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier = Modifier, fill: Boolean = false) {
    val fits = rememberFits(choices)
    if (!fits.now) return ChoiceField(choices, chosen, onChoose, modifier.then(fits.measured))
    RowChoice(choices.filter { it.enabled }.map { it.name to it.value }, choices.firstOrNull { it.value == chosen }?.name, true, onChoose)
    val stops = rememberStops(choices.size)
    val at = choices.indexOfFirst { it.value == chosen }
    val sliding = rememberSlidingGround(at, chosenGround(choices.getOrNull(at)?.tone))
    ChoiceTrack(modifier.then(fits.measured).selectableGroup().arrowsMove(choices, chosen, onChoose, stops), fill, sliding.under, fits) {
        choices.forEachIndexed { at, choice ->
            val on = choice.value == chosen
            Segment(choice, on, fill, sliding.on(at), Modifier.focusRequester(stops[at]).choosable(TRACK, on, choice.enabled) { onChoose(choice.value) })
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
    ChoiceTrack(modifier.oneStop(arrows = true), fill) {
        choices.forEach { choice ->
            val lit = choice.value in on
            Segment(choice, lit, fill, Modifier, Modifier.switchable(TRACK, lit, choice.enabled, ground = segmentGround(lit)) { onChange(if (it) on + choice.value else on - choice.value) })
        }
    }
}

private val TRACK = RoundedCornerShape(8.dp)

/** The ground of the one chosen, which is the same everywhere but where its [tone] says something. */
@Composable
private fun chosenGround(tone: Tone?): Color = Ditto.colors.let {
    when (tone) {
        null, Tone.Chosen -> it.secondaryContainer
        Tone.Quiet -> it.quietChosen
        Tone.Good -> it.successContainer
        Tone.Warning -> it.warningContainer
        Tone.Failed -> it.errorContainer
        Tone.Outside -> it.tertiaryContainer
    }
}

/** The icon and word on [chosenGround]. */
@Composable
private fun chosenInk(tone: Tone?): Color = when (tone) {
    null, Tone.Chosen -> Ditto.colors.onSecondaryContainer
    Tone.Quiet -> Ditto.colors.onSurface
    else -> tone.ink()
}

@Composable
private fun segmentGround(on: Boolean) = if (on) Ditto.colors.secondaryContainer else Color.Transparent

@Composable
private fun ChoiceTrack(modifier: Modifier, fill: Boolean, under: Modifier = Modifier, fits: Fits? = null, content: @Composable () -> Unit) {
    // Inside, as a panel's body cuts off what a first row draws above itself.
    val drawn = modifier.keepsPress().background(Ditto.colors.surfaceContainer, TRACK).drawInsideLine(TRACK, 1.dp, Ditto.colors.outlineVariant).then(under)
    Shared(drawn, fill, 0, fits, content)
}

/** The ground of the one chosen, which slides from the last to the next. It stands at once where it first shows, and where the row itself changes. */
private class SlidingGround(first: Color, private val time: Int, private val scope: CoroutineScope) {
    private val placed = mutableMapOf<Int, Rect>()
    private val stands = Animatable(Rect.Zero, Rect.VectorConverter)
    private var shown = -1
    var color by mutableStateOf(first)
    private var to by mutableIntStateOf(-1)

    val under: Modifier = Modifier.drawBehind {
        if (to < 0) return@drawBehind
        val at = stands.value
        translate(at.left, at.top) { drawOutline(TRACK.createOutline(at.size, layoutDirection, this), color) }
    }

    /** For the part that lies in the track itself, as places are taken within what holds it. */
    fun on(index: Int): Modifier = Modifier.onPlaced {
        placed[index] = Rect(it.positionInParent(), it.size.toSize())
        if (index == to) goes(slides = false)
    }

    fun choose(index: Int) {
        to = index
        goes(slides = true)
    }

    private fun goes(slides: Boolean) {
        val place = placed[to] ?: return
        val same = shown == to
        if (same && stands.targetValue == place) return
        val from = shown
        shown = to
        scope.launch { if (slides && from >= 0 && !same) stands.animateTo(place, tween(time)) else stands.snapTo(place) }
    }
}

@Composable
private fun rememberSlidingGround(chosen: Int, color: Color): SlidingGround {
    val time = Ditto.motion.fast
    val scope = rememberCoroutineScope()
    val ground = remember(time) { SlidingGround(color, time, scope) }
    SideEffect {
        ground.color = color
        ground.choose(chosen)
    }
    return ground
}

@Composable
private fun <T> Segment(choice: Choice<T>, on: Boolean, fill: Boolean, placed: Modifier, pressed: Modifier) =
    ChoiceFace(choice, on, placed, pressed.height(Ditto.sizes.control).padding(horizontal = if (fill) 6.dp else if (Ditto.touch) 18.dp else 10.dp))

/** [placed] goes on the whole of it, which is what lies in the row: what [pressed] is on lies in its tooltip's box. */
@Composable
private fun <T> ChoiceFace(choice: Choice<T>, on: Boolean, placed: Modifier, pressed: Modifier) {
    val quiet = if (on) chosenInk(choice.tone) else Ditto.colors.onSurfaceVariant
    // Beside an icon the colour is the icon's alone, and the word is as any other choice's.
    val colored = choice.color != Color.Unspecified && !(on && choice.tone != null)
    val ink = if (colored && choice.icon == null && choice.picture == null) choice.color else quiet
    Tooltip(choice.tip.ifEmpty { if (choice.iconOnly) choice.name else "" }, placed) {
        Row(pressed, Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            ChoiceMark(choice, Ditto.controlIcon, if (colored) choice.color else quiet)
            if (!choice.iconOnly) Text(choice.name, style = Ditto.controlLabel, color = ink)
        }
    }
}

/**
 * Two to six [choices] as buttons side by side with one [chosen]: Material 3's connected button group, for settings
 * pages and dialogs, and wherever such buttons stand already. Compact views take a [SegmentedChoice]. Names that don't fit side by side make it a [SelectField].
 */
@Composable
public fun <T> ButtonGroup(choices: List<Choice<T>>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier = Modifier, fill: Boolean = false): Unit =
    ButtonGroup(choices, chosen, onChoose, modifier, fill, unchosen = "", wrong = false)

/** The same for a choice that must be made: [unchosen] is what it says as a list while none is, and [wrong] rings it as a field that is wrong. */
@Composable
internal fun <T> ButtonGroup(choices: List<Choice<T>>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier = Modifier, fill: Boolean = false, unchosen: String, wrong: Boolean) {
    val fits = rememberFits(choices)
    if (!fits.now) return ChoiceField(choices, chosen, onChoose, modifier.then(fits.measured), unchosen, wrong)
    RowChoice(choices.filter { it.enabled }.map { it.name to it.value }, choices.firstOrNull { it.value == chosen }?.name, true, onChoose)
    val height = Ditto.sizes.control
    val round = 16.dp.coerceAtMost(height / 2)
    val stops = rememberStops(choices.size)
    val ring = if (wrong) Modifier.insideLine(2.dp, Ditto.colors.error, RoundedCornerShape(round)) else Modifier
    Shared(modifier.then(ring).then(fits.measured).selectableGroup().arrowsMove(choices, chosen, onChoose, stops), fill, 2, fits) {
        choices.forEachIndexed { at, choice ->
            val on = choice.value == chosen
            val start = if (on || at == 0) round else 4.dp
            val end = if (on || at == choices.lastIndex) round else 4.dp
            ChoiceFace(
                choice, on, Modifier,
                Modifier.focusRequester(stops[at]).choosable(RoundedCornerShape(start, end, end, start), on, choice.enabled, ground = if (on) chosenGround(choice.tone) else Ditto.unchosen) { onChoose(choice.value) }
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
    val stops = rememberStops(choices.size)
    Column(modifier.fillMaxWidth().selectableGroup().arrowsMove(choices, chosen, onChoose, stops, across), Arrangement.spacedBy(6.dp)) {
        choices.chunked(across).forEachIndexed { row, line ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                line.forEachIndexed { at, choice ->
                    val on = choice.value == chosen
                    val ink = if (on) Ditto.colors.accentText else Ditto.colors.onSurfaceVariant
                    Tooltip(choice.tip.ifEmpty { if (choice.iconOnly) choice.name else "" }, Modifier.weight(1f)) {
                        Column(
                            Modifier.fillMaxWidth().height(64.dp).focusRequester(stops[row * across + at]).choosable(TILE, on, choice.enabled, ground = if (on) Ditto.colors.primaryContainer else Ditto.colors.well) { onChoose(choice.value) }.padding(top = 8.dp, bottom = 6.dp),
                            Arrangement.SpaceBetween, Alignment.CenterHorizontally,
                        ) {
                            ChoiceMark(choice, 24.dp, if (choice.color != Color.Unspecified) choice.color else ink)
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

/** Where the keyboard goes for each of [count] choices. */
@Composable
internal fun rememberStops(count: Int): List<FocusRequester> = remember(count) { List(count) { FocusRequester() } }

/**
 * One stop for Tab, at the choice made. Left and Right move the choice and apply it at once, and Up and Down where there are
 * lines of them, [across] in each; the keyboard goes along to its place in [stops].
 */
private fun <T> Modifier.arrowsMove(choices: List<Choice<T>>, chosen: T, onChoose: (T) -> Unit, stops: List<FocusRequester>, across: Int = 0): Modifier = oneStop {
    val at = choices.indexOfFirst { it.value == chosen && it.enabled }
    stops.getOrNull(if (at >= 0) at else choices.indexOfFirst { it.enabled })
}.onKeyEvent { event ->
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
    choices.getOrNull(at)?.let {
        onChoose(it.value)
        stops[at].requestFocus()
    }
    true
}

/** How long the longest of [asked] may be for all of them to fit in [room]. */
internal fun longest(asked: List<Int>, room: Int): Int {
    var left = room
    asked.sorted().forEachIndexed { at, one ->
        val share = left / (asked.size - at)
        if (one > share) return share
        left -= one
    }
    return asked.maxOrNull() ?: 0
}

/** Whether choices fit side by side where they stand: known once they were laid out, from what they [asks] for and the room there is. */
private class Fits {
    private var needs by mutableIntStateOf(0)
    private var room by mutableIntStateOf(Constraints.Infinity)

    val now: Boolean get() = needs <= room

    fun asks(width: Int, within: Constraints) {
        needs = width
        if (within.hasBoundedWidth) room = within.maxWidth
    }

    /** Goes on hearing of the room while a list stands in their place. */
    val measured: Modifier = Modifier.layout { measurable, constraints ->
        if (constraints.hasBoundedWidth) room = constraints.maxWidth
        val placed = measurable.measure(constraints)
        layout(placed.width, placed.height) { placed.place(0, 0) }
    }
}

/** [Fits] for [choices], worked out anew where what they show or its size changes. */
@Composable
private fun rememberFits(choices: List<Choice<*>>): Fits = remember(choices.map { Triple(it.name, it.icon, it.iconOnly) }, Ditto.sizes, Ditto.controlLabel, LocalDensity.current) { Fits() }

/** [choices] as a list, where they don't fit side by side. */
@Composable
private fun <T> ChoiceField(choices: List<Choice<T>>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier, unchosen: String = "", wrong: Boolean = false) = SelectField(
    choices.map { choice -> Option(choice.value, choice.name, choice.icon, enabled = choice.enabled, iconColor = choice.color).also { it.tip = choice.tip } },
    chosen, onChoose, "", modifier.fillMaxWidth(), unchosen, error = if (wrong) "" else null,
)

/** Lays parts out in a row [gap] dp apart: each as wide as it asks, or, where they [fill] a width, sharing what is left alike. */
@Composable
private fun Shared(modifier: Modifier, fill: Boolean, gap: Int, fits: Fits? = null, content: @Composable () -> Unit) {
    Layout(content, modifier) { parts, constraints ->
        val between = gap.dp.roundToPx()
        val asked = parts.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val gaps = between * (parts.size - 1).coerceAtLeast(0)
        val room = constraints.maxWidth - gaps
        val total = asked.sum()
        fits?.asks(total + gaps, constraints)
        val widths = when {
            !constraints.hasBoundedWidth || parts.isEmpty() || !fill && total <= room -> asked
            // Too narrow for the names: the longest give way, down to one width, so that none is squeezed out.
            total > room -> {
                val most = longest(asked, room.coerceAtLeast(0))
                asked.map { minOf(it, most) }
            }
            else -> asked.mapIndexed { at, it -> it + (room - total) / parts.size + if (at < (room - total) % parts.size) 1 else 0 }
        }
        val placed = parts.mapIndexed { at, part -> part.measure(Constraints.fixedWidth(widths[at].coerceAtLeast(0))) }
        layout((widths.sum() + gaps).coerceAtLeast(constraints.minWidth), placed.maxOfOrNull { it.height } ?: 0) {
            // Never drawn cut, not even until the list takes its place.
            if (fits?.now == false) return@layout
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
    val stops = rememberStops(views.size)
    Row(modifier.graphicsLayer { alpha = strength }.hoverable(source).onFocusChanged { within = it.hasFocus }.floating(Floating.Bar).height(if (Ditto.touch) 48.dp else 34.dp).padding(horizontal = 6.dp).selectableGroup().arrowsMove(views, shown, onShow, stops), Arrangement.spacedBy(2.dp)) {
        FloatingContent {
            views.forEachIndexed { at, view ->
                val on = view.value == shown
                Tooltip(view.tip) {
                    Box(
                        Modifier.fillMaxHeight().focusRequester(stops[at]).choosable(RectangleShape, on, view.enabled, Role.Tab) { onShow(view.value) }.padding(horizontal = 10.dp).width(IntrinsicSize.Max),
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
