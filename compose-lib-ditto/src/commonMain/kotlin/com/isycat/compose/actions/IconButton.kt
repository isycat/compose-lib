package com.isycat.compose.actions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.Side
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.popups.Tooltip
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Icon

/** The sizes an icon button comes in, by where it stands. */
public enum class IconSize {
    /** Inside a field, a row or a heading. */
    Small,
    Normal,
    /** In an action bar, and the bare eye over a view. */
    Tool,
}

/**
 * An action known by its icon alone: its [name] and [keys] are the tooltip, and what a screen reader says. [on] fills
 * its box; [opensMenu] gives it the small corner triangle.
 */
@Composable
public fun IconButton(
    icon: ImageVector,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: IconSize = IconSize.Normal,
    keys: List<String> = emptyList(),
    on: Boolean = false,
    enabled: Boolean = true,
    opensMenu: Boolean = false,
    tint: Color = Color.Unspecified,
    tipSide: Side = Side.Below,
) {
    Tooltip(name, modifier, keys, tipSide) {
        IconButtonFace(icon, name, size, on, opensMenu, tint, Modifier.pressable(size.shape(), enabled, Role.Button, ground = if (on) Ditto.colors.primaryContainer else Color.Transparent, onClick = onClick))
    }
}

/** An icon button's box and icon, [pressed] being what makes it one. */
@Composable
internal fun IconButtonFace(icon: ImageVector, name: String, size: IconSize, on: Boolean, opensMenu: Boolean, tint: Color, pressed: Modifier) {
    val ink = when {
        tint != Color.Unspecified -> tint
        on -> Ditto.colors.accentText
        else -> Ditto.quietInk
    }
    val corner = Ditto.colors.onSurfaceVariant
    Box(
        Modifier.size(size.box()).then(pressed).then(if (on) Modifier.semantics { selected = true } else Modifier)
            .then(if (opensMenu) Modifier.drawWithContent { drawContent(); drawCorner(corner) } else Modifier),
        Alignment.Center,
    ) { Icon(icon, name, size = size.icon(), tint = ink) }
}

/** The mark of a button that holds more under it: a triangle in its bottom right corner. */
private fun DrawScope.drawCorner(color: Color) {
    val right = size.width - 3.dp.toPx()
    val foot = size.height - 3.dp.toPx()
    val side = 6.dp.toPx()
    drawPath(Path().apply { moveTo(right, foot); lineTo(right - side, foot); lineTo(right, foot - side); close() }, color)
}

@Composable
internal fun IconSize.box(): Dp = when (this) {
    IconSize.Small -> if (Ditto.touch) 40.dp else 20.dp
    IconSize.Normal -> Ditto.sizes.control
    IconSize.Tool -> if (Ditto.touch) 48.dp else 36.dp
}

@Composable
private fun IconSize.icon(): Dp = when (this) {
    IconSize.Small -> if (Ditto.touch) 20.dp else 14.dp
    IconSize.Normal -> Ditto.sizes.icon
    IconSize.Tool -> if (Ditto.touch) 24.dp else 20.dp
}

private fun IconSize.shape() = RoundedCornerShape(if (this == IconSize.Small) 6.dp else 8.dp)
