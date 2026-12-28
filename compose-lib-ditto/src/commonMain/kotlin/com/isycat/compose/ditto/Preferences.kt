package com.isycat.compose.ditto

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** One setting: its [name], a line of help, which its name's tooltip says, and the control that applies it at once. */
@Stable
public class Setting(
    public val name: String,
    public val about: String = "",
    /** Other words it is found by. */
    public val others: List<String> = emptyList(),
    /** What the default is, while the setting is another. */
    public val default: String? = null,
    public val onDefault: () -> Unit = {},
    /** The name of the few settings of its section it stands with; the first of them has it above it. */
    public val group: String = "",
    /**
     * Help written out under it, in a line or two. Only where missing it can cost something, as what sends something away or
     * deletes for good, or where the setting can't be filled in without it; all other help is [about].
     */
    public val note: String = "",
    /** All of its row, in place of its name, help and [value]: as a command's, whose keys, place and warning are one piece. */
    public val row: (@Composable ColumnScope.(pointed: Boolean) -> Unit)? = null,
    public val value: @Composable RowScope.() -> Unit = {},
) {
    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public constructor(
        name: String, about: String = "", others: List<String> = emptyList(), default: String? = null, onDefault: () -> Unit = {}, group: String = "",
        row: (@Composable ColumnScope.(pointed: Boolean) -> Unit)? = null, value: @Composable RowScope.() -> Unit = {},
    ) : this(name, about, others, default, onDefault, group, "", row, value)
}

/**
 * Settings that belong together, and below them, where it has any, a list or table of the person's own ([more]). One
 * without a [name], among others, has no heading and no place in the list of sections: the settings a page begins with.
 */
@Stable
public class SettingsSection(
    public val name: String,
    public val settings: List<Setting> = emptyList(),
    /** Whether its settings are things of one kind, as commands, each a piece on a ground of its own. */
    public val list: Boolean = false,
    /** What stands at the end of its heading, as a button that adds to it. */
    public val action: (@Composable () -> Unit)? = null,
    /** What its settings are for or how they are set, written out under its heading. */
    public val note: String = "",
    public val more: (@Composable ColumnScope.() -> Unit)? = null,
) {
    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public constructor(
        name: String, settings: List<Setting> = emptyList(), list: Boolean = false, action: (@Composable () -> Unit)?, more: (@Composable ColumnScope.() -> Unit)? = null,
    ) : this(name, settings, list, action, "", more)

    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public constructor(
        name: String, settings: List<Setting> = emptyList(), list: Boolean = false, more: (@Composable ColumnScope.() -> Unit)? = null,
    ) : this(name, settings, list, null, "", more)
}

/**
 * The settings of what is picked on a page of [Preferences], as of a rule in a list: a flush panel at the page's right, over
 * its full height, headed by the picked thing's [title] and [icon]. The page's column stays where it is. A press on anything
 * but the panel and the picked piece of the page's [ItemList] ends the pick, and so does Escape ([onClose]).
 */
public class SettingsAside(
    public val title: String,
    public val onClose: () -> Unit,
    public val icon: ImageVector? = null,
    public val actions: @Composable RowScope.() -> Unit = {},
    public val content: @Composable ColumnScope.() -> Unit,
)

