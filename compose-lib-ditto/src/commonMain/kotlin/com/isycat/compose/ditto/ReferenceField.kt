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
 * it has to point at something and does not.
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
): Unit = PointingField(value, onOpen, name, modifier, placeholder, open, warns, enabled, onGo, goes, onClear) {
    if (icon != null) Icon(icon, null, size = Ditto.sizes.smallIcon, tint = Ditto.colors.onSurfaceVariant)
}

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
): Unit = PointingField(value, onOpen, name, modifier, placeholder, open, warns, enabled, onGo, goes, onClear) {
    if (value != null) Box(Modifier.size(Ditto.sizes.smallIcon).clip(RoundedCornerShape(3.dp)), propagateMinConstraints = true) { picture() }
}

@Composable
private fun PointingField(
    value: String?, onOpen: () -> Unit, name: String, modifier: Modifier, placeholder: String, open: Boolean, warns: Boolean, enabled: Boolean,
    onGo: (() -> Unit)?, goes: String, onClear: (() -> Unit)?, lead: @Composable () -> Unit,
) {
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
            if (onGo != null) FieldButton(DittoIcons.ArrowForward, goes, onClick = onGo)
            if (onClear != null && value != null) FieldButton(DittoIcons.Close, Ditto.words.clear, onClick = onClear)
            Icon(DittoIcons.KeyboardArrowDown, null, size = if (Ditto.touch) 20.dp else 14.dp, tint = quiet)
        },
    ) { Text(value ?: placeholder, Modifier.weight(1f), color = if (value == null) quiet else Ditto.colors.onSurface) }
}
