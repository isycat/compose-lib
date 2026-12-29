package com.isycat.compose.ditto

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/**
 * What a value points at, such as another thing of the document or a file of the project, by its [icon] and name: [value],
 * or [placeholder] where it points at nothing. A press opens the program's own list of what it can point at ([onOpen],
 * [open] while that shows). [onGo] goes to it, [goes] saying where that leads, and [onClear] takes it away. [warns] where
 * it has to point at something and does not. A [goIcon] of the program's, as a target that shows an asset where its files
 * are listed, stands alone at the end, without the arrow. [iconColor] is what the icon's colour says, as a file kind's.
 */
@Composable
public fun ReferenceField(
    value: String?,
    onOpen: () -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    placeholder: String = Ditto.words.none,
    open: Boolean = false,
    warns: Boolean = false,
    enabled: Boolean = true,
    onGo: (() -> Unit)? = null,
    goes: String = Ditto.words.goTo,
    onClear: (() -> Unit)? = null,
    goIcon: ImageVector? = null,
    iconColor: Color = Color.Unspecified,
): Unit = PointingField(value, onOpen, name, modifier, placeholder, open, warns, enabled, onGo, goes, onClear, goIcon) {
    if (icon != null) Icon(icon, null, size = if (Ditto.touch) 20.dp else 14.dp, tint = if (iconColor != Color.Unspecified) iconColor else Ditto.colors.onSurfaceVariant)
}

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun ReferenceField(
    value: String?, onOpen: () -> Unit, name: String, modifier: Modifier = Modifier, icon: ImageVector? = null, placeholder: String = Ditto.words.none, open: Boolean = false, warns: Boolean = false,
    enabled: Boolean = true, onGo: (() -> Unit)? = null, goes: String = Ditto.words.goTo, onClear: (() -> Unit)? = null,
): Unit = ReferenceField(value, onOpen, name, modifier, icon, placeholder, open, warns, enabled, onGo, goes, onClear, null)

/** A [ReferenceField] whose value has a [picture], small before its name: a material's ball, a texture. It shows where there is a [value]. */
@Composable
public fun ReferenceField(
    value: String?,
    onOpen: () -> Unit,
    name: String,
    picture: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = Ditto.words.none,
    open: Boolean = false,
    warns: Boolean = false,
    enabled: Boolean = true,
    onGo: (() -> Unit)? = null,
    goes: String = Ditto.words.goTo,
    onClear: (() -> Unit)? = null,
    goIcon: ImageVector? = null,
): Unit = PointingField(value, onOpen, name, modifier, placeholder, open, warns, enabled, onGo, goes, onClear, goIcon) {
    if (value != null) Box(Modifier.size(Ditto.controlIcon).clip(RoundedCornerShape(3.dp)), propagateMinConstraints = true) { picture() }
}

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun ReferenceField(
    value: String?, onOpen: () -> Unit, name: String, picture: @Composable () -> Unit, modifier: Modifier = Modifier, placeholder: String = Ditto.words.none, open: Boolean = false, warns: Boolean = false,
    enabled: Boolean = true, onGo: (() -> Unit)? = null, goes: String = Ditto.words.goTo, onClear: (() -> Unit)? = null,
): Unit = ReferenceField(value, onOpen, name, picture, modifier, placeholder, open, warns, enabled, onGo, goes, onClear, null)

@Composable
private fun PointingField(
    value: String?, onOpen: () -> Unit, name: String, modifier: Modifier, placeholder: String, open: Boolean, warns: Boolean, enabled: Boolean,
    onGo: (() -> Unit)?, goes: String, onClear: (() -> Unit)?, goIcon: ImageVector?, lead: @Composable () -> Unit,
) {
    RowValue(value)
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val byKeys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val quiet = Ditto.colors.onSurfaceVariant
    FieldFrame(
        if (open || focused && byKeys) Ring.Focused else if (warns) Ring.Warned else if (pointed) Ring.Pointed else Ring.Rest,
        modifier.fillMaxWidth().semantics {
            contentDescription = name
            stateDescription = value ?: placeholder
        }.then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier).clickable(source, null, enabled, role = Role.DropdownList, onClick = onOpen),
        enabled,
        lead = { lead() },
        trail = {
            if (onGo != null && goIcon == null) FieldButton(DittoIcons.ArrowForward, goes, onClick = onGo)
            if (onClear != null && value != null) FieldButton(DittoIcons.Close, Ditto.words.clear, onClick = onClear)
            if (onGo != null && goIcon != null) FieldButton(goIcon, goes, onClick = onGo) else Icon(DittoIcons.KeyboardArrowDown, null, size = Ditto.controlIcon, tint = quiet)
        },
    ) { Text(value ?: placeholder, Modifier.weight(1f), Ditto.fieldText, color = if (value == null) quiet else Ditto.colors.onSurface) }
}