/** A page of [Preferences]. [onReset] puts all of it back; a list the person made has none. */
public class SettingsPage(
    public val key: String,
    public val name: String,
    public val icon: ImageVector,
    public val sections: List<SettingsSection> = emptyList(),
    public val onReset: (() -> Unit)? = null,
    /** Whether anything on it can be put back. */
    public val changed: Boolean = sections.any { of -> of.settings.any { it.default != null } },
    /** What it holds, as its tooltip in the list says. */
    public val about: String = "",
    /** The pages under it in the list, as a language's under Code. */
    public val pages: List<SettingsPage> = emptyList(),
    /** What stays above its sections as they scroll, as a search of its own; it places the button that puts the page back. */
    public val top: (@Composable ColumnScope.(reset: @Composable () -> Unit) -> Unit)? = null,
    /** All of the page, for one with a layout of its own in place of sections. */
    public val content: (@Composable (Modifier) -> Unit)? = null,
    /** The settings of what is picked on it, while something is. */
    public val aside: SettingsAside? = null,
) {
    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public constructor(
        key: String, name: String, icon: ImageVector, sections: List<SettingsSection> = emptyList(), onReset: (() -> Unit)? = null, changed: Boolean = sections.any { of -> of.settings.any { it.default != null } },
        about: String = "", pages: List<SettingsPage> = emptyList(), top: (@Composable ColumnScope.(reset: @Composable () -> Unit) -> Unit)? = null, content: (@Composable (Modifier) -> Unit)? = null,
    ) : this(key, name, icon, sections, onReset, changed, about, pages, top, content, null)

    /** It, then every page under it, as the list shows them. */
    public val withPages: List<SettingsPage> get() = listOf(this) + pages.flatMap { it.withPages }
}

/** Where a page of settings stands: how far it is scrolled, and which of its sections has the keyboard. */
@Stable
private class PageView(val scroll: ScrollState) {
    val tops = mutableStateMapOf<Int, Int>()
    var focused by mutableStateOf(-1)

    /** The section the list marks: the focused control's, else the one scrolled to. */
    fun inView(sections: List<SettingsSection>): Int = when {
        focused in sections.indices -> focused
        // At the very end the last one is in view, however short it is.
        scroll.value > 0 && scroll.value == scroll.maxValue -> sections.lastIndex
        else -> sections.indices.lastOrNull { (tops[it] ?: Int.MAX_VALUE) <= scroll.value + 24 } ?: 0
    }
}

/**
 * Every setting of a program, in a tab of its own: its [pages] at the left with a search over them, the sections of the open
 * one under its name and the pages under it, which fold as another opens, and the page itself, in one column. Everything applies at once. The pages every program has come
 * first, in the same order.
 *
 * The search shows the matching settings of every page together, those with its words in their names first.
 *
 * Under 600 wide the list comes first and fills it, and a page opens in its place with a way back. [listed] is whether the
 * list is what shows there and [onListed] hears it change, for a program that has the system's Back return to it, or opens a
 * page at once; without, the list shows until a page is chosen in it or [open] becomes another.
 */
