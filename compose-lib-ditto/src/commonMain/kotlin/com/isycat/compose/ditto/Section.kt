package com.isycat.compose.ditto

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/**
 * Which sections of a kind of panel are folded, by their names. A program keeps [folded] for each kind of panel, and
 * hands it to the sections through [LocalFolds]; without one, each section only remembers while it shows.
 */
@Stable
public class Folds(folded: Set<String> = emptySet()) {
    public var folded: Set<String> by mutableStateOf(folded)
        private set
    private val shown = mutableListOf<String>()

    internal fun fold(name: String, fold: Boolean) {
        folded = if (fold) folded + name else folded - name
    }

    /** Every section that shows now. */
    internal fun foldAll(fold: Boolean) {
        folded = if (fold) folded + shown else folded - shown.toSet()
    }

    internal fun enter(name: String) {
        shown += name
    }

    internal fun leave(name: String) {
        shown -= name
    }
}

public val LocalFolds: ProvidableCompositionLocal<Folds?> = staticCompositionLocalOf { null }

/**
 * A part of a docked panel, a dialog or a page that folds: no line and no band, only its [name]. Pressing the heading
 * folds it, with Alt all of them. [actions] are up to two small buttons at the right, before its arrow, a plus among them
 * where the program can add to it; [summary] says at the right what it holds while it is folded, and [count] how many, straight
 * after the name, open or folded. Where panels float, each group
 * is a [Panel] of its own instead.
 */
@Composable
public fun Section(name: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}, summary: String = "", count: Int? = null, content: @Composable ColumnScope.() -> Unit): Unit =
    Foldable(name, modifier, actions, summary, null, count = count, content = content)

/**
 * A [Section] whose program keeps whether it is [open], as where each thing chosen has folds of its own. [lead] stands
 * before its name: the switch that turns on what it holds. [heading] goes on its heading, for a program that hears a right press on it itself.
 */
@Composable
public fun Section(
    name: String, open: Boolean, onFold: (open: Boolean) -> Unit, modifier: Modifier = Modifier, lead: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {},
    summary: String = "", heading: Modifier = Modifier, count: Int? = null, content: @Composable ColumnScope.() -> Unit,
): Unit = Foldable(name, modifier, actions, summary, null, open, onFold, lead, heading, count = count, content = content)

/** A [Section] with an [icon] before its name, for the few panels whose parts are told apart by one. */
@Composable
public fun Section(
    name: String, icon: ImageVector, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}, summary: String = "", count: Int? = null, content: @Composable ColumnScope.() -> Unit,
): Unit = Foldable(name, modifier, actions, summary, icon, count = count, content = content)

/** A [Section] with an [icon] before its name, whose program keeps whether it is [open]. */
@Composable
public fun Section(
    name: String, icon: ImageVector, open: Boolean, onFold: (open: Boolean) -> Unit, modifier: Modifier = Modifier, lead: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}, summary: String = "", heading: Modifier = Modifier, count: Int? = null, content: @Composable ColumnScope.() -> Unit,
): Unit = Foldable(name, modifier, actions, summary, icon, open, onFold, lead, heading, count = count, content = content)

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun Section(name: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}, summary: String = "", content: @Composable ColumnScope.() -> Unit): Unit =
    Section(name, modifier, actions, summary, null, content)

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun Section(
    name: String, open: Boolean, onFold: (open: Boolean) -> Unit, modifier: Modifier = Modifier, lead: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {},
    summary: String = "", heading: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit,
): Unit = Section(name, open, onFold, modifier, lead, actions, summary, heading, null, content)

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun Section(
    name: String, icon: ImageVector, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}, summary: String = "", content: @Composable ColumnScope.() -> Unit,
): Unit = Section(name, icon, modifier, actions, summary, null, content)

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun Section(
    name: String, icon: ImageVector, open: Boolean, onFold: (open: Boolean) -> Unit, modifier: Modifier = Modifier, lead: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}, summary: String = "", heading: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit,
): Unit = Section(name, icon, open, onFold, modifier, lead, actions, summary, heading, null, content)

/** A folding part within a [Section], smaller than it, with an [icon] of its own: Dynamics in every brush panel. */
@Composable
public fun SubSection(name: String, icon: ImageVector, modifier: Modifier = Modifier, summary: String = "", content: @Composable ColumnScope.() -> Unit): Unit =
    Foldable(name, modifier, {}, summary, icon, sub = true, content = content)

@Composable
private fun Foldable(
    name: String, modifier: Modifier, actions: @Composable RowScope.() -> Unit, summary: String, icon: ImageVector?,
    kept: Boolean? = null, onFold: (open: Boolean) -> Unit = {}, lead: (@Composable () -> Unit)? = null, heading: Modifier = Modifier, sub: Boolean = false, count: Int? = null,
    content: @Composable ColumnScope.() -> Unit,
): Unit = DittoSized(DittoSizes.Compact) {
    val given = LocalFolds.current
    val folds = given ?: remember { Folds() }
    if (kept == null) DisposableEffect(folds, name) {
        folds.enter(name)
        onDispose { folds.leave(name) }
    }
    val open = kept ?: (name !in folds.folded)
    val source = remember { MutableInteractionSource() }
    val over = remember { MutableInteractionSource() }
    val pointed by over.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val window = LocalWindowInfo.current
    // A sub-section's arrow stands before its name and always shows.
    val arrow by animateFloatAsState(if (sub || !open || pointed || focused || Ditto.touch) 1f else 0f, tween(Ditto.motion.fast))
    val said = if (open) Ditto.words.fold(name) else Ditto.words.unfold(name)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(top = if (sub) 0.dp else 8.dp).then(heading).hoverable(over).heightIn(min = if (Ditto.touch) 48.dp else 24.dp)
                .wordsPressable(RoundedCornerShape(6.dp), source = source) { if (kept != null) onFold(!open) else if (window.keyboardModifiers.isAltPressed) folds.foldAll(open) else folds.fold(name, open) }
                .semantics { stateDescription = said },
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            if (sub) FoldArrow(open)
            if (icon != null) Icon(icon, null, Modifier.padding(end = if (sub) 0.dp else 8.dp), if (sub) 14.dp else Ditto.sizes.smallIcon, tint = Ditto.colors.onSurfaceVariant)
            lead?.invoke()
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f, fill = false), if (sub) Ditto.type.caption else Ditto.type.heading, if (sub) Ditto.colors.onSurfaceVariant else Ditto.colors.onSurface)
                if (count != null) Text("$count", Modifier.padding(start = 14.dp), Ditto.type.caption.copy(fontFeatureSettings = "tnum"), Ditto.colors.onSurfaceVariant)
            }
            if (!open && summary.isNotEmpty()) Text(summary, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
            actions()
            // Always in its place, seen or not, so that the buttons before it stay where they are.
            if (!sub) Icon(if (open) DittoIcons.KeyboardArrowUp else DittoIcons.KeyboardArrowDown, null, Modifier.alpha(arrow), 14.dp, Ditto.colors.onSurfaceVariant)
        }
        Unfolding(open) { Column(Modifier.fillMaxWidth().padding(top = Ditto.sizes.gap), Arrangement.spacedBy(Ditto.sizes.gap), content = content) }
    }
}
