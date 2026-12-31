package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A quiet button that opens the menu its [text] names, in a [ViewBar] or over a view: "Brushes". It is lit while what it
 * names is [on], as a preview that is shown.
 */
@Composable
public fun MenuButton(text: String, icon: ImageVector, modifier: Modifier = Modifier, on: Boolean = false, enabled: Boolean = true, tip: String = "", entries: () -> List<MenuEntry>) {
    MenuButton(text, icon, modifier, on, enabled, tip, words = true, arrow = true, floats = false, entries)
}

/**
 * Without [words] its icon stands alone, with its [arrow] close behind it, and its [text] is what it is called. For a
 * pointer it is then no wider than the two need, as that is for a bar that has run out of room. One that [floats] over a
 * view rests in the grey of a [ModeSelector]'s modes that are off, beside which it stands, until it is pointed at or open.
 */
@Composable
internal fun MenuButton(text: String, icon: ImageVector, modifier: Modifier, on: Boolean, enabled: Boolean, tip: String, words: Boolean, arrow: Boolean, floats: Boolean, entries: () -> List<MenuEntry>) {
    var opened by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val ink = if (on) Ditto.colors.accentText else if (floats && !opened && !(pointed && enabled)) Ditto.colors.onSurfaceVariant else Ditto.colors.onSurface
    val ground = if (on) Ditto.colors.primaryContainer else if (opened) Ditto.colors.statePressed else Color.Transparent
    val sides = when {
        words || Ditto.touch -> PaddingValues(start = 8.dp, end = if (arrow) 6.dp else 8.dp)
        arrow -> PaddingValues(start = 3.dp, end = 1.dp)
        else -> PaddingValues(horizontal = 5.dp)
    }
    MenuDoor(tip, modifier, 200.dp, entries, { opened = it }) { open ->
        Row(
            Modifier.height(if (Ditto.touch) 48.dp else 26.dp).pressable(RoundedCornerShape(5.dp), enabled, source = source, ground = ground, onClick = open)
                .then(if (words) Modifier else Modifier.semantics { contentDescription = text }).padding(sides),
            Arrangement.spacedBy(if (words || Ditto.touch) 6.dp else 0.dp), Alignment.CenterVertically,
        ) {
            Icon(icon, null, size = Ditto.sizes.smallIcon, tint = ink)
            if (words) Text(text, style = (if (Ditto.touch) Ditto.type.label else Ditto.type.small).copy(fontWeight = FontWeight.Medium), color = ink)
            if (arrow) Icon(DittoIcons.KeyboardArrowDown, null, size = if (Ditto.touch) 16.dp else 14.dp, tint = ink)
        }
    }
}