@Composable
public fun Preferences(
    pages: List<SettingsPage>, open: String, onOpen: (key: String) -> Unit, modifier: Modifier = Modifier, foot: String = "",
    query: String? = null, onQuery: (String) -> Unit = {}, listed: Boolean? = null, onListed: (Boolean) -> Unit = {},
) {
    var typed by remember { mutableStateOf("") }
    val sought = query ?: typed
    fun seek(words: String) {
        typed = words
        onQuery(words)
    }
    val every = pages.flatMap { it.withPages }
    val page = every.firstOrNull { it.key == open } ?: pages.first()
    // By page, so that each starts at its own top.
    val view = key(page.key, sought.isEmpty()) { rememberScrollState().let { remember { PageView(it) } } }
    val sections by rememberUpdatedState(page.sections)
    val inView by remember(view) { derivedStateOf { view.inView(sections) } }
    val scope = rememberCoroutineScope()
    var lists by remember { mutableStateOf(true) }
    fun list(shown: Boolean) {
        lists = shown
        onListed(shown)
    }
    // Another page asked for from elsewhere is what is to be seen.
    val asked = remember { arrayOf(open) }
    LaunchedEffect(open) {
        if (asked[0] != open && (listed ?: lists)) list(false)
        asked[0] = open
    }
    val phoneList = rememberScrollState()
    // Given as state, so that it is composed anew as what it shows changes: left to the box, which composes as it is
    // measured, the first words put in the search as it got the keyboard were never searched for.
    val inside by rememberUpdatedState<@Composable BoxWithConstraintsScope.() -> Unit> inside@{
        if (maxWidth < NARROW) return@inside CompositionLocalProvider(LocalNarrow provides true) {
            if (listed ?: lists) Column(Modifier.fillMaxSize()) {
                SearchField(sought, ::seek, Ditto.words.searchSettings, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp))
                fun enter(key: String) {
                    seek("")
                    asked[0] = key
                    onOpen(key)
                    list(false)
                }
                if (sought.isNotEmpty()) Found(every, sought, view, Modifier.weight(1f).fillMaxWidth(), ::enter)
                else Box(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxSize().middleScroll(phoneList).verticalScroll(phoneList).padding(horizontal = 8.dp)) {
                        @Composable
                        fun Rows(of: List<SettingsPage>, depth: Int) {
                            for (each in of) {
                                PhonePageName(each, depth) { enter(each.key) }
                                Rows(each.pages, depth + 1)
                            }
                        }
                        Rows(pages, 0)
                        if (foot.isNotEmpty()) Text(foot, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant, lines = 3)
                    }
                    Scrollbar(scrolled(phoneList), Modifier.align(Alignment.CenterEnd))
                }
            } else {
                val aside = page.aside
                // It takes the page's place as the page took the list's.
                Box(Modifier.fillMaxSize()) {
                    if (aside == null) Column(Modifier.fillMaxSize()) {
                        PageHead(page) { list(true) }
                        key(page.key) { PageBody(page, view, Modifier.weight(1f).fillMaxWidth(), headed = true) }
                    } else Looking(true, aside.onClose, Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().lookedAt()) {
                            Head(aside.title, aside.onClose) { aside.actions(this) }
                            ScrollColumn(Modifier.weight(1f)) { PropertyRows(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), content = aside.content) }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(220.dp).fillMaxHeight().background(Ditto.colors.surfaceLow).padding(start = LIST_SIDE, top = 16.dp, bottom = 16.dp)) {
                SearchField(sought, ::seek, Ditto.words.searchSettings, Modifier.fillMaxWidth().padding(end = LIST_SIDE, bottom = 10.dp))
                Box(Modifier.weight(1f)) {
                    val list = rememberScrollState()
                    // The bar's lane is the room beside the rows, never over the lit one.
                    Column(Modifier.fillMaxSize().middleScroll(list).verticalScroll(list).padding(end = LIST_SIDE), Arrangement.spacedBy(2.dp)) {
                        @Composable
                        fun Names(of: List<SettingsPage>, depth: Int) {
                            for (each in of) {
                                val on = each === page && sought.isEmpty()
                                PageName(each, on, depth) {
                                    seek("")
                                    onOpen(each.key)
                                }
                                // While settings without a name are in view, the section after them is the one lit.
                                val lit = each.sections.indices.firstOrNull { it >= inView && each.sections[it].name.isNotEmpty() }
                                if (on && each.sections.size > 1) each.sections.forEachIndexed { at, section ->
                                    if (section.name.isNotEmpty()) SectionName(section.name, at == lit, depth) {
                                        view.focused = -1
                                        scope.launch { view.scroll.animateScrollTo(view.tops[at] ?: 0) }
                                    }
                                }
                                if (page in each.withPages) Names(each.pages, depth + 1)
                            }
                        }
                        Names(pages, 0)
                    }
                    Scrollbar(scrolled(list), Modifier.align(Alignment.CenterEnd))
                }
                if (foot.isNotEmpty()) Text(foot, Modifier.padding(start = 10.dp, end = 10.dp + LIST_SIDE, top = 8.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant, lines = 3)
            }
            val place = Modifier.weight(1f).fillMaxHeight()
            if (sought.isNotEmpty()) Found(every, sought, view, place) {
                seek("")
                onOpen(it)
            } else key(page.key) { PageAndAside(page, view, place) }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) { inside() }
}

/** Less than this and there is room for the list or a page, not both. */
private val NARROW = 600.dp

/** What stands over a page that took the list's place: the way back to it, the page's name, and what puts the page back. */
@Composable
private fun PageHead(page: SettingsPage, onBack: () -> Unit) = Head(page.name, onBack) {
    if (page.onReset != null) IconButton(DittoIcons.RestartAlt, Ditto.words.resetPage, page.onReset, size = IconSize.Tool, enabled = page.changed)
}

@Composable
private fun Head(name: String, onBack: () -> Unit, end: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        IconButton(DittoIcons.ArrowBack, Ditto.words.back, onBack, size = IconSize.Tool)
        Text(name, Modifier.weight(1f).semantics { heading() }, Ditto.type.title.copy(lineHeight = 24.sp, fontWeight = FontWeight.Medium), Ditto.colors.onSurface)
        end()
    }
}

