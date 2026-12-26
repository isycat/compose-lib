package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A quiet button that opens the menu its [text] names, in a [ViewBar] or over a view: "Brushes". It is lit while what it
 * names is [on], as a preview that is shown.
 */
@Composable
public fun MenuButton(text: String, icon: ImageVector, modifier: Modifier = Modifier, on: Boolean = false, enabled: Boolean = true, tip: String = "", entries: () -> List<MenuEntry>) {
    val ink = if (on) Ditto.colors.accentText else Ditto.colors.onSurface
    val quiet = if (on) ink else Ditto.quietInk
    MenuDoor(tip, modifier, 200.dp, entries) { open ->
        Row(
            Modifier.height(if (Ditto.touch) 48.dp else 26.dp).pressable(RoundedCornerShape(5.dp), enabled, ground = if (on) Ditto.colors.primaryContainer else Color.Transparent, onClick = open).padding(start = 8.dp, end = 6.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            Icon(icon, null, size = Ditto.sizes.smallIcon, tint = quiet)
            Text(text, style = (if (Ditto.touch) Ditto.type.label else Ditto.type.small).copy(fontWeight = FontWeight.Medium), color = ink)
            Icon(DittoIcons.KeyboardArrowDown, null, size = small(), tint = quiet)
        }
    }
}

/** A quiet button with an [icon] and how many of it there are, which opens the menu that sets it: how many play the game. [name] says it whole. */
@Composable
public fun CountButton(icon: ImageVector, count: Int, name: String, modifier: Modifier = Modifier, enabled: Boolean = true, entries: () -> List<MenuEntry>) {
    MenuDoor(name, modifier, 0.dp, entries) { open ->
        Row(
            Modifier.height(Ditto.sizes.button).pressable(RoundedCornerShape(8.dp), enabled, onClick = open).semantics { contentDescription = name }.padding(horizontal = 6.dp),
            Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
        ) {
            Icon(icon, null, size = Ditto.sizes.smallIcon)
            Text("$count", style = Ditto.type.label.copy(fontFeatureSettings = "tnum"), color = Ditto.quietInk)
        }
    }
}

/**
 * One kind of snapping: the [magnet] turns it [on] for good, and beside it stands its [step], picked from [steps]. [icon]
 * is what it snaps, [tip] says what the magnet does, and [name] is what the step is called.
 */
@Composable
public fun SnapField(magnet: ImageVector, icon: ImageVector, step: String, on: Boolean, onChange: (Boolean) -> Unit, name: String, tip: String, modifier: Modifier = Modifier, enabled: Boolean = true, steps: () -> List<MenuEntry>) {
    val shape = RoundedCornerShape(8.dp)
    val height = if (Ditto.touch) 40.dp else 24.dp
    val ink = if (on) Ditto.colors.onSurface else Ditto.colors.onSurfaceVariant
    Row(modifier.height(height).background(Ditto.colors.well, shape), verticalAlignment = Alignment.CenterVertically) {
        IconButton(magnet, tip, { onChange(!on) }, size = IconSize.Small, on = on, enabled = enabled)
        MenuDoor("", Modifier, 0.dp, steps) { open ->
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

/**
 * Figures over a view, as how long its frames take, one of [lines] under another with the first the heaviest. White with a
 * shadow, so that they read on any picture. They take no press.
 */
@Composable
public fun ViewFigures(lines: List<String>, modifier: Modifier = Modifier) {
    val near = shadow(0.9f, 1.dp, 2.dp)
    val wide = shadow(0.55f, 0.dp, 5.dp)
    val style = Ditto.type.caption.copy(color = Color.White, lineHeight = 15.sp, fontFeatureSettings = "tnum")
    Column(modifier) {
        lines.forEachIndexed { at, line ->
            val own = if (at == 0) style.copy(fontWeight = FontWeight.SemiBold) else style
            Box {
                // A text has one shadow, so the wider one lies under a text of its own.
                BasicText(line, Modifier.clearAndSetSemantics {}, own.copy(shadow = wide), maxLines = 1, softWrap = false)
                BasicText(line, style = own.copy(shadow = near), maxLines = 1, softWrap = false)
            }
        }
    }
}

/** A black shadow [blur] wide as a page's style has it: twice the deviation, which Compose works out of a radius. */
@Composable
private fun shadow(share: Float, down: Dp, blur: Dp): Shadow = with(LocalDensity.current) {
    Shadow(Color.Black.copy(alpha = share), Offset(0f, down.toPx()), ((blur.toPx() / 2 - 0.5f) / 0.57735f).coerceAtLeast(0.1f))
}

/** A [button] with the menu that its press opens. */
@Composable
private fun MenuDoor(tip: String, modifier: Modifier, least: Dp, entries: () -> List<MenuEntry>, button: @Composable (open: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Tooltip(tip) { button { open = !open } }
        if (open) Menu({ open = false }, least = least, entries = entries)
    }
}

@Composable
private fun small(): Dp = if (Ditto.touch) 16.dp else 12.dp
