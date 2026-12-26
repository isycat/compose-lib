package com.isycat.compose.ditto

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A small drawing in the theme's own colours, on a field of 96 by 72: lines, accented where they matter, and that part
 * filled. Cuts are solid and folds dashed. Each path is written as an SVG's is.
 */
public class Diagram(draw: Pen.() -> Unit) {
    private enum class Ink { Line, Accent, Part }

    private class Mark(val path: Path, val ink: Ink, val folds: Boolean, val wide: Float)

    private val marks = mutableListOf<Mark>()

    init {
        Pen().draw()
    }

    public inner class Pen internal constructor() {
        public fun line(path: String, folds: Boolean = false, wide: Float = 2f): Unit = put(path, Ink.Line, folds, wide)
        public fun accent(path: String, folds: Boolean = false, wide: Float = 2f): Unit = put(path, Ink.Accent, folds, wide)

        /** Accented and filled. */
        public fun part(path: String, folds: Boolean = false, wide: Float = 2f): Unit = put(path, Ink.Part, folds, wide)

        private fun put(path: String, ink: Ink, folds: Boolean, wide: Float) {
            marks += Mark(PathParser().parsePathString(path).toPath(), ink, folds, wide)
        }
    }

    /** Draws it as large as [modifier] says, 96 by 72 by itself. */
    @Composable
    public fun Drawn(modifier: Modifier = Modifier) {
        val line = Ditto.colors.onSurfaceVariant
        val accent = Ditto.colors.primary
        val fill = Ditto.colors.track
        Canvas(modifier.size(96.dp, 72.dp)) {
            scale(size.width / 96f, size.height / 72f, Offset.Zero) {
                for (mark in marks) {
                    if (mark.ink == Ink.Part) drawPath(mark.path, fill)
                    val dashes = if (mark.folds) PathEffect.dashPathEffect(floatArrayOf(4f, 4f)) else null
                    drawPath(mark.path, if (mark.ink == Ink.Line) line else accent, style = Stroke(mark.wide, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dashes))
                }
            }
        }
    }
}

/**
 * A preset in a grid of them: its [drawing] and its name. A press opens it, or with [chosen] picks it, for a panel beside
 * the tiles. [line] stands quietly under the name where it tells presets apart, as a code or a size.
 */
@Composable
public fun DiagramTile(name: String, drawing: Diagram, onClick: () -> Unit, modifier: Modifier = Modifier, chosen: Boolean = false, tip: String = "", line: String = ""): Unit =
    Tile(name, onClick, modifier, chosen, tip, line) { drawing.Drawn() }

@Deprecated("Kept for programs built against 1.0.8", level = DeprecationLevel.HIDDEN)
@Composable
public fun DiagramTile(name: String, drawing: Diagram, onClick: () -> Unit, modifier: Modifier = Modifier, chosen: Boolean = false, tip: String = ""): Unit =
    DiagramTile(name, drawing, onClick, modifier, chosen, tip, "")

@Composable
private fun Tile(name: String, onClick: () -> Unit, modifier: Modifier, chosen: Boolean, tip: String, line: String, picture: @Composable () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Tooltip(tip, modifier) {
        Column(Modifier.width(128.dp), Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.fillMaxWidth().height(92.dp).pressable(shape, ground = if (chosen) Ditto.colors.primaryContainer else Ditto.colors.card, onClick = onClick)
                    .border(if (chosen) 2.dp else 1.dp, if (chosen) Ditto.colors.primary else Ditto.colors.line, shape),
                Alignment.Center,
            ) { picture() }
            Column(Modifier.padding(start = 4.dp)) {
                Text(name, style = Ditto.type.body.copy(fontWeight = FontWeight.SemiBold), color = Ditto.colors.onSurface, lines = 2)
                if (line.isNotEmpty()) Text(line, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
            }
        }
    }
}

/** One of the up to three things a program begins with. The first is its main one. */
public class StartAction(public val name: String, public val about: String, public val icon: ImageVector, public val keys: List<String> = emptyList(), public val onClick: () -> Unit)