@Composable
private fun PhonePageName(page: SettingsPage, depth: Int, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).pressable(RoundedCornerShape(12.dp), onClick = onOpen).padding(start = 16.dp + 24.dp * depth, end = 16.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
    ) {
        Icon(page.icon, null, size = 20.dp)
        Text(page.name, Modifier.weight(1f), Ditto.type.body.copy(fontSize = 16.sp, lineHeight = 24.sp), Ditto.colors.onSurface)
    }
}

/** One [page] of settings by itself, as [Preferences] shows it beside its list. */
@Composable
public fun SettingsPageBody(page: SettingsPage, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    PageAndAside(page, remember { PageView(scroll) }, modifier)
}

/** [page], and beside it the settings of what is picked on it. */
@Composable
private fun PageAndAside(page: SettingsPage, view: PageView, modifier: Modifier) {
    val aside = page.aside
    Looking(aside != null, { aside?.onClose?.invoke() }, modifier) {
        // Over the page, which keeps all its room: nothing in it moves as this comes and goes, not even under a press that ends it.
        Box(Modifier.fillMaxSize()) {
            PageBody(page, view, Modifier.fillMaxSize(), covered = if (aside == null) 0.dp else ASIDE)
            if (aside != null) Panel(aside.title, Modifier.align(Alignment.CenterEnd).width(ASIDE).fillMaxHeight().background(Ditto.colors.surface).lookedAt(), aside.icon, Edge.Right, actions = aside.actions, content = aside.content)
        }
    }
}

@Composable
private fun PageBody(page: SettingsPage, view: PageView, modifier: Modifier, headed: Boolean = false, covered: Dp = 0.dp) {
    if (page.content != null) return page.content.invoke(modifier)
    val reset: @Composable () -> Unit = {
        if (page.onReset != null && !headed) Button(Ditto.words.resetPage, page.onReset, kind = if (page.changed) ButtonKind.Plain else ButtonKind.Text, icon = DittoIcons.Undo, enabled = page.changed)
    }
    Column(modifier) {
        if (page.top != null) Column(Modifier.padding(start = side(), end = side(), top = if (headed) 4.dp else 20.dp).widthIn(max = WIDE_COLUMN).fillMaxWidth()) { page.top.invoke(this, reset) }
        // An action has the end of its heading to itself: the button that puts the page back then takes a line of its own.
        val crowded = !headed && page.onReset != null && page.sections.firstOrNull()?.action != null
        Sections(
            view, Modifier.weight(1f), page.sections, underTop = page.top != null, covered = covered,
            before = { if (crowded && page.top == null) Row(Modifier.widthIn(max = columnOf(page.sections)).fillMaxWidth().padding(bottom = 10.dp), Arrangement.End) { reset() } },
            corner = reset.takeIf { page.top == null && !headed },
        ) { at, section ->
            // A page without sections keeps its name.
            val name = if (page.sections.size == 1 && section.name.isEmpty()) page.name else section.name
            if (name.isNotEmpty() && !(headed && name == page.name)) Heading(name) {
                if (section.action != null) section.action.invoke() else if (at == 0 && page.top == null) reset()
            }
        }
    }
}

