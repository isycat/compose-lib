package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** A key, drawn small, under its name as the computer writes it. Arrows are drawn from the icons, so no font can lack them. */
@Composable
public fun Keycap(key: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier.widthIn(min = 20.dp).height(18.dp).background(Ditto.tile, shape).insideLine(1.dp, Ditto.colors.edge, shape).padding(horizontal = 5.dp),
        Alignment.Center,
    ) {
        val arrow = ARROWS[key]
        if (arrow != null) Icon(arrow(), key, size = 12.dp, tint = Ditto.colors.onSurfaceVariant)
        else Text(key, style = Ditto.type.key, color = Ditto.colors.onSurfaceVariant)
    }
}

/** The keys of one shortcut held together, such as Ctrl and D. [refused] strikes them through: the system keeps them for itself. */
@Composable
public fun Keycaps(keys: List<String>, modifier: Modifier = Modifier, refused: Boolean = false) {
    val color = Ditto.colors.onSurface
    val strike = if (!refused) Modifier else Modifier.drawWithContent {
        drawContent()
        drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
    }
    Row(modifier.then(strike), Arrangement.spacedBy(3.dp), Alignment.CenterVertically) { keys.forEach { Keycap(it) } }
}

/** A shortcut whose [steps] are pressed one after another, such as R then R. */
@Composable
public fun KeySequence(steps: List<List<String>>, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { steps.forEach { Keycaps(it) } }
}

/** [keys] held together in one line, as a menu writes them: “Ctrl+Shift+S”, and a Mac's signs with nothing between, “⇧⌘S”. */
internal fun written(keys: List<String>): String =
    if (keys.size > 1 && keys.dropLast(1).all { it in MAC_MODIFIERS }) keys.joinToString("") else keys.joinToString("+")

private val MAC_MODIFIERS = setOf("⌃", "⌥", "⇧", "⌘")

private val ARROWS: Map<String, () -> ImageVector> = mapOf(
    "Up" to { DittoIcons.ArrowUpward }, "↑" to { DittoIcons.ArrowUpward },
    "Down" to { DittoIcons.ArrowDownward }, "↓" to { DittoIcons.ArrowDownward },
    "Left" to { DittoIcons.ArrowBack }, "←" to { DittoIcons.ArrowBack },
    "Right" to { DittoIcons.ArrowForward }, "→" to { DittoIcons.ArrowForward },
)
