package com.isycat.compose.ditto

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The bar at the bottom of a window under 600 wide, which has what its [TitleBar] has no room for: undo and redo at the
 * left, where a long press opens the steps, then the program's own [actions]. A program places it under what it shows.
 */
@Composable
public fun BottomBar(history: History?, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().height(64.dp).background(Ditto.colors.surfaceContainer).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (history != null) {
            HeldSteps(DittoIcons.Undo, Ditto.words.undo, history.undoName, Ditto.words.undoHistory, history.undo, history.undoTag, history.onUndo)
            HeldSteps(DittoIcons.Redo, Ditto.words.redo, history.redoName, Ditto.words.redoHistory, history.redo, history.redoTag, history.onRedo)
        }
        Spacer(Modifier.weight(1f))
        actions()
    }
}

/** One step back or forward, and on a long press the list of them, over the bar. */
@Composable
private fun HeldSteps(icon: ImageVector, name: String, says: String, list: String, steps: List<String>, tag: String?, onSteps: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Box(Modifier.leavesKeyboard()) {
        IconButtonFace(
            icon, if (steps.isEmpty()) name else says.ifEmpty { "$name ${steps.first()}" }, IconSize.Tool, open, false, Color.Unspecified, null,
            (if (tag == null) Modifier else Modifier.testTag(tag)).holdable(shape, steps.isNotEmpty(), if (open) Ditto.colors.primaryContainer else Color.Transparent, list, { open = true }) { onSteps(1) },
        )
        if (open) Menu({ open = false }, Side.Above, most = 12, through = true, tag = tag) { steps.mapIndexed { at, step -> MenuItem(step) { onSteps(at + 1) } } }
    }
}

/** What a [TitleBar] holds in a window under 600 wide: the mark, the menu, the open document and the search. */
@Composable
internal fun PhoneTitle(
    name: AnnotatedString, mark: Painter?, markTint: Color, window: TitleWindow?, menu: (() -> List<MenuEntry>)?, menuState: TitleMenu?,
    onHome: (() -> Unit)?, atHome: Boolean, tabs: TabSet?, onSearch: (() -> Unit)?, searchKeys: List<String>, doors: Modifier, owned: Modifier,
    buttons: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxSize().padding(start = window?.systemButtons ?: 0.dp), verticalAlignment = Alignment.CenterVertically) {
        if (mark != null) Image(mark, name.text, Modifier.padding(start = 12.dp, end = 4.dp).size(24.dp), colorFilter = if (markTint == Color.Unspecified) null else ColorFilter.tint(markTint))
        else Spacer(Modifier.width(4.dp))
        if (menu != null || onHome != null) {
            val home = Ditto.words.home
            TitleMenuButton(menuState, doors, owned, IconSize.Tool) {
                buildList {
                    if (onHome != null) add(MenuItem(home, onClick = onHome))
                    add(MenuLine)
                    menu?.let { addAll(it()) }
                }
            }
        }
        // The window's own frame is moved by what the name leaves; without one the name takes it all.
        Box(Modifier.weight(1f).padding(end = if (window == null) 0.dp else DRAG)) { OpenDocument(name.text, atHome, tabs, if (window == null) owned.fillMaxWidth() else owned) }
        if (onSearch != null) Box(owned) { IconButton(DittoIcons.Search, Ditto.words.search, onSearch, doors, IconSize.Tool, searchKeys) }
        Spacer(Modifier.width(4.dp))
        buttons()
    }
}

/** The document in front by name, which opens the list of them all. */
@Composable
private fun OpenDocument(program: String, atHome: Boolean, tabs: TabSet?, modifier: Modifier) {
    val front = tabs?.tabs?.firstOrNull { it.key == tabs.front }
    val text = front?.name ?: if (atHome) Ditto.words.home else program
    val icon = front?.icon ?: if (atHome) DittoIcons.Home else null
    val style = Ditto.type.label.copy(fontSize = 16.sp, lineHeight = 24.sp, fontStyle = if (front?.passing == true) FontStyle.Italic else null)
    val lists = tabs != null && (tabs.tabs.isNotEmpty() || tabs.onAdd != null)
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    val says = Ditto.words.openDocuments
    val entries = if (front != null) tabEntries(front, tabs) else null
    ContextMenu({ entries?.invoke().orEmpty() }, modifier) {
        Row(
            Modifier.height(48.dp)
                .then(if (lists) Modifier.pressable(shape, ground = if (open) Ditto.colors.stateHover else Color.Transparent) { open = true }.semantics { contentDescription = says } else Modifier)
                .padding(horizontal = 8.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, null, size = 20.dp, tint = front?.iconColor?.takeIf { it != Color.Unspecified } ?: Ditto.colors.onSurfaceVariant)
            Text(text, Modifier.weight(1f, fill = false), style, Ditto.colors.onSurface)
            if (front?.unsaved == true) Unsaved(Ditto.colors.onSurface)
            if (lists) Icon(DittoIcons.KeyboardArrowDown, null, size = 20.dp, tint = Ditto.colors.onSurfaceVariant)
        }
        if (open && lists) {
            val add = Ditto.words.newDocument
            Menu({ open = false }, least = 300.dp) {
                tabs.tabs.map { tab ->
                    MenuItem(tab.name, tab.icon, checked = tab.key == tabs.front, iconColor = tab.iconColor, detail = tab.placed(tabs)) { tabs.onFront(tab.key) }.also {
                        it.unsaved = tab.unsaved
                        it.onClose = tab.onClose
                    }
                } + listOfNotNull(MenuLine, tabs.onAdd?.let { MenuItem(add, DittoIcons.Add, onClick = it) })
            }
        }
    }
}

@Composable
internal fun Unsaved(ink: Color) = Box(Modifier.size(8.dp).background(ink, CircleShape))
