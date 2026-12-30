package com.isycat.compose.ditto

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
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
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/**
 * A small drawing in the theme's own colours, on a field of 96 by 72: lines, accented where they matter, and that part
 * filled. Cuts are solid and folds dashed. Each path is written as an SVG's is.
 */
@Stable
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

/** A [DiagramTile] with a real [picture] of the thing, as a sample or a sound's wave: it fills the frame, 128 by 92. */
@Composable
public fun PictureTile(name: String, onClick: () -> Unit, modifier: Modifier = Modifier, chosen: Boolean = false, tip: String = "", line: String = "", picture: @Composable () -> Unit): Unit =
    Tile(name, onClick, modifier, chosen, tip, line) { Filling(picture) }

@Composable
private fun Filling(picture: @Composable () -> Unit) = Box(Modifier.fillMaxSize().clip(TILE), Alignment.Center) { picture() }

private val TILE = RoundedCornerShape(14.dp)

@Composable
private fun Tile(name: String, onClick: () -> Unit, modifier: Modifier, chosen: Boolean, tip: String, line: String, badge: ImageVector? = null, picture: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Tooltip(tip, modifier) {
        // One button, name and all; the picture alone shows the press.
        Column(Modifier.width(128.dp).pointerHoverIcon(PointerIcon.Hand).clickable(source, null, role = Role.Button, onClick = onClick), Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.fillMaxWidth().height(92.dp).focusRing(TILE, source).background(if (chosen) Ditto.colors.primaryContainer else Ditto.colors.card, TILE).clip(TILE).indication(source, LocalIndication.current)
                    .border(if (chosen) 2.dp else 1.dp, if (chosen) Ditto.colors.primary else Ditto.colors.line, TILE),
                Alignment.Center,
            ) {
                picture()
                if (badge != null) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(20.dp).background(Ditto.colors.tertiaryContainer, CircleShape), Alignment.Center) {
                    Icon(badge, null, size = 12.dp, tint = Ditto.colors.onTertiaryContainer)
                }
            }
            Column(Modifier.padding(start = 4.dp)) {
                Text(name, style = Ditto.type.body.copy(fontWeight = FontWeight.SemiBold), color = Ditto.colors.onSurface, lines = 2)
                if (line.isNotEmpty()) NamingText(line, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
            }
        }
    }
}

/** One of the up to three things a program begins with. The first is its main one. */
@Stable
public class StartAction(public val name: String, public val about: String, public val icon: ImageVector, public val keys: List<String> = emptyList(), public val onClick: () -> Unit)

/**
 * Something worked on before, with a [picture] of what it really looks like; without one, as a directory, a row with its
 * [icon] and where it lies.
 */