/**
 * Something worked on before, with a [picture] of what it really looks like; without one, as a directory, a row with its
 * [icon] and where it lies.
 */
public class RecentDocument(
    public val name: String,
    /** Where it lies: its tooltip, and under the name of one without a picture. */
    public val path: String,
    /** Not where it was: it stays, dimmed, until it is found again or removed. */
    public val missing: Boolean = false,
    public val onFind: () -> Unit = {},
    public val onRemove: (() -> Unit)? = null,
    public val menu: () -> List<MenuEntry> = { emptyList() },
    public val onOpen: () -> Unit,
    public val icon: ImageVector = DittoIcons.FolderOpen,
    /** Stands under the name of one with a picture, where that tells it apart, as its kind. The search finds it by this too. */
    public val line: String = "",
    public val picture: (@Composable () -> Unit)? = null,
) {
    @Deprecated("Kept for programs built against 1.0.8", level = DeprecationLevel.HIDDEN)
    public constructor(
        name: String, path: String, missing: Boolean = false, onFind: () -> Unit = {}, onRemove: (() -> Unit)? = null, menu: () -> List<MenuEntry> = { emptyList() }, onOpen: () -> Unit,
        icon: ImageVector = DittoIcons.FolderOpen, picture: (@Composable () -> Unit)? = null,
    ) : this(name, path, missing, onFind, onRemove, menu, onOpen, icon, "", picture)
}

/** Something to start from. */
public class Preset(
    public val name: String,
    public val drawing: Diagram,
    /** Its tooltip. */
    public val about: String = "",
    public val chosen: Boolean = false,
    /** Stands under its name where that tells it apart, as a code or a size. The search finds it by this too. */
    public val line: String = "",
    public val onOpen: () -> Unit,
) {
    @Deprecated("Kept for programs built against 1.0.8", level = DeprecationLevel.HIDDEN)
    public constructor(name: String, drawing: Diagram, about: String = "", chosen: Boolean = false, onOpen: () -> Unit) : this(name, drawing, about, chosen, "", onOpen)
}

/** [presets] under a [name] of their own: samples, kinds of box. */
public class PresetGroup(public val name: String, public val presets: List<Preset>)

/**
 * Where a program opens, and where something new begins inside one: at the left its [mark], its name, a [line] on what it is
 * for and up to three [actions], then what more it has there ([side]); at the right the [recent] documents under
 * [recentName], the [presets], and the program's own cards ([below]). Typing anywhere filters both, and
 * Enter opens the first. A preset that has settings opens them in a panel [beside] the tiles. Many groups of them stand side by
 * side under one [presetsName], each with a small name of its own; without it each has a large one.
 */
