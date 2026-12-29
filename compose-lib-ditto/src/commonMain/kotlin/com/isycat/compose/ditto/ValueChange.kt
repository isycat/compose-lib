package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

/**
 * How one value of a changed thing differs: its [name], what it was, struck through, and what it is. One that is new has no
 * [before], and one taken out no [after]. Several stand in a [PropertyRows] or in the settings of a changed file's [ListItem].
 */
@Composable
public fun ValueChange(name: String, before: String?, after: String?, modifier: Modifier = Modifier) {
    val colors = Ditto.colors
    Row(modifier.fillMaxWidth().heightIn(min = 18.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), Ditto.type.label, colors.onSurfaceVariant)
        Row(Modifier.weight(2f), Arrangement.spacedBy(6.dp, Alignment.End), Alignment.CenterVertically) {
            if (before != null) Value(before, colors.error, TextDecoration.LineThrough)
            if (before != null && after != null) Icon(DittoIcons.ArrowForward, null, size = 12.dp, tint = colors.onSurfaceVariant)
            if (after != null) Value(after, colors.success, null)
        }
    }
}

@Composable
private fun RowScope.Value(text: String, color: Color, line: TextDecoration?) =
    Text(text, Modifier.weight(1f, fill = false), Ditto.type.label.copy(textDecoration = line), color)
