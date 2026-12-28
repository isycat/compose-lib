package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** What kind of state a badge, a dot or a notice tells of. */
public enum class Tone {
    Quiet, Chosen, Good,
    /** Worth knowing; nothing has failed. */
    Warning,
    /** Something has failed. */
    Failed,
    /** Comes from outside: a board, a remote, a linked document. */
    Outside,
}

/** A small [word] about something's state. It cannot be pressed: what can is a [Chip]. */
@Composable
public fun Badge(word: String, modifier: Modifier = Modifier, tone: Tone = Tone.Quiet, icon: ImageVector? = null) {
    val colors = Ditto.colors
    val (ground, ink) = when (tone) {
        Tone.Quiet -> Ditto.tile to colors.onSurfaceVariant
        Tone.Chosen -> colors.primaryContainer to colors.onPrimaryContainer
        Tone.Good -> colors.successContainer to colors.success
        Tone.Warning -> colors.warningContainer to colors.onWarningContainer
        Tone.Failed -> colors.errorContainer to colors.onErrorContainer
        Tone.Outside -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
    Row(modifier.height(20.dp).background(ground, CircleShape).padding(horizontal = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, size = 12.dp, tint = ink)
        Text(word, style = Ditto.type.caption.copy(fontWeight = FontWeight.SemiBold), color = ink)
    }
}

/**
 * How many are waiting, in red, as messages not read yet; past ninety-nine it says 99+. One that [asks] for nothing only says how
 * many there are, as the keys set on a layer: it is quiet, stands right after the name, and shows 0 too.
 */
@Composable
public fun CountBadge(count: Int, modifier: Modifier = Modifier, asks: Boolean = true) {
    Box(modifier.widthIn(min = 18.dp).height(18.dp).background(if (asks) Ditto.colors.error else Ditto.colors.track, CircleShape).padding(horizontal = 5.dp), Alignment.Center) {
        Text(if (count > 99) "99+" else count.toString(), style = Ditto.type.caption.copy(fontWeight = FontWeight.Bold), color = if (asks) Ditto.colors.onPrimary else Ditto.colors.onSurface)
    }
}

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun CountBadge(count: Int, modifier: Modifier = Modifier): Unit = CountBadge(count, modifier, asks = true)

/** A dot with the [word] that says what its colour means. */
@Composable
public fun StateDot(word: String, tone: Tone, modifier: Modifier = Modifier, color: Color = Ditto.ink, /** In a bar or a line of small print. */ small: Boolean = false) {
    Row(modifier, Arrangement.spacedBy(if (small) 6.dp else 8.dp), Alignment.CenterVertically) {
        Dot(tone)
        Text(word, style = if (small) Ditto.type.caption else Ditto.type.body, color = color)
    }
}

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun StateDot(word: String, tone: Tone, modifier: Modifier = Modifier, color: Color = Ditto.ink): Unit = StateDot(word, tone, modifier, color, false)

@Composable
internal fun Dot(tone: Tone, modifier: Modifier = Modifier) {
    Box(modifier.size(8.dp).background(tone.ink(), CircleShape))
}

@Composable
internal fun Tone.ink(): Color = when (this) {
    Tone.Quiet -> Ditto.colors.outline
    Tone.Chosen -> Ditto.colors.primary
    Tone.Good -> Ditto.colors.success
    Tone.Warning -> Ditto.colors.warning
    Tone.Failed -> Ditto.colors.error
    Tone.Outside -> Ditto.colors.tertiary
}
