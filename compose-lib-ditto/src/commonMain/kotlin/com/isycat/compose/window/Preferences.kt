package com.isycat.compose.window

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.Button
import com.isycat.compose.actions.ButtonKind
import com.isycat.compose.behaviour.choosable
import com.isycat.compose.fields.SearchField
import com.isycat.compose.fields.matchScore
import com.isycat.compose.lists.Scrollbar
import com.isycat.compose.lists.scrolled
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import kotlinx.coroutines.launch

/** One setting: its [name], a line of help, and the control that applies it at once. */
public class Setting(
    public val name: String,
    public val about: String = "",
    /** Other words it is found by. */
    public val others: List<String> = emptyList(),
    /** What the default is, while the setting is another. */
    public val default: String? = null,
    public val onDefault: () -> Unit = {},
    public val value: @Composable RowScope.() -> Unit,
)

/** Settings that belong together, and below them, where it has any, a list or table of the person's own ([more]). */
public class SettingsSection(
    public val name: String,
    public val settings: List<Setting> = emptyList(),
    public val more: (@Composable ColumnScope.() -> Unit)? = null,
)

/** A page of [Preferences]. [onReset] puts all of it back; a list the person made has none. */
public class SettingsPage(
    public val key: String,
    public val name: String,
    public val icon: ImageVector,
    public val sections: List<SettingsSection>,
    public val onReset: (() -> Unit)? = null,
)

/**
 * Every setting of a program, in a tab of its own: its [pages] at the left with a search over them, the sections of the open
 * one under its name, and the page itself, in one column. Everything applies at once. The pages every program has come
 * first, in the same order.
 *
 * The search shows the matching settings of every page together.
 */
@Composable
public fun Preferences(pages: List<SettingsPage>, open: String, onOpen: (key: String) -> Unit, modifier: Modifier = Modifier, foot: String = "") {
    var query by remember { mutableStateOf("") }
    val page = pages.firstOrNull { it.key == open } ?: pages.first()
    // By page, so that each starts at its own top.
    val scroll = key(page.key, query.isEmpty()) { rememberScrollState() }
    val tops = remember(page.key) { mutableStateMapOf<Int, Int>() }
    var focused by remember(page.key) { mutableStateOf(-1) }
    val scope = rememberCoroutineScope()
    val inView by remember(page.key, scroll) {
        derivedStateOf {
            if (focused >= 0) focused
            // At the very end the last one is in view, however short it is.
            else if (scroll.value > 0 && scroll.value == scroll.maxValue) page.sections.lastIndex
            else page.sections.indices.lastOrNull { (tops[it] ?: Int.MAX_VALUE) <= scroll.value + 24 } ?: 0
        }
    }
    Row(modifier.fillMaxSize()) {
        Column(Modifier.width(220.dp).fillMaxHeight().background(Ditto.colors.surfaceLow).padding(horizontal = 12.dp, vertical = 16.dp)) {
            SearchField(query, { query = it }, Ditto.words.searchSettings, Modifier.fillMaxWidth().padding(bottom = 10.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(2.dp)) {
                pages.forEach { each ->
                    val on = each === page && query.isEmpty()
                    PageName(each, on) {
                        query = ""
                        onOpen(each.key)
                    }
                    if (on && each.sections.size > 1) each.sections.forEachIndexed { at, section ->
                        SectionName(section.name, at == inView) {
                            focused = -1
                            scope.launch { scroll.animateScrollTo(tops[at] ?: 0) }
                        }
                    }
                }
            }
            if (foot.isNotEmpty()) Text(foot, Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant, lines = 3)
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 28.dp, vertical = 20.dp)) {
                CompositionLocalProvider(LocalLabelColumn provides remember { LabelColumn(200.dp) }) {
                    if (query.isEmpty()) page.sections.forEachIndexed { at, section ->
                        Column(
                            Modifier.widthIn(max = COLUMN).fillMaxWidth().padding(top = if (at == 0) 0.dp else 22.dp).onGloballyPositioned { tops[at] = it.positionInParent().y.toInt() }
                                .onFocusChanged { if (it.hasFocus) focused = at else if (focused == at) focused = -1 },
                        ) {
                            Heading(if (page.sections.size == 1 && section.name.isEmpty()) page.name else section.name) {
                                if (at == 0 && page.onReset != null) Button(Ditto.words.resetPage, page.onReset, kind = ButtonKind.Text, icon = DittoIcons.Undo, enabled = page.sections.any { of -> of.settings.any { it.default != null } })
                            }
                            section.settings.forEach { SettingRow(it) }
                            section.more?.invoke(this)
                        }
                    } else Found(pages, query)
                }
            }
            Scrollbar(scrolled(scroll), Modifier.align(Alignment.CenterEnd))
        }
    }
}

@Composable
private fun Found(pages: List<SettingsPage>, query: String) {
    val found = pages.flatMap { page ->
        page.sections.mapNotNull { section ->
            val hits = section.settings.filter { setting -> matchScore(setting.name, query) != null || (setting.others + setting.about).any { it.contains(query, ignoreCase = true) } }
            if (hits.isEmpty()) null else (if (section.name.isEmpty() || page.sections.size == 1) page.name else "${page.name}, ${section.name.replaceFirstChar { it.lowercase() }}") to hits
        }
    }
    if (found.isEmpty()) Text(Ditto.words.nothingByThatName, color = Ditto.colors.onSurfaceVariant)
    found.forEachIndexed { at, (name, settings) ->
        Column(Modifier.widthIn(max = COLUMN).fillMaxWidth().padding(top = if (at == 0) 0.dp else 22.dp)) {
            Heading(name) {}
            settings.forEach { SettingRow(it) }
        }
    }
}

@Composable
private fun SettingRow(setting: Setting) = Box(Modifier.padding(vertical = 4.dp)) { PropertyRow(setting.name, changed = setting.default, onBack = setting.onDefault, about = setting.about, value = setting.value) }

@Composable
private fun Heading(name: String, end: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).height(32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f).semantics { heading() }, Ditto.type.headline, Ditto.colors.onSurface)
        end()
    }
}

@Composable
private fun PageName(page: SettingsPage, on: Boolean, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(Ditto.sizes.row).choosable(RoundedCornerShape(8.dp), on, ground = if (on) Ditto.colors.secondaryContainer else Color.Transparent, onClick = onOpen).padding(horizontal = 10.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Icon(page.icon, null, size = Ditto.sizes.smallIcon)
        Text(page.name, style = Ditto.type.label, color = Ditto.colors.onSurface)
    }
}

/** Greyer than a page's name, until it is the one in view. */
@Composable
private fun SectionName(name: String, inView: Boolean, onGo: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(if (Ditto.touch) 40.dp else 26.dp).choosable(RoundedCornerShape(8.dp), inView, onClick = onGo).padding(start = 23.dp, end = 10.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(3.dp).height(14.dp).background(if (inView) Ditto.colors.primary else Color.Transparent, RoundedCornerShape(2.dp)))
        Text(name, style = Ditto.type.small, color = if (inView) Ditto.colors.onSurface else Ditto.colors.onSurfaceVariant.copy(alpha = 0.72f))
    }
}

private val COLUMN = 760.dp