/**
 * [sections] one under another in a page's column, which [view] follows, each under its [heading]. Where the first of
 * several has none, [corner] stands at the end of its first setting, or over it where there is little room. [underTop], they scroll out of sight a little below
 * what stands still over them, fading out there rather than cut off. [covered] is how much of its right something lies over.
 */
@Composable
private fun Sections(
    view: PageView, modifier: Modifier, sections: List<SettingsSection>, underTop: Boolean = false, covered: Dp = 0.dp, before: @Composable () -> Unit = {}, corner: (@Composable () -> Unit)? = null,
    heading: @Composable (Int, SettingsSection) -> Unit,
) = Box(modifier) {
    val gap = if (underTop) UNDER_TOP else 0.dp
    val narrow = LocalNarrow.current
    val column = if (underTop) WIDE_COLUMN else columnOf(sections)
    Column(
        Modifier.fillMaxSize().padding(top = gap).then(if (underTop) Modifier.fadesUp { view.scroll.value } else Modifier)
            .middleScroll(view.scroll).verticalScroll(view.scroll).padding(start = side(), end = side(), top = (if (narrow) 10.dp else 20.dp) - gap, bottom = 20.dp),
    ) {
        CompositionLocalProvider(LocalLabelColumn provides remember { LabelColumn(SETTING_NAME) }) {
            before()
            sections.forEachIndexed { at, section ->
                Column(
                    Modifier.widthIn(max = column).fillMaxWidth().padding(top = if (at == 0) 0.dp else if (narrow) 17.dp else 22.dp).onGloballyPositioned { view.tops[at] = it.positionInParent().y.toInt() }
                        .onFocusChanged { if (it.hasFocus) view.focused = at else if (view.focused == at) view.focused = -1 },
                ) {
                    heading(at, section)
                    if (section.note.isNotEmpty()) Text(section.note, Modifier.widthIn(max = NOTE), Ditto.type.caption, Ditto.colors.onSurfaceVariant, lines = 4)
                    if (at == 0 && corner != null && section.name.isEmpty() && sections.size > 1) Cornered(corner, column) { Settings(section) } else Settings(section)
                    section.more?.invoke(this)
                }
            }
        }
    }
    Scrollbar(scrolled(view.scroll), Modifier.align(Alignment.CenterEnd).padding(end = covered))
}

/** [content] with [corner] at its top right, in a room of its own there; or on a line over it, where both would be cramped. */
@Composable
private fun Cornered(corner: @Composable () -> Unit, column: Dp, content: @Composable () -> Unit) = Layout(
    { Box { corner() }; Column { content() } }, Modifier.widthIn(max = column).fillMaxWidth(),
) { (first, second), room ->
    val end = first.measure(Constraints(maxWidth = room.maxWidth))
    val beside = room.maxWidth >= COLUMN.roundToPx()
    val rows = second.measure(Constraints(maxWidth = if (beside && end.width > 0) room.maxWidth - end.width - 16.dp.roundToPx() else room.maxWidth))
    val down = if (beside || end.height == 0) 0 else end.height + 10.dp.roundToPx()
    layout(room.maxWidth, maxOf(end.height, down + rows.height)) {
        end.placeRelative(room.maxWidth - end.width, 0)
        rows.placeRelative(0, down)
    }
}

/** Beside a page's column. */
@Composable
private fun side(): Dp = if (LocalNarrow.current) 16.dp else 28.dp

/** Between a page's top, which stands still, and what scrolls below it. */
private val UNDER_TOP = 8.dp

@Composable
private fun Settings(section: SettingsSection) {
    val settings = section.settings
    settings.forEachIndexed { at, setting ->
        val first = at == 0 || settings[at - 1].group != setting.group
        if (first && setting.group.isNotEmpty()) Text(setting.group, Modifier.padding(top = if (at == 0) 2.dp else 12.dp, bottom = 4.dp).semantics { heading() }, Ditto.type.small, Ditto.colors.primary)
        if (!section.list) SettingRow(setting) else SettingPiece(setting, first, last = settings.getOrNull(at + 1)?.group != setting.group)
    }
}

