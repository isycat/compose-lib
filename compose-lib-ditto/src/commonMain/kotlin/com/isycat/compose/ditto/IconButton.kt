package com.isycat.compose.ditto

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The sizes an icon button comes in, by where it stands. */
public enum class IconSize {
    /** Inside a field, a row or a [Section]'s heading. */
    Small,
    /** Also every button in a panel's heading, whatever size it asks for. */
    Normal,
    /** In an action bar, and the bare eye over a view. */
    Tool,
}

/** Whether this is among the buttons of a panel's heading, which all have one size. */
internal val LocalInHeading = staticCompositionLocalOf { false }

/** The buttons of a panel's heading: compact on a page too, and [IconSize.Normal] whatever they ask for, so that they stand in the same columns in every panel. */
@Composable
internal fun HeadingButtons(content: @Composable () -> Unit) =
    DittoSized(DittoSizes.Compact) { CompositionLocalProvider(LocalInHeading provides true, content = content) }

/**
 * An action known by its icon alone: its [name] and [keys] are the tooltip, and what a screen reader says. [on] fills
 * its box; [opensMenu] gives it the small corner triangle. One that floats [bare] over a view, on no bar or panel, has a
 * soft dark shadow of its icon's own shape, so that it is seen over any picture.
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
    bare: Boolean = false,
    /** Why it can't be pressed, said after its name while it is not [enabled]. */
    why: String = "",
) {
    IconButtonOf(icon, name, onClick, modifier, size, keys, on, enabled, opensMenu, tint, tipSide, bare, null, why)
}

/** An [IconButton] that also shows the tone of what else does the same and has the same [source], as a panel's heading for its arrow. */
@Composable
internal fun IconButtonOf(
    icon: ImageVector, name: String, onClick: () -> Unit, modifier: Modifier, size: IconSize, keys: List<String>, on: Boolean, enabled: Boolean, opensMenu: Boolean, tint: Color, tipSide: Side, bare: Boolean,
    source: MutableInteractionSource?, why: String = "",
) {
    val sized = if (LocalInHeading.current) IconSize.Normal else size
    val own = source ?: remember { MutableInteractionSource() }
    val (words, written) = remember(name) { keysAtEnd(name) }
    Tooltip(namedTip(words, enabled, why), if (opensMenu) modifier.opensMenu() else modifier, keys.ifEmpty { listOfNotNull(written) }, tipSide) {
        IconButtonFace(icon, name, sized, on, opensMenu, tint, own, Modifier.pressable(sized.shape(), enabled, Role.Button, own, ground = if (on) Ditto.colors.primaryContainer else Color.Transparent, onClick = onClick), bare)
    }
}

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun IconButton(
    icon: ImageVector, name: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: IconSize = IconSize.Normal, keys: List<String> = emptyList(), on: Boolean = false, enabled: Boolean = true,
    opensMenu: Boolean = false, tint: Color = Color.Unspecified, tipSide: Side = Side.Below, bare: Boolean = false,
): Unit = IconButton(icon, name, onClick, modifier, size, keys, on, enabled, opensMenu, tint, tipSide, bare, "")

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun IconButton(
    icon: ImageVector, name: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: IconSize = IconSize.Normal, keys: List<String> = emptyList(), on: Boolean = false, enabled: Boolean = true,
    opensMenu: Boolean = false, tint: Color = Color.Unspecified, tipSide: Side = Side.Below,
): Unit = IconButton(icon, name, onClick, modifier, size, keys, on, enabled, opensMenu, tint, tipSide, false)

/** An icon button's box and icon, [pressed] being what makes it one, with the same [source]: its icon is brighter under the pointer. */
@Composable
internal fun IconButtonFace(icon: ImageVector, name: String, size: IconSize, on: Boolean, opensMenu: Boolean, tint: Color, source: MutableInteractionSource?, pressed: Modifier, bare: Boolean = false) {
    val pointed = source?.collectIsHoveredAsState()?.value == true
    val ink = when {
        tint != Color.Unspecified && tint != Ditto.quietInk -> tint
        on -> Ditto.colors.accentText
        pointed -> Ditto.ink
        else -> Ditto.quietInk
    }
    // Far quieter than the icon: it says that there is more, and is not to be looked at.
    val corner = Ditto.colors.outlineVariant
    // In the smallest box it is nearer the edge and smaller, or it would lie on the icon.
    val tight = size.box() - size.icon() < 8.dp
    Box(
        // The mark is outside of what is pressed, whose round corners would cut its own off.
        Modifier.size(size.box()).then(if (opensMenu) Modifier.drawWithContent { drawContent(); drawCorner(corner, 1.dp, if (tight) 4.dp else 8.dp) } else Modifier)
            .then(pressed).then(if (on) Modifier.semantics { selected = true } else Modifier),
        Alignment.Center,
    ) {
        if (bare) IconShadow(icon, size.icon())
        Icon(icon, name, size = size.icon(), tint = ink)
    }
}

/** Black at 80%, 1 below the icon and spread by a deviation of 2, as the design's drop-shadow of 2 has it. */
@Composable
internal fun IconShadow(icon: ImageVector, size: Dp, modifier: Modifier = Modifier, color: Color = Color.Black.copy(alpha = 0.8f), down: Dp = 1.dp, deviation: Dp = 2.dp): Unit = Icon(
    icon, null,
    modifier.offset(y = down).graphicsLayer {
        val radius = ((deviation.toPx() - 0.5f) / 0.57735f).coerceAtLeast(0.1f)
        renderEffect = BlurEffect(radius, radius, TileMode.Decal)
    },
    size, color,
)

/** The mark of a button that holds more under it: a triangle of [length] in its bottom right corner, [away] from the edges. It never touches the icon. */
private fun DrawScope.drawCorner(color: Color, away: Dp, length: Dp) {
    val right = size.width - away.toPx()
    val foot = size.height - away.toPx()
    val side = length.toPx()
    drawPath(Path().apply { moveTo(right, foot); lineTo(right - side, foot); lineTo(right, foot - side); close() }, color)
}

@Composable
internal fun IconSize.box(): Dp = when (this) {
    IconSize.Small -> if (Ditto.touch) 40.dp else 20.dp
    IconSize.Normal -> Ditto.sizes.control
    IconSize.Tool -> if (Ditto.touch) 48.dp else 36.dp
}

@Composable
internal fun IconSize.icon(): Dp = when (this) {
    IconSize.Small -> if (Ditto.touch) 20.dp else 14.dp
    IconSize.Normal -> Ditto.sizes.icon
    IconSize.Tool -> if (Ditto.touch) 24.dp else 20.dp
}

internal fun IconSize.shape() = RoundedCornerShape(if (this == IconSize.Small) 6.dp else 8.dp)
