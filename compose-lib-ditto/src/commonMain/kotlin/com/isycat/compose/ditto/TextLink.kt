package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

/**
 * The name of a thing that a press goes to: a sketch, a face, a parameter. Underlined in the accent, in the words' own
 * size, and lit under the pointer; one that is not [enabled], as its thing is gone, is quiet and plain.
 */
@Composable
public fun TextLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: TextStyle = Ditto.type.body,
    /** Hears the pointer come over it and leave it, to light the thing it goes to. */
    onPoint: (Boolean) -> Unit = {},
) {
    if (!enabled) return Text(text, modifier, style, Ditto.colors.onSurfaceVariant)
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val tells by rememberUpdatedState(onPoint)
    // Gone while the pointer is on it, it leaves nothing lit.
    if (pointed) DisposableEffect(Unit) {
        tells(true)
        onDispose { tells(false) }
    }
    val color = Ditto.colors.primary
    Text(
        text, modifier.hoverable(source).background(if (pointed) color.copy(alpha = 0.18f) else Color.Transparent, SHAPE).wordsPressable(SHAPE, onClick = onClick),
        style.copy(textDecoration = TextDecoration.Underline), color,
    )
}

private val SHAPE = RoundedCornerShape(2.dp)