public class RecentDocument(
    public val name: String,
    /** Where it lies: its tooltip, and under the name of one without a picture. */
    public val path: String,
    /** Not where it was: it stays, and says so with its [path], until it is found again or removed. */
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
@Stable
public class Preset internal constructor(
    public val name: String,
    /** Empty where it has a [picture]. */
    public val drawing: Diagram,
    /** Its tooltip. */
    public val about: String = "",
    public val chosen: Boolean = false,
    /** Stands under its name where that tells it apart, as a code or a size. The search finds it by this too. */
    public val line: String = "",
    /** What it really looks like, in place of a drawing. */
    public val picture: (@Composable () -> Unit)?,
    /** Stands small and round in its corner, for one that comes from elsewhere: [DittoIcons.Extension] on a plugin's. */
    public val badge: ImageVector?,
    /** Its tile's: a program that takes files on it hears where it lies, and draws its own ring round it. */
    public val modifier: Modifier,
    public val onOpen: () -> Unit,
) {
    public constructor(name: String, drawing: Diagram, about: String = "", chosen: Boolean = false, line: String = "", badge: ImageVector? = null, modifier: Modifier = Modifier, onOpen: () -> Unit) :
        this(name, drawing, about, chosen, line, null, badge, modifier, onOpen)

    public constructor(name: String, picture: @Composable () -> Unit, about: String = "", chosen: Boolean = false, line: String = "", badge: ImageVector? = null, modifier: Modifier = Modifier, onOpen: () -> Unit) :
        this(name, Diagram {}, about, chosen, line, picture, badge, modifier, onOpen)

    @Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
    public constructor(name: String, drawing: Diagram, about: String = "", chosen: Boolean = false, line: String = "", onOpen: () -> Unit) : this(name, drawing, about, chosen, line, null, null, Modifier, onOpen)

    @Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
    public constructor(name: String, picture: @Composable () -> Unit, about: String = "", chosen: Boolean = false, line: String = "", onOpen: () -> Unit) :
        this(name, Diagram {}, about, chosen, line, picture, null, Modifier, onOpen)

    @Deprecated("Kept for programs built against 1.0.8", level = DeprecationLevel.HIDDEN)
    public constructor(name: String, drawing: Diagram, about: String = "", chosen: Boolean = false, onOpen: () -> Unit) : this(name, drawing, about, chosen, "", null, null, Modifier, onOpen)
}

/** [presets] under a [name] of their own: samples, kinds of box. */
@Stable
public class PresetGroup(public val name: String, public val presets: List<Preset>)

/**
 * Where a program opens, and where something new begins inside one: at the left its [mark], its name, a [line] on what it is
 * for and up to three [actions], then what more it has there ([side]); at the right the [recent] documents under
 * [recentName], the [presets], and the program's own cards ([below]). Typing anywhere filters both, and
 * Enter opens the first. A preset that has settings opens them in a panel [beside] the tiles, which give way to it. Many groups of them stand side by
 * side under one [presetsName], each with a small name of its own; without it each has a large one. While something new is
 * being asked for, its [form] stands above the recent documents, as a [StartForm], and is scrolled to as it comes. Under 676
 * wide all of it is one column.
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
    form: (@Composable () -> Unit)? = null,
    /**
     * Where something from outside is carried over the window, as files, in its pixels, read as Compose state; null while
     * nothing is. Held near the page's upper or lower edge it scrolls the page, as a row dragged in a list does.
     */
    carried: () -> Offset? = { null },
) {
    var query by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    val page = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    // The form's and the panel's own: what is typed there names something new, and finds nothing.
    val asked = remember { booleanArrayOf(false, false) }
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
            if (event.type != KeyEventType.KeyDown || typing || asked[0] || asked[1] || typedIn(focus) || event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onKeyEvent false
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
        val beginnings = rememberScrollState()
        val works = rememberScrollState()
        // How far down the form begins, once it is placed.
        var formAt by remember { mutableStateOf(-1) }
        BesidePanel(beside?.let { panel -> { Box(Modifier.onFocusChanged { asked[1] = it.hasFocus }, propagateMinConstraints = true) { panel() } } }, {
            // Not over a card: only once the page is scrolled to its end, whose space is kept for it.
            if (foot.isNotEmpty() && !works.canScrollForward) Text(foot, Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 12.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant)
        }) {
            val single = maxWidth < ONE_COLUMN
            val density = LocalDensity.current
            LaunchedEffect(form != null, single) {
                if (form == null) formAt = -1 else works.animateScrollTo((snapshotFlow { formAt }.first { it >= 0 } - with(density) { 56.dp.roundToPx() }).coerceAtLeast(0))
            }
            val begin: @Composable ColumnScope.() -> Unit = {
                Image(mark, null, Modifier.offset((-4).dp).size(104.dp))
                if (wordmark != null) wordmark() else Text(name, Modifier.semantics { heading() }, Ditto.type.headline, Ditto.colors.onSurface)
                if (line.isNotEmpty()) NamingText(line, style = Ditto.type.page, color = Ditto.colors.onSurfaceVariant, lines = 4)
                Spacer(Modifier.height(18.dp))
                actions.take(3).forEachIndexed { at, action -> Begins(action, main = at == 0) }
                side?.invoke(this)
            }
            val work: @Composable ColumnScope.() -> Unit = {
                if (form != null) Box(Modifier.onFocusChanged { asked[0] = it.hasFocus }.onPlaced { formAt = it.positionInParent().y.roundToInt() }.padding(bottom = 32.dp)) { form() }
                Row(Modifier.fillMaxWidth().padding(bottom = 14.dp).heightIn(min = 32.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Text(recentName, Modifier.weight(1f).semantics { heading() }, Ditto.type.headline, Ditto.colors.onSurface)
                    if (search != null || query.isNotEmpty() || typing) {
                        SearchField(query, { query = it }, search ?: Ditto.words.search, (if (single) Modifier.weight(1f).widthIn(max = 240.dp) else Modifier.width(240.dp)).onFocusChanged { typing = it.hasFocus }, onEnter = { openFirst() })
                    }
                }
                val (pictured, plain) = documents.partition { it.picture != null }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { pictured.forEach { Document(it) } }
                if (pictured.isNotEmpty() && plain.isNotEmpty()) Spacer(Modifier.height(16.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { plain.forEach { PlainDocument(it) } }
                if (documents.isEmpty() && (query.isEmpty() || groups.isEmpty())) Text(if (query.isEmpty()) Ditto.words.nothingRecent else Ditto.words.nothingByThatName, color = Ditto.colors.onSurfaceVariant)
                if (presetsName.isEmpty()) groups.forEach { Presets(it) } else if (groups.isNotEmpty()) PresetsTogether(presetsName, groups)
                below?.invoke(this)
            }
            // One column of both, where there is no room for the works beside the rest.
            if (single) Scrolls(works, carried) {
                Column(Modifier.fillMaxSize().verticalScroll(works).padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 40.dp)) {
                    Column(Modifier.widthIn(max = 456.dp).fillMaxWidth().padding(bottom = 32.dp), Arrangement.spacedBy(4.dp), content = begin)
                    work()
                }
            } else Row(Modifier.fillMaxSize()) {
                Scrolls(beginnings, carried) {
                    Column(Modifier.fillMaxHeight().verticalScroll(beginnings).padding(start = 56.dp, end = 24.dp, top = 56.dp, bottom = 40.dp).width(276.dp), Arrangement.spacedBy(4.dp), content = begin)
                }
                Scrolls(works, carried, Modifier.weight(1f)) {
                    Column(Modifier.fillMaxSize().verticalScroll(works).padding(start = 24.dp, end = 40.dp, top = 56.dp, bottom = 40.dp), content = work)
                }
            }
        }
    }
}

/** A part of the page that [state] scrolls, also while something from outside is [carried] near its edges, or a row of a list in it. */
@Composable
private fun Scrolls(state: ScrollState, carried: () -> Offset?, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) =
    CompositionLocalProvider(LocalScroll provides state) { ScrollHints(state, modifier.scrollsNearEdges(state, carried), content = content) }

/** A [page] with its [foot], as wide as the [panel] at the right leaves them; with too little left for a page, the panel lies over them. */
@Composable
private fun BesidePanel(panel: (@Composable () -> Unit)?, foot: @Composable BoxScope.() -> Unit, page: @Composable BoxWithConstraintsScope.() -> Unit) = Layout({
    Box {
        BoxWithConstraints(Modifier.fillMaxSize(), content = page)
        foot()
    }
    if (panel != null) Box(Modifier.padding(16.dp)) { panel() }
}, Modifier.fillMaxSize()) { measurables, constraints ->
    val held = measurables.getOrNull(1)?.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val left = constraints.maxWidth - (held?.width ?: 0)
    val wide = if (left < LEAST_BESIDE.roundToPx()) constraints.maxWidth else left
    val under = measurables.first().measure(Constraints.fixed(wide, constraints.maxHeight))
    layout(constraints.maxWidth, constraints.maxHeight) {
        under.place(0, 0)
        held?.place(constraints.maxWidth - held.width, 0)
    }
}

/** One recent document wide, between the page's edges. */
private val LEAST_BESIDE = 280.dp

/** Less than this and a recent document no longer fits beside what the page begins with. */
private val ONE_COLUMN = 676.dp

@Deprecated("Kept for programs built against 1.0.8", level = DeprecationLevel.HIDDEN)
@Composable
public fun StartPage(
    name: String, line: String, mark: Painter, actions: List<StartAction>, recent: List<RecentDocument>, presets: List<PresetGroup>, modifier: Modifier = Modifier, wordmark: (@Composable () -> Unit)? = null,
    foot: String = "", recentName: String = Ditto.words.recent, search: String? = Ditto.words.search, side: (@Composable ColumnScope.() -> Unit)? = null, below: (@Composable ColumnScope.() -> Unit)? = null,
    beside: (@Composable () -> Unit)? = null,
): Unit = StartPage(name, line, mark, actions, recent, presets, modifier, wordmark, foot, recentName, search, side, below, beside, "")

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun StartPage(
    name: String, line: String, mark: Painter, actions: List<StartAction>, recent: List<RecentDocument>, presets: List<PresetGroup>, modifier: Modifier = Modifier, wordmark: (@Composable () -> Unit)? = null,
    foot: String = "", recentName: String = Ditto.words.recent, search: String? = Ditto.words.search, side: (@Composable ColumnScope.() -> Unit)? = null, below: (@Composable ColumnScope.() -> Unit)? = null,
    beside: (@Composable () -> Unit)? = null, presetsName: String = "",
): Unit = StartPage(name, line, mark, actions, recent, presets, modifier, wordmark, foot, recentName, search, side, below, beside, presetsName, null)

@Deprecated("Kept for programs built against 1.0.23", level = DeprecationLevel.HIDDEN)
@Composable
public fun StartPage(
    name: String, line: String, mark: Painter, actions: List<StartAction>, recent: List<RecentDocument>, presets: List<PresetGroup>, modifier: Modifier = Modifier, wordmark: (@Composable () -> Unit)? = null,
    foot: String = "", recentName: String = Ditto.words.recent, search: String? = Ditto.words.search, side: (@Composable ColumnScope.() -> Unit)? = null, below: (@Composable ColumnScope.() -> Unit)? = null,
    beside: (@Composable () -> Unit)? = null, presetsName: String = "", form: (@Composable () -> Unit)? = null,
): Unit = StartPage(name, line, mark, actions, recent, presets, modifier, wordmark, foot, recentName, search, side, below, beside, presetsName, form, { null })

/**
 * What a [StartPage] asks before it makes something new: its [name], the [rows], each a [PropertyRow], and at the right
 * Cancel and what makes it, [go]. Enter does that too, once a field has kept its value with the first, and Escape
 * cancels; neither makes anything while it is not [ready], and [why] says in its tooltip what is missing.
 */
@Composable
public fun StartForm(name: String, go: String, onGo: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier, ready: Boolean = true, why: String = "", rows: @Composable ColumnScope.() -> Unit) {
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { keys.requestFocus() }
    Column(
        modifier.widthIn(max = 456.dp).onKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
            when (it.key) {
                Key.Enter, Key.NumPadEnter -> if (ready) onGo()
                Key.Escape -> onCancel()
                else -> return@onKeyEvent false
            }
            true
            // A field that lets go of the keyboard leaves it to the form.
        }.focusProperties { onExit = { if (requestedFocusDirection == FocusDirection.Exit) keys.requestFocus() } }.focusGroup().focusRequester(keys).focusTarget(),
    ) {
        Text(name, Modifier.padding(bottom = 14.dp).heightIn(min = 32.dp).wrapContentHeight().semantics { heading() }, Ditto.type.headline, Ditto.colors.onSurface)
        CompositionLocalProvider(LocalLabelColumn provides remember { LabelColumn(96.dp) }) { Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = rows) }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), Arrangement.spacedBy(8.dp, Alignment.End)) {
            Button(Ditto.words.cancel, onCancel)
            Button(go, onGo, kind = ButtonKind.Main, enabled = ready, tip = if (ready) "" else why)
        }
    }
}

@Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
@Composable
public fun StartForm(name: String, go: String, onGo: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier, ready: Boolean = true, rows: @Composable ColumnScope.() -> Unit): Unit =
    StartForm(name, go, onGo, onCancel, modifier, ready, "", rows)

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
        for (it in group.presets) {
            Tile(it.name, it.onOpen, it.modifier, it.chosen, it.about, it.line, it.badge) { if (it.picture != null) Filling(it.picture) else it.drawing.Drawn() }
        }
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
            if (action.about.isNotEmpty()) NamingText(action.about, style = Ditto.type.caption, color = ink.copy(alpha = 0.8f), lines = Int.MAX_VALUE)
        }
        if (!Ditto.touch) Keycaps(action.keys, Modifier, refused = false, ink = ink)
    }
}

private fun entriesOf(document: RecentDocument, words: DittoWords): List<MenuEntry> = buildList {
    if (document.missing) add(MenuItem(words.findIt, onClick = document.onFind))
    addAll(document.menu())
    if (document.onRemove != null) add(MenuItem(words.remove, onClick = document.onRemove))
}

/** What one that is not where it was has instead of opening. */
@Composable
private fun WaysBack(document: RecentDocument) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(Ditto.words.findIt, document.onFind)
    if (document.onRemove != null) Button(Ditto.words.remove, document.onRemove, kind = ButtonKind.Text)
}