/** The way back from what was opened out of something else, at the start of a [ViewBar]: an arrow and the [name] of that. */
@Composable
public fun BackButton(name: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val says = Ditto.words.backTo(name)
    Row(
        modifier.height(if (Ditto.touch) 48.dp else 26.dp).pressable(RoundedCornerShape(5.dp), onClick = onBack).clearAndSetSemantics {
            contentDescription = says
            role = Role.Button
            onClick {
                onBack()
                true
            }
        }.padding(start = 8.dp, end = 6.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        Icon(DittoIcons.ArrowBack, null, size = Ditto.sizes.smallIcon, tint = Ditto.colors.primary)
        Text(name, style = (if (Ditto.touch) Ditto.type.label else Ditto.type.small).copy(fontWeight = FontWeight.Medium), color = Ditto.colors.onSurface)
    }
}

/** A quiet button with an [icon] and how many of it there are, which opens the menu that sets it: how many play the game. [name] says it whole, and [why] after it what keeps it from being pressed while it is not [enabled]. */
@Composable
public fun CountButton(icon: ImageVector, count: Int, name: String, modifier: Modifier = Modifier, enabled: Boolean = true, why: String = "", entries: () -> List<MenuEntry>) {
    MenuDoor(namedTip(name, enabled, why), modifier, 0.dp, entries) { open ->
        Row(
            Modifier.height(Ditto.sizes.button).pressable(RoundedCornerShape(8.dp), enabled, onClick = open).semantics { contentDescription = name }.padding(horizontal = 6.dp),
            Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
        ) {
            Icon(icon, null, size = Ditto.sizes.smallIcon)
            Text("$count", style = Ditto.type.label.copy(fontFeatureSettings = "tnum"), color = Ditto.quietInk)
        }
    }
}

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun CountButton(icon: ImageVector, count: Int, name: String, modifier: Modifier = Modifier, enabled: Boolean = true, entries: () -> List<MenuEntry>): Unit = CountButton(icon, count, name, modifier, enabled, "", entries)

/**
 * One kind of snapping: the [magnet] turns it [on] for good, and beside it stands its [step], picked from [steps]. [icon]
 * is what it snaps, [tip] says what the magnet does, and [name] is what the step is called. While it is not [enabled], [why] says so.
 */
@Composable
public fun SnapField(magnet: ImageVector, icon: ImageVector, step: String, on: Boolean, onChange: (Boolean) -> Unit, name: String, tip: String, modifier: Modifier = Modifier, enabled: Boolean = true, why: String = "", steps: () -> List<MenuEntry>) {
    val shape = RoundedCornerShape(8.dp)
    val height = if (Ditto.touch) 40.dp else 24.dp
    val ink = if (on) Ditto.colors.onSurface else Ditto.colors.onSurfaceVariant
    Row(modifier.height(height).background(Ditto.colors.well, shape), verticalAlignment = Alignment.CenterVertically) {
        IconButton(magnet, tip, { onChange(!on) }, size = IconSize.Small, on = on, enabled = enabled, why = why)
        MenuDoor(if (enabled) "" else why, Modifier, 0.dp, steps) { open ->
            Row(
                Modifier.height(height).pressable(shape, enabled, onClick = open).semantics { contentDescription = "$name: $step" }.padding(start = 4.dp, end = 6.dp),
                Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
            ) {
                Icon(icon, null, size = small(), tint = ink)
                Text(step, style = (if (Ditto.touch) Ditto.type.label else Ditto.type.small).copy(fontFeatureSettings = "tnum"), color = ink)
                Icon(DittoIcons.KeyboardArrowDown, null, size = small())
            }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun SnapField(magnet: ImageVector, icon: ImageVector, step: String, on: Boolean, onChange: (Boolean) -> Unit, name: String, tip: String, modifier: Modifier = Modifier, enabled: Boolean = true, steps: () -> List<MenuEntry>): Unit =
    SnapField(magnet, icon, step, on, onChange, name, tip, modifier, enabled, "", steps)

/**
 * Figures over a view, as how long its frames take, one of [lines] under another with the first the heaviest. White with a
 * shadow, so that they read on any picture. They take no press.
 */
@Composable
public fun ViewFigures(lines: List<String>, modifier: Modifier = Modifier): Unit = ViewFigures(modifier, lines.map { ViewFigure(it) })

/** A line of [ViewFigures]: [beside] is quieter, as what it may take at most, and it is coloured once [over] that. */
@Stable
public class ViewFigure(public val text: String, public val beside: String = "", public val over: Boolean = false)

/** [ViewFigures] of which some say how much there may be of them. */
@Composable
public fun ViewFigures(modifier: Modifier, figures: List<ViewFigure>) {
    val near = shadow(Color.Black.copy(alpha = 0.9f), 1.dp, 2.dp)
    val wide = shadow(Color.Black.copy(alpha = 0.55f), 0.dp, 5.dp)
    val style = Ditto.type.caption.copy(color = Color.White, lineHeight = 15.sp, fontFeatureSettings = "tnum")
    Column(modifier) {
        val over = Ditto.colors.error
        figures.forEachIndexed { at, figure ->
            val weight = if (at == 0) style.copy(fontWeight = FontWeight.SemiBold) else style
            val own = if (figure.over) weight.copy(color = over) else weight
            val line = if (figure.beside.isEmpty()) AnnotatedString(figure.text) else buildAnnotatedString {
                append(figure.text)
                withStyle(SpanStyle(Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Normal)) { append("  ${figure.beside}") }
            }
            Box {
                // A text has one shadow, so the wider one lies under a text of its own.
                BasicText(line, Modifier.clearAndSetSemantics {}, own.copy(shadow = wide), maxLines = 1, softWrap = false)
                BasicText(line, style = own.copy(shadow = near), maxLines = 1, softWrap = false)
            }
        }
    }
}

/** A shadow [blur] wide as a page's style has it: twice the deviation, which Compose works out of a radius. */
@Composable
internal fun shadow(color: Color, down: Dp, blur: Dp): Shadow = with(LocalDensity.current) {
    Shadow(color, Offset(0f, down.toPx()), ((blur.toPx() / 2 - 0.5f) / 0.57735f).coerceAtLeast(0.1f))
}

/** A [button] with the menu that its press opens. */
@Composable
private fun MenuDoor(tip: String, modifier: Modifier, least: Dp, entries: () -> List<MenuEntry>, onOpen: (Boolean) -> Unit = {}, button: @Composable (open: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(open) { onOpen(open) }
    Box(modifier.opensMenu()) {
        Tooltip(tip) { button { open = !open } }
        if (open) Menu({ open = false }, least = least, entries = entries)
    }
}

@Composable
private fun small(): Dp = if (Ditto.touch) 16.dp else 12.dp