@Composable
public fun StartPage(
    name: String,
    line: String,
    mark: Painter,
    actions: List<StartAction>,
    recent: List<RecentDocument>,
    presets: List<PresetGroup>,
    modifier: Modifier = Modifier,
    /** The name as the program writes it, in place of plain text. */
    wordmark: (@Composable () -> Unit)? = null,
    /** Small print at the foot, as the build. */
    foot: String = "",
    recentName: String = Ditto.words.recent,
    /** What the search field says while empty. Null for none until something is typed, as over a few directories. */
    search: String? = Ditto.words.search,
    side: (@Composable ColumnScope.() -> Unit)? = null,
    below: (@Composable ColumnScope.() -> Unit)? = null,
    beside: (@Composable () -> Unit)? = null,
    presetsName: String = "",
) {
    var query by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    val page = remember { FocusRequester() }
    LaunchedEffect(Unit) { page.requestFocus() }
    fun fits(text: String) = query.isEmpty() || matchScore(text, query) != null
    fun documentsFound() = recent.filter { fits(it.name) || it.line.isNotEmpty() && fits(it.line) }
    fun groupsFound() = presets.map { group -> PresetGroup(group.name, group.presets.filter { fits(it.name) || it.line.isNotEmpty() && fits(it.line) }) }.filter { it.presets.isNotEmpty() }
    val documents = documentsFound()
    val groups = groupsFound()
    // Enter may come before what was typed is drawn: it opens what the words find now, not what the last frame showed.
    fun openFirst() {
        documentsFound().firstOrNull { !it.missing }?.onOpen?.invoke() ?: groupsFound().firstOrNull()?.presets?.first()?.onOpen?.invoke()
    }
    Box(
        modifier.fillMaxSize().background(Ditto.colors.surface).clipToBounds().onKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || typing || event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onKeyEvent false
            val letter = event.utf16CodePoint
            when {
                event.key == Key.Escape && query.isNotEmpty() -> query = ""
                event.key == Key.Enter && query.isNotEmpty() -> openFirst()
                event.key == Key.Backspace && query.isNotEmpty() -> query = query.dropLast(1)
                letter in 33..0xDFFF && letter != 127 -> query += letter.toChar()
                else -> return@onKeyEvent false
            }
            true
        }.focusRequester(page).focusable(),
    ) {
        // The mark once more, large and faint, off the corner.
        Image(mark, null, Modifier.align(Alignment.BottomEnd).offset(170.dp, 190.dp).requiredSize(640.dp).rotate(-14f).alpha(0.05f))
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = 56.dp, end = 24.dp, top = 56.dp, bottom = 40.dp).width(300.dp), Arrangement.spacedBy(4.dp)) {
                Image(mark, null, Modifier.offset((-4).dp).size(104.dp))
                if (wordmark != null) wordmark() else Text(name, Modifier.semantics { heading() }, Ditto.type.headline, Ditto.colors.onSurface)
                Text(line, style = Ditto.type.page, color = Ditto.colors.onSurfaceVariant, lines = 4)
                Spacer(Modifier.height(20.dp))
                actions.take(3).forEachIndexed { at, action -> Begins(action, main = at == 0) }
                side?.invoke(this)
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 40.dp, top = 56.dp, bottom = 40.dp)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(recentName, Modifier.weight(1f).semantics { heading() }, Ditto.type.headline, Ditto.colors.onSurface)
                        if (search != null || query.isNotEmpty() || typing) SearchField(query, { query = it }, search ?: Ditto.words.search, Modifier.width(240.dp).onFocusChanged { typing = it.hasFocus }, onEnter = ::openFirst)
                    }
                    val (pictured, plain) = documents.partition { it.picture != null }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { pictured.forEach { Document(it) } }
                    if (pictured.isNotEmpty() && plain.isNotEmpty()) Spacer(Modifier.height(16.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { plain.forEach { PlainDocument(it) } }
                    if (documents.isEmpty() && (query.isEmpty() || groups.isEmpty())) Text(if (query.isEmpty()) Ditto.words.nothingRecent else Ditto.words.nothingByThatName, color = Ditto.colors.onSurfaceVariant)
                    if (presetsName.isEmpty()) groups.forEach { Presets(it) } else if (groups.isNotEmpty()) PresetsTogether(presetsName, groups)
                    below?.invoke(this)
                }
                if (beside != null) Box(Modifier.align(Alignment.TopEnd).padding(16.dp)) { beside() }
            }
        }
        if (foot.isNotEmpty()) Text(foot, Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 12.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant)
    }
}

@Deprecated("Kept for programs built against 1.0.8", level = DeprecationLevel.HIDDEN)
@Composable
public fun StartPage(
    name: String, line: String, mark: Painter, actions: List<StartAction>, recent: List<RecentDocument>, presets: List<PresetGroup>, modifier: Modifier = Modifier, wordmark: (@Composable () -> Unit)? = null,
    foot: String = "", recentName: String = Ditto.words.recent, search: String? = Ditto.words.search, side: (@Composable ColumnScope.() -> Unit)? = null, below: (@Composable ColumnScope.() -> Unit)? = null,
    beside: (@Composable () -> Unit)? = null,
): Unit = StartPage(name, line, mark, actions, recent, presets, modifier, wordmark, foot, recentName, search, side, below, beside, "")

@Composable
private fun Presets(group: PresetGroup) {
    PageHeading(group.name)
    Tiles(group, 16.dp)
}

