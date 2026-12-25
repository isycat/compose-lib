package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A small toggle, filter or tag, of which several can be on. It keeps an outline while off, as nothing lies behind it.
 * [dot] is a colour of its own, [opensMenu] gives it an arrow, and [onRemove] a cross at its end. With [onDot]
 * the dot presses by itself, to choose another colour, named [dotName]. [tone] is what it is filled in while on: where
 * being on is worth a warning or has cut something off, as a muted microphone has, it says so.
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
    tone: Tone = Tone.Chosen,
) {
    val height = if (Ditto.touch) 40.dp else Ditto.sizes.control
    ChipFace(text, on, height, modifier, icon, dot, opensMenu, onRemove, onDot = onDot, dotName = dotName, pressed = Modifier.switchable(CHIP, on, enabled, ground = if (on) tone.fill().first else Color.Transparent, onChange = onChange), ink = if (on) tone.fill().second else Ditto.ink)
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
) {
    val height = if (Ditto.touch) 40.dp else Ditto.sizes.control
    ChipFace(
        text, on, height, modifier, null, if (on) color else color.copy(alpha = color.alpha / 2), false, onRemove, onDot = onDot, dotName = dotName,
        ink = if (on) Ditto.colors.onSurface else Ditto.colors.onSurfaceVariant, line = if (on) color else Ditto.colors.outlineVariant,
        pressed = Modifier.switchable(CHIP, on, enabled, ground = if (on) color.copy(alpha = color.alpha * CHIP_TINT) else Color.Transparent, onChange = onChange),
    )
}

private const val CHIP_TINT = 0.2f
private val CHIP = RoundedCornerShape(8.dp)

@Composable
internal fun ChipFace(
    text: String, on: Boolean, height: Dp, modifier: Modifier, icon: ImageVector?, dot: Color, opensMenu: Boolean, onRemove: (() -> Unit)?, pressed: Modifier,
    side: Dp = if (Ditto.touch) 16.dp else 10.dp, onDot: (() -> Unit)? = null, dotName: String = "",
    ink: Color = if (on) Ditto.colors.onSecondaryContainer else Ditto.ink, line: Color = if (on) Color.Transparent else Ditto.colors.outlineVariant,
) {
    Row(
        modifier.height(height).then(pressed).insideLine(1.dp, line, CHIP)
            .padding(start = side, end = if (onRemove != null) 4.dp else side),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        when {
            dot != Color.Unspecified && onDot != null -> Tooltip(dotName) {
                Box(Modifier.size(20.dp).semantics { contentDescription = dotName }.pressable(CircleShape, onClick = onDot), Alignment.Center) { Box(Modifier.size(12.dp).background(dot, CircleShape)) }
            }
            dot != Color.Unspecified -> Box(Modifier.size(8.dp).background(dot, CircleShape))
            icon != null -> Icon(icon, null, size = Ditto.sizes.smallIcon, tint = ink)
            on -> Icon(DittoIcons.Check, null, size = 14.dp, tint = ink)
        }
        Text(text, style = Ditto.type.label, color = ink)
        if (opensMenu) Icon(DittoIcons.KeyboardArrowDown, null, size = 14.dp, tint = ink)
        if (onRemove != null) Box(Modifier.size(20.dp).pressable(RoundedCornerShape(6.dp), onClick = onRemove), Alignment.Center) {
            Icon(DittoIcons.Close, Ditto.words.remove(text), size = 14.dp, tint = ink)
        }
    }
}
