package com.isycat.compose.ditto

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One of several docked panels that share a place, or a thing one of them holds. */
@Stable
public class PanelTab(
    public val key: Any,
    /** The thing it shows, or else what it is. */
    public val name: String,
    public val icon: ImageVector? = null,
    /** Its tooltip. */
    public val about: String = "",
    /** The most room its name has with its icon; without one it is never cut. */
    public val most: Dp = Dp.Unspecified,
    /** What a right press on it offers, after Close where it closes. */
    public val menu: () -> List<MenuEntry> = { emptyList() },
    /** By its cross, a middle press, or its menu. None of the three where it stays. */
    public val onClose: (() -> Unit)? = null,
)

/**
 * The heading of docked panels that share a place: their names, of which the [chosen] one is lit with a line under it.
 * [word] says what kind of thing that one shows, and [end] holds its few buttons, of one size as in every panel's heading.
 */
@Composable
public fun PanelTabs(tabs: List<PanelTab>, chosen: Any?, onChoose: (key: Any) -> Unit, modifier: Modifier = Modifier, word: String = "", end: @Composable RowScope.() -> Unit = {}) {
    PanelStrip(modifier, word, end) {
        tabs.forEach { tab ->
            key(tab.key) {
                val close = Ditto.words.close
                ContextMenu({ if (tab.onClose == null) tab.menu() else listOf(MenuItem(close, onClick = tab.onClose), MenuLine) + tab.menu() }, Modifier.fillMaxHeight()) {
                    Face(
                        tab.name, tab.key == chosen, Modifier.middlePressed(tab.onClose).choosable(RectangleShape, tab.key == chosen, role = Role.Tab) { onChoose(tab.key) },
                        tab.icon, tab.about, tab.most, tab.onClose, watches = false,
                    )
                }
            }
        }
    }
}

/**
 * The strip [PanelTabs] stands on, for a program whose tabs do more, as being dragged from dock to dock: [tabs] holds its
 * [PanelTabFace]s. It has no ground of its own, and the tabs scroll where they have no room.
 */
@Composable
public fun PanelStrip(modifier: Modifier = Modifier, word: String = "", end: @Composable RowScope.() -> Unit = {}, tabs: @Composable RowScope.() -> Unit) {
    Row(modifier.height(if (Ditto.touch) 48.dp else 34.dp).padding(start = 2.dp, end = 6.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).selectableGroup(), content = tabs)
        if (word.isNotEmpty()) Text(word, Modifier.padding(horizontal = 8.dp).widthIn(max = 120.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant)
        HeadingButtons { end() }
    }
}

/**
 * A panel's tab as it is drawn, for a [PanelStrip]. It listens for no press but that of its cross: [modifier] does, and it
 * tells a screen reader which one is [lit]. As wide lit as not, so that choosing another moves nothing.
 */
@Composable
public fun PanelTabFace(
    name: String, lit: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null, about: String = "", /** The most room its name has with its icon. */ most: Dp = Dp.Unspecified,
    onClose: (() -> Unit)? = null,
): Unit = Face(
    name, lit,
    modifier.semantics(mergeDescendants = true) {
        role = Role.Tab
        selected = lit
    },
    icon, about, most, onClose, watches = true,
)

/** One name of a heading's tabs, by itself: nothing but chosen. */
@Composable
internal fun PanelTabItem(name: String, lit: Boolean, onChoose: () -> Unit): Unit =
    Face(name, lit, Modifier.choosable(RectangleShape, lit, role = Role.Tab, onClick = onChoose), null, "", Dp.Unspecified, null, watches = false)

/** Beside a tab's name. */
internal val TAB_SIDE: Dp = 10.dp

@Composable
private fun Face(name: String, lit: Boolean, modifier: Modifier, icon: ImageVector?, about: String, most: Dp, onClose: (() -> Unit)?, /** Lights itself under the pointer, as nothing else does. */ watches: Boolean) {
    val seen = remember { BringIntoViewRequester() }
    LaunchedEffect(lit) { if (lit) seen.bringIntoView() }
    val source = remember { MutableInteractionSource() }
    val ink = if (lit) Ditto.colors.accentText else Ditto.colors.onSurfaceVariant
    val named = if (Ditto.touch) Ditto.type.label.copy(fontWeight = FontWeight.SemiBold) else Ditto.type.label.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
    Tooltip(about) {
        Box(
            modifier.fillMaxHeight().bringIntoViewRequester(seen).then(if (watches && !lit) Modifier.hoverable(source).indication(source, LocalIndication.current) else Modifier).padding(horizontal = TAB_SIDE),
        ) {
            Row(Modifier.align(Alignment.Center).widthIn(max = most), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) Icon(icon, null, Modifier.padding(end = 6.dp), Ditto.sizes.smallIcon, ink)
                // Cut only where there is a most: a share of the strip's endless room is none.
                Box(if (most == Dp.Unspecified) Modifier else Modifier.weight(1f, fill = false)) {
                    if (!lit) Text(name, Modifier.alpha(0f).clearAndSetSemantics {}, named)
                    Text(name, style = if (lit) named else named.copy(fontWeight = FontWeight.Medium), color = ink)
                }
                // Drawn 12 wide, and pressed in the room of a small button.
                if (onClose != null) Box(Modifier.padding(start = 8.dp).size(12.dp), Alignment.Center) {
                    IconButton(DittoIcons.Close, Ditto.words.close(name), onClose, Modifier.requiredSize(20.dp), size = IconSize.Small)
                }
            }
            if (lit) Box(Modifier.matchParentSize(), Alignment.BottomCenter) { Box(Modifier.lineUnder(Ditto.colors.primary, inset = 0.dp)) }
        }
    }
}
