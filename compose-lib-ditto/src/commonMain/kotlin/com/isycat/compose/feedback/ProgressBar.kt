package com.isycat.compose.feedback

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.isycat.compose.theme.Ditto

/** How far along something is: [share] of it, 0 to 1, where that is really known, or null, and then the bar runs. */
@Composable
public fun ProgressBar(share: Float?, modifier: Modifier = Modifier) {
    val track = Ditto.colors.primaryContainer
    val bar = Ditto.colors.primary
    val told by animateFloatAsState(share?.coerceIn(0f, 1f) ?: 0f, tween(Ditto.motion.standard))
    // Without motion a bar that runs stands still, in its middle.
    val runs = if (share == null && !Ditto.motion.reduced) rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing))) else null
    Spacer(
        modifier.fillMaxWidth().height(4.dp).then(if (share == null) Modifier.progressSemantics() else Modifier.progressSemantics(share)).clip(CircleShape).drawBehind {
            drawRect(track)
            val round = CornerRadius(size.height / 2)
            if (share != null) drawRoundRect(bar, size = Size(size.width * told, size.height), cornerRadius = round)
            else {
                val long = size.width * 0.35f
                drawRoundRect(bar, Offset(-long + (size.width + long) * (runs?.value ?: 0.5f), 0f), Size(long, size.height), round)
            }
        },
    )
}