@Composable
private fun SettingRow(setting: Setting) = Column(Modifier.padding(vertical = if (LocalNarrow.current) 7.dp else 2.dp)) {
    if (setting.row != null) Column(Modifier.fillMaxWidth()) { setting.row.invoke(this, false) }
    else PropertyRow(setting.name, changed = setting.default, onBack = setting.onDefault, tip = setting.about, onPage = true, value = setting.value)
    Note(setting)
}

@Composable
private fun Note(setting: Setting) {
    if (setting.note.isNotEmpty()) Text(setting.note, Modifier.padding(top = 2.dp, bottom = 4.dp).widthIn(max = NOTE), Ditto.type.small, Ditto.colors.onSurfaceVariant, lines = 4)
}

/** A setting on a ground of its own, 2 from the next, as an [ItemList]'s piece. */
@Composable
private fun SettingPiece(setting: Setting, first: Boolean, last: Boolean) {
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    Column(
        Modifier.fillMaxWidth().padding(bottom = if (last) 0.dp else 2.dp).hoverable(source)
            .background(if (pointed) Ditto.colors.surfaceHigh else Ditto.raised, pieceShape(first, last, lit = false)).padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        if (setting.row != null) setting.row.invoke(this, pointed)
        else PropertyRow(setting.name, changed = setting.default, onBack = setting.onDefault, tip = setting.about, onPage = true, value = setting.value)
        Note(setting)
    }
}

/**
 * How well [query] finds a setting, best first: its words whole in the name, at the start of a word there, inside one, in
 * its other words or its help, or only its letters in the name one after another; null where it does not.
 */
internal fun Setting.foundBy(query: String): FoundBy? {
    val sought = query.trim()
    var best: FoundBy? = null
    var at = name.indexOf(sought, ignoreCase = true)
    while (at >= 0 && best != FoundBy.Word) {
        val end = at + sought.length
        val starts = at == 0 || !name[at - 1].isLetterOrDigit()
        val here = if (!starts) FoundBy.Inside else if (end == name.length || !name[end].isLetterOrDigit()) FoundBy.Word else FoundBy.WordStart
        if (best == null || here < best) best = here
        at = name.indexOf(sought, at + 1, ignoreCase = true)
    }
    return best ?: when {
        (others + about + note).any { it.contains(sought, ignoreCase = true) } -> FoundBy.OtherWords
        matchScore(name, sought) != null -> FoundBy.Letters
        else -> null
    }
}

/** How a setting is found, the best first ([foundBy]). */
internal enum class FoundBy { Word, WordStart, Inside, OtherWords, Letters }

/** The settings of [section] that [query] finds, best first, those of one group together; and how well the best is found. */
private fun hitsIn(section: SettingsSection, query: String): Pair<List<Setting>, FoundBy>? {
    val hits = section.settings.mapNotNull { setting -> setting.foundBy(query)?.let { setting to it } }
    if (hits.isEmpty()) return null
    val groups = hits.groupBy { it.first.group }.values.map { group -> group.sortedBy { it.second } }.sortedBy { it.first().second }
    return groups.flatten().map { it.first } to groups.first().first().second
}

@Composable
private fun Found(pages: List<SettingsPage>, query: String, view: PageView, modifier: Modifier, onOpen: (key: String) -> Unit) {
    val found = pages.flatMap { page ->
        page.sections.mapNotNull { section ->
            val hits = hitsIn(section, query)
            // A table of the person's own has no settings to match: its section's name finds it.
            val more = section.more.takeIf { section.settings.isEmpty() && section.name.ifEmpty { page.name }.contains(query, ignoreCase = true) }
            val name = if (section.name.isEmpty() || page.sections.size == 1) page.name else "${page.name}, ${section.name.replaceFirstChar { it.lowercase() }}"
            if (hits == null && more == null) null else SettingsSection(name, hits?.first.orEmpty(), section.list, note = section.note, more = more) to (hits?.second ?: FoundBy.Inside)
        }
    }.sortedBy { it.second }.map { it.first }
    // A page with a layout of its own is opened, as nothing of it can be shown here.
    val whole = pages.filter { it.content != null && (it.name.contains(query, ignoreCase = true) || it.about.contains(query, ignoreCase = true)) }
    Sections(view, modifier, found, before = {
        if (found.isEmpty() && whole.isEmpty()) Text(Ditto.words.nothingByThatName, color = Ditto.colors.onSurfaceVariant)
        for (page in whole) Row(Modifier.padding(bottom = if (page === whole.last()) 14.dp else 2.dp)) { Button(page.name, { onOpen(page.key) }, kind = ButtonKind.Text, icon = page.icon) }
    }) { _, section -> Heading(section.name) {} }
}

