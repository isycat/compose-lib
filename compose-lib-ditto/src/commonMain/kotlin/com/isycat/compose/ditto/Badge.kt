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
    val (ground, ink) = tone.fill()
    Row(modifier.height(20.dp).background(ground, CircleShape).padding(horizontal = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, size = 12.dp, tint = ink)
        Text(word, style = Ditto.type.caption.copy(fontWeight = FontWeight.SemiBold), color = ink)
    }
}

/** How many are waiting; past ninety-nine it says 99+. */
@Composable
public fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    Box(modifier.widthIn(min = 18.dp).height(18.dp).background(Ditto.colors.error, CircleShape).padding(horizontal = 5.dp), Alignment.Center) {
        Text(if (count > 99) "99+" else count.toString(), style = Ditto.type.caption.copy(fontWeight = FontWeight.Bold), color = Ditto.colors.onPrimary)
    }
}

/** A dot with the [word] that says what its colour means. */
@Composable
public fun StateDot(word: String, tone: Tone, modifier: Modifier = Modifier, color: Color = Ditto.ink) {
    Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Dot(tone)
        Text(word, color = color)
    }
}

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

/** The ground of what is filled in this tone, and the colour of what stands on it. */
@Composable
internal fun Tone.fill(): Pair<Color, Color> = when (this) {
    Tone.Quiet -> Ditto.tile to Ditto.colors.onSurfaceVariant
    Tone.Chosen -> Ditto.colors.primaryContainer to Ditto.colors.onPrimaryContainer
    Tone.Good -> Ditto.colors.successContainer to Ditto.colors.success
    Tone.Warning -> Ditto.colors.warningContainer to Ditto.colors.onWarningContainer
    Tone.Failed -> Ditto.colors.errorContainer to Ditto.colors.onErrorContainer
    Tone.Outside -> Ditto.colors.tertiaryContainer to Ditto.colors.onTertiaryContainer
}
