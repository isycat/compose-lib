package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One of [DialogKinds]: what can be exported, by its [name], with a few quiet words [about] it, under the heading [group] where it has one. */
public class DialogKind<T>(
    public val value: T,
    public val name: String,
    public val icon: ImageVector,
    public val about: String = "",
    public val group: String = "",
    public val enabled: Boolean = true,
    /** Why it cannot be chosen, or more about it, in a tooltip. */
    public val tip: String = "",
    /** Goes on its row, as a tag for tests. */
    public val modifier: Modifier = Modifier,
) {
    @Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
    public constructor(value: T, name: String, icon: ImageVector, about: String = "", group: String = "", enabled: Boolean = true) : this(value, name, icon, about, group, enabled, "")
}

/** How wide the list of a [ListDialogFrame] is that holds [DialogKinds]. */
public val DialogKindsWidth: Dp = 228.dp

/**
 * The [kinds] at the left of an Export dialog, one under another with the [chosen] one lit: the list of a [ListDialogFrame]
 * [DialogKindsWidth] wide. What is chosen changes the settings at its right at once. Up and Down move the choice.
 */
@Composable
public fun <T> DialogKinds(kinds: List<DialogKind<T>>, chosen: T, onChoose: (T) -> Unit, modifier: Modifier = Modifier) {
    ScrollColumn(
        modifier.fillMaxSize().onKeyEvent { event ->
            val by = when (event.key) {
                Key.DirectionUp -> -1
                Key.DirectionDown -> 1
                else -> return@onKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown) {
                var at = kinds.indexOfFirst { it.value == chosen } + by
                while (at in kinds.indices && !kinds[at].enabled) at += by
                kinds.getOrNull(at)?.let { onChoose(it.value) }
            }
            true
        },
    ) {
        Column(Modifier.fillMaxWidth().selectableGroup().padding(start = 14.dp, end = 8.dp, top = if (kinds.firstOrNull()?.group.isNullOrEmpty()) 8.dp else 0.dp, bottom = 8.dp), Arrangement.spacedBy(1.dp)) {
            kinds.forEachIndexed { at, kind ->
                if (kind.group.isNotEmpty() && kinds.getOrNull(at - 1)?.group != kind.group) Text(
                    kind.group, Modifier.padding(start = 8.dp, top = if (at == 0) 14.dp else 8.dp, bottom = 5.dp), Ditto.type.caption.copy(fontWeight = FontWeight.SemiBold), Ditto.colors.onSurfaceVariant,
                )
                val on = kind.value == chosen
                val ink = if (on) Ditto.colors.onSecondaryContainer else Ditto.colors.onSurface
                Tooltip(kind.tip) {
                    Row(
                        kind.modifier.fillMaxWidth().choosable(RoundedCornerShape(12.dp), on, kind.enabled, ground = if (on) Ditto.colors.secondaryContainer else Color.Transparent) { onChoose(kind.value) }
                            .heightIn(min = if (Ditto.touch) 56.dp else 44.dp).padding(horizontal = 10.dp),
                        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                    ) {
                        Icon(kind.icon, null, size = if (Ditto.touch) 24.dp else 18.dp, tint = ink)
                        Column(Modifier.weight(1f)) {
                            Text(kind.name, style = Ditto.type.body.copy(fontWeight = FontWeight.SemiBold), color = ink)
                            if (kind.about.isNotEmpty()) Text(kind.about, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