@Composable
private fun PresetsTogether(name: String, groups: List<PresetGroup>) {
    PageHeading(name)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        for (group in groups) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (group.name.isNotEmpty()) Text(group.name, Modifier.semantics { heading() }, Ditto.type.heading, Ditto.colors.primary)
            Tiles(group, 12.dp)
        }
    }
}

@Composable
private fun PageHeading(name: String) = Text(name, Modifier.padding(top = 32.dp, bottom = 14.dp).semantics { heading() }, Ditto.type.headline, Ditto.colors.onSurface)

@Composable
private fun Tiles(group: PresetGroup, apart: Dp) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(apart), verticalArrangement = Arrangement.spacedBy(apart)) {
        group.presets.forEach { DiagramTile(it.name, it.drawing, it.onOpen, chosen = it.chosen, tip = it.about, line = it.line) }
    }
}

@Composable
private fun Begins(action: StartAction, main: Boolean) {
    val ink = if (main) Ditto.colors.onPrimary else Ditto.colors.onSurface
    Row(
        Modifier.padding(top = 6.dp).fillMaxWidth().heightIn(min = 60.dp).pressable(RoundedCornerShape(14.dp), ground = if (main) Ditto.colors.primary else Ditto.colors.card, onClick = action.onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Icon(action.icon, null, size = 20.dp, tint = if (main) ink else Ditto.colors.primary)
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            Text(action.name, style = Ditto.type.page.copy(fontWeight = FontWeight.SemiBold), color = ink)
            if (action.about.isNotEmpty()) Text(action.about, style = Ditto.type.caption, color = ink.copy(alpha = 0.8f), lines = 3)
        }
        if (!Ditto.touch) Keycaps(action.keys)
    }
}

private fun entriesOf(document: RecentDocument, words: DittoWords): List<MenuEntry> = buildList {
    if (document.missing) add(MenuItem(words.findIt, onClick = document.onFind))
    addAll(document.menu())
    if (document.onRemove != null) add(MenuItem(words.remove, onClick = document.onRemove))
}

/** What stands on one that is not where it was, at full strength over what is dimmed. */
@Composable
private fun RowScope.WaysBack(document: RecentDocument) {
    Button(Ditto.words.findIt, document.onFind)
    if (document.onRemove != null) Button(Ditto.words.remove, document.onRemove, kind = ButtonKind.Text)
}

/** Two to a row where four pictures would stand. */
@Composable
private fun PlainDocument(document: RecentDocument) {
    val words = Ditto.words
    ContextMenu({ entriesOf(document, words) }) {
        Box(Modifier.width(484.dp), Alignment.CenterEnd) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).pressable(RoundedCornerShape(12.dp), enabled = !document.missing, ground = Ditto.colors.card, onClick = document.onOpen).padding(horizontal = 14.dp, vertical = 8.dp),
                Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
            ) {
                Icon(document.icon, null, tint = Ditto.colors.primary)
                Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
                    Text(document.name, style = Ditto.type.body.copy(fontWeight = FontWeight.SemiBold), color = Ditto.colors.onSurface)
                    Text(document.path, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
                }
            }
            if (document.missing) Row(Modifier.padding(end = 10.dp), Arrangement.spacedBy(8.dp)) { WaysBack(document) }
        }
    }
}

@Composable
private fun Document(document: RecentDocument) {
    val shape = RoundedCornerShape(12.dp)
    val words = Ditto.words
    Tooltip(document.path) {
        ContextMenu({ entriesOf(document, words) }) {
            Column(Modifier.width(232.dp).pressable(shape, enabled = !document.missing, ground = Ditto.colors.card, onClick = document.onOpen)) {
                Box(Modifier.fillMaxWidth().height(130.dp).background(Ditto.colors.surfaceContainer), Alignment.Center) { document.picture?.invoke() }
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), Arrangement.spacedBy(2.dp)) {
                    Text(document.name, style = Ditto.type.body.copy(fontWeight = FontWeight.SemiBold), color = Ditto.colors.onSurface)
                    if (document.line.isNotEmpty()) Text(document.line, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
                }
            }
            if (document.missing) Row(Modifier.width(232.dp).height(130.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { WaysBack(document) }
        }
    }
}
