package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A small toggle, filter or tag, of which several can be on. It keeps an outline while off, as nothing lies behind it.
 * [dot] is a colour of its own, [opensMenu] gives it an arrow, and [onRemove] a cross at its end. With [onDot]
 * the dot presses by itself, to choose another colour, named [dotName].
 *
 * On a page, as filters above a list, it is Material 3's, 32 high and round while on: inside [DittoPage]. A dialog's own is 40.
 */
@Composable
public fun Chip(
    text: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dot: Color = Color.Unspecified,
    opensMenu: Boolean = false,
    enabled: Boolean = true,
    onRemove: (() -> Unit)? = null,
    onDot: (() -> Unit)? = null,
    dotName: String = Ditto.words.colour,
    /** Why it can't be pressed, in a tooltip while it is not [enabled]. */
    why: String = "",
): Unit = Reasoned(enabled, why, modifier) { place ->
    val look = ChipLook.here(on)
    ChipFace(
        text, on, look, place, icon, dot, opensMenu, onRemove, onDot = onDot, dotName = dotName,
        pressed = Modifier.switchable(look.shape, on, enabled, ground = if (on) Ditto.colors.secondaryContainer else Color.Transparent, onChange = onChange),
    )
}

/**
 * A [Chip] with a [color] of its own, as each channel painted into has: a dot of it, and while it is on an outline and a
 * tint of it too. [onRemove], [onDot] and [dotName] are as there.
 */
@Composable
public fun Chip(
    text: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onRemove: (() -> Unit)? = null,
    onDot: (() -> Unit)? = null,
    dotName: String = Ditto.words.colour,
    /** Why it can't be pressed, in a tooltip while it is not [enabled]. */
    why: String = "",
): Unit = Reasoned(enabled, why, modifier) { place ->
    val look = ChipLook.here(on)
    ChipFace(
        text, on, look, place, null, if (on) color else color.copy(alpha = color.alpha / 2), false, onRemove, onDot = onDot, dotName = dotName,
        ink = if (on) Ditto.colors.onSurface else Ditto.colors.onSurfaceVariant, line = if (on) color else Ditto.colors.outlineVariant,
        pressed = Modifier.switchable(look.shape, on, enabled, ground = if (on) color.copy(alpha = color.alpha * CHIP_TINT) else Color.Transparent, onChange = onChange),
    )
}

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun Chip(
    text: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, dot: Color = Color.Unspecified, opensMenu: Boolean = false, enabled: Boolean = true,
    onRemove: (() -> Unit)? = null, onDot: (() -> Unit)? = null, dotName: String = Ditto.words.colour,
): Unit = Chip(text, on, onChange, modifier, icon, dot, opensMenu, enabled, onRemove, onDot, dotName, "")

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun Chip(
    text: String, on: Boolean, onChange: (Boolean) -> Unit, color: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onRemove: (() -> Unit)? = null, onDot: (() -> Unit)? = null,
    dotName: String = Ditto.words.colour,
): Unit = Chip(text, on, onChange, color, modifier, enabled, onRemove, onDot, dotName, "")

/** [content] in a tooltip that says [why] while it is off, and with nothing round it else. What it is given goes on it. */
@Composable
private fun Reasoned(enabled: Boolean, why: String, modifier: Modifier, content: @Composable (Modifier) -> Unit) {
    if (enabled || why.isEmpty()) content(modifier) else Tooltip(why, modifier) { content(Modifier) }
}

private const val CHIP_TINT = 0.2f
private val CHIP = RoundedCornerShape(8.dp)
private val PAGE_CHIP = RoundedCornerShape(12.dp)

/** A chip's sizes: [side] is its padding beside its word and [iconSide] beside an icon, [mark] the size of its check, arrow and cross. */
internal class ChipLook(
    val height: Dp, val side: Dp, val iconSide: Dp = side, val crossSide: Dp = 4.dp, val gap: Dp = 6.dp, val shape: Shape = CHIP, val icon: Dp = 16.dp, val mark: Dp = 14.dp, val page: Boolean = false,
) {
    companion object {
        /** Those of a chip standing here, [on] or not. */
        @Composable
        fun here(on: Boolean): ChipLook = when {
            LocalPage.current -> ChipLook(32.dp, 16.dp, 8.dp, 8.dp, 4.dp, if (on) CircleShape else PAGE_CHIP, 18.dp, 18.dp, page = true)
            Ditto.touch -> ChipLook(40.dp, 16.dp, icon = Ditto.sizes.smallIcon)
            else -> ChipLook(Ditto.sizes.control, 10.dp, icon = Ditto.sizes.smallIcon)
        }
    }
}

@Composable
internal fun ChipFace(
    text: String, on: Boolean, look: ChipLook, modifier: Modifier, icon: ImageVector?, dot: Color, opensMenu: Boolean, onRemove: (() -> Unit)?, pressed: Modifier,
    onDot: (() -> Unit)? = null, dotName: String = "",
    ink: Color = if (on) Ditto.colors.onSecondaryContainer else if (look.page) Ditto.quietInk else Ditto.ink, line: Color = if (on) Color.Transparent else Ditto.colors.outlineVariant,
) {
    // On a page the check takes the icon's place; a dot stays, as its colour says which chip it is.
    val shown = if (look.page && on) null else icon
    val dotted = dot != Color.Unspecified
    // On a page a press on the cross or the dot reaches further than the 18 it is drawn in.
    val part = if (look.page) Modifier.size(look.mark).requiredSize(24.dp) else Modifier.size(20.dp)
    Row(
        modifier.height(look.height).then(pressed).insideLine(1.dp, line, look.shape)
            .padding(start = if (dotted || shown != null || on) look.iconSide else look.side, end = if (onRemove != null) look.crossSide else if (opensMenu) look.iconSide else look.side),
        Arrangement.spacedBy(look.gap), Alignment.CenterVertically,
    ) {
        when {
            dotted && onDot != null -> Tooltip(dotName) {
                Box(part.semantics { contentDescription = dotName }.pressable(CircleShape, onClick = onDot), Alignment.Center) { Box(Modifier.size(12.dp).background(dot, CircleShape)) }
            }
            dotted -> Box(if (look.page) Modifier.size(look.icon) else Modifier, Alignment.Center) { Box(Modifier.size(8.dp).background(dot, CircleShape)) }
            shown != null -> Icon(shown, null, size = look.icon, tint = ink)
            on -> Icon(DittoIcons.Check, null, size = look.mark, tint = ink)
        }
        Text(text, style = Ditto.controlLabel, color = ink)
        if (opensMenu) Icon(DittoIcons.KeyboardArrowDown, null, size = look.mark, tint = ink)
        if (onRemove != null) Box(part.pressable(RoundedCornerShape(6.dp), onClick = onRemove), Alignment.Center) {
            Icon(DittoIcons.Close, Ditto.words.remove(text), size = look.mark, tint = ink)
        }
    }
}
