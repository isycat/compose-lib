package com.isycat.compose.fields

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.isycat.compose.behaviour.Along
import com.isycat.compose.behaviour.Beside
import com.isycat.compose.behaviour.Side
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.lists.ScrollColumn
import com.isycat.compose.popups.ContextMenu
import com.isycat.compose.popups.MenuEntry
import com.isycat.compose.popups.Suggestion
import com.isycat.compose.popups.SuggestionPopup
import com.isycat.compose.popups.Tooltip
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.floating

/**
 * A file or a directory: typed, chosen with [onBrowse], or dropped. At rest its middle is cut where it is too long, so
 * its drive and its name both stay. [suggest] gives what exists that starts as typed. [missing] says it is not there any
 * more: the path stays, and the reason shows. [wanted] lights it while a file it could take is carried over the window.
 */
@Composable
public fun PathField(
    path: String,
    onSet: (String) -> Unit,
    onBrowse: () -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = DittoIcons.Folder,
    placeholder: String = "",
    missing: String? = null,
    wanted: Boolean = false,
    enabled: Boolean = true,
    suggest: ((String) -> List<Suggestion>)? = null,
    menu: () -> List<MenuEntry> = { emptyList() },
) {
    val typing = rememberTyping()
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    // One taken is typed on from, so what lies in it is offered next.
    val offered = rememberSuggestions(typing, suggest) { typing.replace(it.text) }
    var cut by remember { mutableStateOf(false) }
    val resting = !typing.focused && path.isNotEmpty()
    ContextMenu(menu, modifier) {
        WithReason(missing, room = false) {
            Tooltip(if (cut && resting) path else "") {
                FieldFrame(
                    ringOf(missing != null, typing.focused || wanted, pointed), Modifier.fillMaxWidth(), enabled, end = 4.dp,
                    lead = { Icon(icon, null, size = if (Ditto.touch) 20.dp else 14.dp, tint = Ditto.colors.onSurfaceVariant) },
                    trail = { FieldButton(DittoIcons.FolderOpen, Ditto.words.browse, size = 16.dp, onClick = onBrowse) },
                ) {
                    Box(Modifier.weight(1f)) {
                        TypedText(
                            typing, path, name, { onSet(it.trim().trim('"')) }, Modifier.fillMaxWidth().alpha(if (resting) 0f else 1f), placeholder = placeholder,
                            enabled = enabled, source = source, onKey = offered::keyed, chosen = Chosen.NameWithoutEnding,
                        )
                        if (resting) BasicText(path, style = Ditto.type.body.copy(color = Ditto.ink), maxLines = 1, softWrap = false, overflow = TextOverflow.MiddleEllipsis, onTextLayout = { cut = it.hasVisualOverflow || it.isLineEllipsized(0) })
                    }
                }
            }
            SuggestionPopup(offered)
        }
    }
}

/** Something a [ReferenceField] points at. [gone] is why it is there no more: its old name then shows as an error. */
public class Reference(public val name: String, public val icon: ImageVector? = null, public val gone: String? = null)

/**
 * Points at other things: edges, a layer, a sound. A press starts [picking], and the ring stays while things are pressed
 * in the view; Escape or another press ends it. More than one reads as a count, from [counted]: “2 edges”. Its arrow
 * then lists them, each with a cross.
 */
@Composable
public fun ReferenceField(
    things: List<Reference>,
    picking: Boolean,
    onPicking: (Boolean) -> Unit,
    onRemove: (Int) -> Unit,
    name: String,
    /** What to do while nothing is picked: “Pick faces”. */
    prompt: String,
    modifier: Modifier = Modifier,
    counted: (Int) -> String = { "$it" },
    enabled: Boolean = true,
    onGoTo: (Int) -> Unit = {},
    /** The pointer is on the field: light what it holds, until it is told false. */
    onPoint: (Boolean) -> Unit = {},
) {
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val gone = things.firstNotNullOfOrNull { it.gone }
    var listed by remember { mutableStateOf(false) }
    WithReason(gone, room = false, modifier) {
        FieldFrame(
            ringOf(gone != null, picking, pointed),
            Modifier.fillMaxWidth().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) when (awaitPointerEvent().type) {
                        PointerEventType.Enter -> onPoint(true)
                        PointerEventType.Exit -> onPoint(false)
                    }
                }
            }.onKeyEvent {
                val ends = picking && it.type == KeyEventType.KeyDown && it.key == Key.Escape
                if (ends) onPicking(false)
                ends
            }.then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier).clickable(source, null, enabled) { onPicking(!picking) },
            enabled,
            lead = {
                val icon = if (picking) DittoIcons.AdsClick else things.firstOrNull()?.icon
                if (icon != null) Icon(icon, null, size = if (Ditto.touch) 20.dp else 14.dp, tint = Ditto.colors.onSurfaceVariant)
            },
            trail = {
                if (things.size == 1) FieldButton(DittoIcons.Close, Ditto.words.remove(things[0].name)) { onRemove(0) }
                if (things.size > 1) Box {
                    FieldButton(DittoIcons.KeyboardArrowDown, Ditto.words.show(counted(things.size))) { listed = true }
                    if (listed) ThingsPopup(things, { listed = false }, onRemove, onGoTo)
                }
            },
            end = 4.dp,
        ) {
            val text = when (things.size) {
                0 -> prompt
                1 -> things[0].name
                else -> counted(things.size)
            }
            Text(text, Modifier.weight(1f), color = if (things.isEmpty()) Ditto.colors.onSurfaceVariant else if (gone != null) Ditto.colors.error else Ditto.ink)
        }
    }
}

/** The things a [ReferenceField] holds, one to a row: a press goes to it, its cross takes it out. */
@Composable
private fun ThingsPopup(things: List<Reference>, onClose: () -> Unit, onRemove: (Int) -> Unit, onGoTo: (Int) -> Unit) {
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    Popup(remember(gap) { Beside(Side.Below, Along.End, gap) }, onClose, PopupProperties(focusable = true, clippingEnabled = false)) {
        FloatingContent {
            ScrollColumn(Modifier.floating(Floating.Menu).width(200.dp).padding(4.dp).heightIn(max = Ditto.sizes.menuRow * 12)) {
                things.forEachIndexed { at, thing ->
                    Row(
                        Modifier.fillMaxWidth().height(Ditto.sizes.menuRow).pressable(RoundedCornerShape(12.dp)) { onGoTo(at) }.padding(start = 12.dp, end = 6.dp),
                        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                    ) {
                        if (thing.icon != null) Icon(thing.icon, null, size = Ditto.sizes.smallIcon)
                        Text(thing.name, Modifier.weight(1f), color = if (thing.gone != null) Ditto.colors.error else Ditto.ink)
                        FieldButton(DittoIcons.Close, Ditto.words.remove(thing.name)) { onRemove(at) }
                    }
                }
            }
        }
    }
}