/** Its name, and [line] under it: where one that is missing was. */
@Composable
private fun Named(document: RecentDocument, line: String, modifier: Modifier = Modifier) = Column(modifier, Arrangement.spacedBy(2.dp)) {
    val missing = document.missing
    Text(document.name, style = Ditto.type.body.copy(fontWeight = FontWeight.SemiBold), color = if (missing) Ditto.colors.onSurfaceVariant else Ditto.colors.onSurface)
    val under = if (missing) Ditto.words.missing(document.path) else line
    if (under.isNotEmpty()) Text(under, style = Ditto.type.caption, color = if (missing) Ditto.colors.error else Ditto.colors.onSurfaceVariant)
}

/** The card one stands on, which presses where there is something to open. */
@Composable
private fun Modifier.opens(document: RecentDocument): Modifier = RoundedCornerShape(12.dp).let { shape ->
    if (document.missing) clip(shape).background(Ditto.colors.card) else pressable(shape, ground = Ditto.colors.card, onClick = document.onOpen)
}

/** Two to a row where four pictures would stand. */
@Composable
private fun PlainDocument(document: RecentDocument) {
    val words = Ditto.words
    ContextMenu({ entriesOf(document, words) }) {
        Row(Modifier.width(484.dp).heightIn(min = 52.dp).opens(document).padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Icon(document.icon, null, tint = if (document.missing) Ditto.colors.onSurfaceVariant else Ditto.colors.primary)
            Named(document, document.path, Modifier.weight(1f))
            if (document.missing) WaysBack(document)
        }
    }
}

@Composable
private fun Document(document: RecentDocument) {
    val words = Ditto.words
    Tooltip(document.path) {
        ContextMenu({ entriesOf(document, words) }) {
            Column(Modifier.width(232.dp).opens(document)) {
                Box(Modifier.fillMaxWidth().height(130.dp).background(Ditto.colors.surfaceContainer), Alignment.Center) { if (document.missing) WaysBack(document) else document.picture?.invoke() }
                Named(document, document.line, Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }
    }
}