@Composable
private fun Heading(name: String, end: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().then(if (LocalNarrow.current) Modifier.padding(bottom = 9.dp) else Modifier.padding(bottom = 6.dp).heightIn(min = 32.dp)), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f).semantics { heading() }, Ditto.type.headline, Ditto.colors.onSurface)
        end()
    }
}

@Composable
private fun PageName(page: SettingsPage, on: Boolean, depth: Int, onOpen: () -> Unit) {
    Tooltip(page.about, side = Side.Right) { Row(
        Modifier.fillMaxWidth().height(Ditto.sizes.row).choosable(RoundedCornerShape(8.dp), on, ground = if (on) Ditto.colors.secondaryContainer else Color.Transparent, onClick = onOpen).padding(start = 10.dp + NEST * depth, end = 10.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Icon(page.icon, null, size = Ditto.sizes.smallIcon)
        Text(page.name, style = Ditto.type.label, color = Ditto.colors.onSurface)
    } }
}

/** Greyer than a page's name, until it is the one in view. */
@Composable
private fun SectionName(name: String, inView: Boolean, depth: Int, onGo: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(if (Ditto.touch) 40.dp else 26.dp).choosable(RoundedCornerShape(8.dp), inView, onClick = onGo).padding(start = 23.dp + NEST * depth, end = 10.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(3.dp).height(14.dp).background(if (inView) Ditto.colors.primary else Color.Transparent, RoundedCornerShape(2.dp)))
        Text(name, style = Ditto.type.small, color = if (inView) Ditto.colors.onSurface else Ditto.colors.onSurfaceVariant.copy(alpha = 0.72f))
    }
}

private val COLUMN = 640.dp

/** The column of commands and of a page with a top of its own, as the one of keys: its rows hold four columns. */
private val WIDE_COLUMN = 760.dp

/** All on a page has the same left and right edge, so one section of commands widens the others. */
private fun columnOf(sections: List<SettingsSection>): Dp = if (sections.any { it.list }) WIDE_COLUMN else COLUMN

/** How wide the settings of what is picked on a page stand beside it. */
private val ASIDE = 288.dp

/** How wide help written out under a setting is at most. */
private val NOTE = 492.dp

/** Beside the rows of the list of pages, as wide as a [Scrollbar]'s lane, which stands there. */
private val LIST_SIDE = 12.dp

/** How wide a page's names stand, and how far in the list a page under another. */
private val SETTING_NAME = 214.dp
private val NEST = 16.dp

/** How wide a setting's field is on a page, close behind its name: a choice, a number, a slider. */
public val settingWidth: Dp = 280.dp

/** Makes a field as wide as those of settings are: [settingWidth] beside its name, and all of the width below it, under 600 wide. */
@Composable
public fun Modifier.asSettingWide(): Modifier = if (LocalNarrow.current) fillMaxWidth() else width(settingWidth)

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun Preferences(
    pages: List<SettingsPage>, open: String, onOpen: (key: String) -> Unit, modifier: Modifier = Modifier, foot: String = "", query: String? = null, onQuery: (String) -> Unit = {},
): Unit = Preferences(pages, open, onOpen, modifier, foot, query, onQuery, null, {})
