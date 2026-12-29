package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One thing picked by how it looks. [picture] fills the place it is given, and [about] is its tooltip. */
public class Pick<T>(public val value: T, public val name: String, public val about: String, public val picture: @Composable () -> Unit) {
    public constructor(value: T, name: String, picture: @Composable () -> Unit) : this(value, name, "", picture)
}

/** Things to pick that belong together, under their [name]. */
@Stable
public class PickGroup<T>(public val name: String, public val picks: List<Pick<T>>)

/**
 * A choice whose entries are pictures: an alpha, a stamp, a brush shape, a pattern. Never for a plain list of names. It
 * opens a search over a [PickerGrid], with [onLoadFile] as its last row: what is loaded joins [all] and is chosen.
 * [search] says what is searched: “Search alphas and stamps”.
 */
@Composable
public fun <T> PickField(
    all: List<Pick<T>>,
    chosen: T?,
    onPick: (T) -> Unit,
    name: String,
    search: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    error: String? = null,
    placeholder: String = "",
    onLoadFile: (() -> Unit)? = null,
) {
    val now = all.firstOrNull { it.value == chosen }
    RowChoice(all.map { it.name to it.value }, now?.name, enabled, onPick)
    PressedField(
        name, now?.name.orEmpty(), modifier, enabled, error, placeholder = placeholder,
        picture = now?.let { { Box(Modifier.size(Ditto.sizes.smallIcon).clip(RoundedCornerShape(3.dp)).background(PICTURE_GROUND), propagateMinConstraints = true) { it.picture() } } },
    ) { _, close ->
        FloatingContent {
            Column(Modifier.floating(Floating.Menu).width(288.dp).padding(4.dp)) {
                PickerGrid(all, chosen, onPick, search, Modifier.padding(4.dp), onDone = close, onEscape = { true.also { close() } })
                if (onLoadFile != null) {
                    Spacer(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp).height(1.dp).background(Ditto.colors.outlineVariant))
                    Row(
                        Modifier.fillMaxWidth().height(Ditto.sizes.menuRow).pressable(RoundedCornerShape(12.dp)) {
                            close()
                            onLoadFile()
                        }.padding(horizontal = 12.dp),
                        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                    ) {
                        Icon(DittoIcons.FolderOpen, null, size = Ditto.sizes.smallIcon, tint = Ditto.colors.onSurfaceVariant)
                        Text(Ditto.words.loadFromFile)
                    }
                }
            }
        }
    }
}

/**
 * Things to pick by their pictures, under a search that has the keyboard: letters narrow them, the arrows go about the
 * grid, and Enter takes the one lit. Only the one chosen has a line round it. [onDone] is called once one is taken with
 * Enter or a press, as a popup closes then; a library that stays open leaves it out.
 */
@Composable
public fun <T> PickerGrid(
    all: List<Pick<T>>,
    chosen: T?,
    onPick: (T) -> Unit,
    search: String,
    modifier: Modifier = Modifier,
    columns: Int = 4,
    /** Most of the grid that shows before it scrolls. */
    height: Dp = 356.dp,
    focused: Boolean = true,
    onDone: () -> Unit = {},
    /** Escape once the search is empty, in place of leaving the search: false where it is still to be heard outside, as by the popup it is in. */
    onEscape: (() -> Boolean)? = null,
) {
    var query by remember { mutableStateOf("") }
    fun matching(): List<Pick<T>> =
        if (query.isBlank()) all else all.mapNotNull { pick -> pick.score(query)?.let { pick to it } }.sortedByDescending { it.second }.map { it.first }
    val asked = query
    val shown = remember(all, asked) { matching() }
    // The one the arrows have come to; none until they are used, or letters have narrowed the grid.
    var lit by remember(query) { mutableIntStateOf(if (query.isBlank()) -1 else 0) }
    val grid = rememberLazyGridState()
    LaunchedEffect(Unit) { shown.indexOfFirst { it.value == chosen }.takeIf { it >= columns * 3 }?.let { grid.scrollToItem(it) } }
    LaunchedEffect(lit) {
        val seen = grid.layoutInfo.visibleItemsInfo
        val whole = seen.firstOrNull { it.index == lit }?.let { it.offset.y >= 0 && it.offset.y + it.size.height <= grid.layoutInfo.viewportSize.height } == true
        if (lit >= 0 && !whole) grid.animateScrollToItem(lit)
    }
    fun take(pick: Pick<T>) {
        onPick(pick.value)
        onDone()
    }
    fun keyed(event: KeyEvent): Boolean {
        val at = if (lit >= 0) lit else shown.indexOfFirst { it.value == chosen }
        val to = when (event.key) {
            Key.DirectionDown -> if (at < 0) 0 else at + columns
            Key.DirectionUp -> at - columns
            // In the words typed the arrows across move the caret, until the arrows down have gone into the grid.
            Key.DirectionLeft -> if (query.isEmpty() || lit > 0) at - 1 else return false
            Key.DirectionRight -> if (query.isEmpty() || lit > 0) at + 1 else return false
            Key.Enter, Key.NumPadEnter -> at
            else -> return false
        }
        if (event.type != KeyEventType.KeyDown) return true
        val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
        // Enter may come before what was typed is drawn: it takes what the words find now, not what the last frame showed.
        if (enter && query != asked) matching().firstOrNull()?.let { take(it) } else if (enter) shown.getOrNull(to)?.let { take(it) } else if (to in shown.indices) lit = to
        return true
    }
    Column(modifier) {
        SearchField(query, { query = it }, search, Modifier.fillMaxWidth(), onKey = { keyed(it) }, focused = focused, onEscape = onEscape)
        if (shown.isEmpty()) Text(if (all.isEmpty()) Ditto.words.noOptions else Ditto.words.nothingByThatName, Modifier.padding(8.dp), color = Ditto.colors.onSurfaceVariant)
        ScrollHints(grid, Modifier.padding(top = 6.dp)) {
            LazyVerticalGrid(GridCells.Fixed(columns), Modifier.fillMaxWidth().heightIn(max = height), grid, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                itemsIndexed(shown) { index, pick -> PickCard(pick.name, pick.value == chosen, index == lit, { take(pick) }) { pick.picture() } }
            }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.11", level = DeprecationLevel.HIDDEN)
@Composable
public fun <T> PickerGrid(
    all: List<Pick<T>>, chosen: T?, onPick: (T) -> Unit, search: String, modifier: Modifier = Modifier, columns: Int = 4, height: Dp = 356.dp, focused: Boolean = true, onDone: () -> Unit = {},
): Unit = PickerGrid(all, chosen, onPick, search, modifier, columns, height, focused, onDone, null)

/**
 * What a panel offers to put into the work, as the elements of an interface: [groups] under a search, [columns] tiles to a
 * row, filling the panel. Letters narrow them to those whose name answers, best first, and after them those whose
 * [Pick.about] has the words. From the search the arrows go about the tiles, and Enter picks the one lit, which is the
 * first as soon as something is typed. A press picks one too, and one can be dragged to where it goes: what is then carried
 * is what [carried] says, for a list with [Takes] or a view that [takesCarried].
 */
@Composable
public fun <T> PickerGrid(
    groups: List<PickGroup<T>>,
    onPick: (T) -> Unit,
    search: String,
    modifier: Modifier = Modifier,
    focused: Boolean = false,
    carried: ((T) -> Any)? = null,
    columns: Int = 2,
    /** Given, it is as high as its tiles, and scrolls past this: for a popup, 10 in from whose sides all of it then stands. */
    height: Dp? = null,
    /** What is drawn at the pointer while one is carried, on a ground of its own, as a [CarriedLabel]; it may change meanwhile. Without, the tile's picture. */
    face: (@Composable (T) -> Unit)? = null,
    /**
     * Escape once the search is empty, in place of leaving the search: false where it is still to be heard outside. With a
     * [height] it is, so that the popup it is in closes.
     */
    onEscape: (() -> Boolean)? = if (height != null) ({ false }) else null,
) {
    var query by remember { mutableStateOf("") }
    fun found(): List<PickGroup<T>> = if (query.isBlank()) groups else groups.mapNotNull { group ->
        val picks = group.picks.mapNotNull { pick -> pick.score(query)?.let { pick to it } }.sortedByDescending { it.second }
        picks.firstOrNull()?.let { best -> PickGroup(group.name, picks.map { it.first }) to best.second }
    }.sortedByDescending { it.second }.map { it.first }
    val asked = query
    val shown = remember(groups, asked) { found() }
    val tiles = remember(shown, columns) { Tiles(shown, columns) }
    // The one the arrows have come to; none until they are used, or letters have narrowed the grid.
    var lit by remember(query) { mutableIntStateOf(if (query.isBlank()) -1 else 0) }
    // Whether the arrows across go about the tiles, and no longer move the caret in the words typed.
    var walks by remember(query) { mutableStateOf(query.isBlank()) }
    var typing by remember { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    LaunchedEffect(asked, lit) {
        if (lit !in tiles.picks.indices) return@LaunchedEffect
        val top = tiles.topOf(lit)
        val seen = grid.layoutInfo.visibleItemsInfo
        val above = seen.any { it.index == top && it.offset.y >= 0 }
        val below = seen.any { it.index == tiles.places[lit] && it.offset.y + it.size.height <= grid.layoutInfo.viewportEndOffset }
        if (!above || !below) grid.animateScrollToItem(top)
    }
    fun keyed(event: KeyEvent): Boolean {
        val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
        val to = when (event.key) {
            Key.DirectionDown -> tiles.under(lit, 1)
            Key.DirectionUp -> tiles.under(lit, -1)
            Key.DirectionLeft -> if (walks) lit - 1 else return false
            Key.DirectionRight -> if (walks) lit + 1 else return false
            else -> if (enter) lit else return false
        }
        if (event.type != KeyEventType.KeyDown) return true
        // Enter may come before what was typed is drawn: it takes what the words find now, not what the last frame showed.
        val pick = if (query != asked) found().firstOrNull()?.picks?.firstOrNull() else tiles.picks.getOrNull(lit)
        if (enter) pick?.let { onPick(it.value) }
        else if (to in tiles.picks.indices) {
            walks = true
            lit = to
        }
        return true
    }
    val popup = height != null
    Column(modifier) {
        SearchField(
            query, { query = it }, search, Modifier.fillMaxWidth().padding(horizontal = if (popup) 10.dp else 8.dp).padding(bottom = if (popup) 8.dp else 6.dp).onFocusChanged { typing = it.hasFocus },
            onKey = { keyed(it) }, focused = focused, onEscape = onEscape,
        )
        if (shown.isEmpty()) Text(if (groups.isEmpty()) Ditto.words.noOptions else Ditto.words.nothingByThatName, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = Ditto.colors.onSurfaceVariant)
        ScrollHints(grid, if (popup) Modifier else Modifier.weight(1f)) {
            LazyVerticalGrid(
                GridCells.Fixed(columns), (if (height != null) Modifier.fillMaxWidth().heightIn(max = height) else Modifier.fillMaxSize()), grid,
                PaddingValues(start = 10.dp, end = 10.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                var before = 0
                for (group in shown) {
                    val first = before
                    before += group.picks.size
                    if (group.name.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Text(group.name, Modifier.padding(horizontal = if (popup) 0.dp else 2.dp).semantics { heading() }, Ditto.type.caption, Ditto.colors.onSurfaceVariant) }
                    itemsIndexed(group.picks) { at, pick ->
                        val tile = @Composable { PickTile(pick, typing && first + at == lit) { onPick(pick.value) } }
                        Tooltip(pick.about) {
                            if (carried == null) tile()
                            else Carriable(
                                carried(pick.value), Modifier, bare = face != null,
                                face = { if (face != null) face(pick.value) else Box(Modifier.size(111.dp, 56.dp), Alignment.Center) { pick.picture() } }, content = tile,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.11", level = DeprecationLevel.HIDDEN)
@Composable
public fun <T> PickerGrid(
    groups: List<PickGroup<T>>, onPick: (T) -> Unit, search: String, modifier: Modifier = Modifier, focused: Boolean = false, carried: ((T) -> Any)? = null, columns: Int = 2, height: Dp? = null,
    face: (@Composable (T) -> Unit)? = null,
): Unit = PickerGrid(groups, onPick, search, modifier, focused, carried, columns, height, face, if (height != null) ({ false }) else null)

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun <T> PickerGrid(groups: List<PickGroup<T>>, onPick: (T) -> Unit, search: String, modifier: Modifier = Modifier, focused: Boolean = false, carried: ((T) -> Any)? = null): Unit =
    PickerGrid(groups, onPick, search, modifier, focused, carried, columns = 2)

/** The tiles of [groups] in rows of [columns], where each group begins a row of its own under its name. */
private class Tiles<T>(groups: List<PickGroup<T>>, columns: Int) {
    val picks = groups.flatMap { it.picks }

    /** Where each stands in the grid, whose items the names are too. */
    val places = IntArray(picks.size)
    private val rows = mutableListOf<IntRange>()

    /** The rows that have a group's name over them. */
    private val named = mutableSetOf<Int>()

    init {
        var tile = 0
        var place = 0
        for (group in groups) {
            if (group.name.isNotEmpty()) {
                place++
                if (group.picks.isNotEmpty()) named += rows.size
            }
            for (row in group.picks.chunked(columns)) {
                rows += tile until tile + row.size
                repeat(row.size) { places[tile++] = place++ }
            }
        }
    }

    /** The tile [by] rows on from [tile], in its column or the last there is; the first where none is lit, and itself where no row follows. */
    fun under(tile: Int, by: Int): Int {
        val row = rows.indexOfFirst { tile in it }
        if (row < 0) return if (by > 0) 0 else tile
        val next = rows.getOrNull(row + by) ?: return tile
        return (next.first + tile - rows[row].first).coerceAtMost(next.last)
    }

    /** What the grid scrolls to for [tile] to be seen: its row, with the name over it. */
    fun topOf(tile: Int): Int {
        val row = rows.indexOfFirst { tile in it }
        return places[rows[row].first] - if (row in named) 1 else 0
    }
}

/** How well it answers [query]: by its name as [matchScore] says, and below all those where what is said about it has every word of it. */
internal fun Pick<*>.score(query: String): Int? = matchScore(name, query) ?: ABOUT.takeIf {
    val words = "$name $about"
    query.split(' ').filter { it.isNotEmpty() }.all { asked -> generateSequence(words.indexOf(asked, ignoreCase = true)) { words.indexOf(asked, it + 1, ignoreCase = true) }.takeWhile { it >= 0 }.any { it == 0 || !words[it - 1].isLetterOrDigit() } }
}

/** Below what any name comes to. */
private const val ABOUT = Int.MIN_VALUE

@Composable
private fun PickTile(pick: Pick<*>, lit: Boolean, onPress: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val ground = Ditto.colors.secondaryContainer
    // Round the tile, in half the room between two.
    val behind = if (!lit) Modifier else Modifier.drawBehind {
        val out = 4.dp.toPx()
        drawRoundRect(ground, Offset(-out, -out), Size(size.width + out * 2, size.height + out * 2), CornerRadius(12.dp.toPx()))
    }
    Column(Modifier.fillMaxWidth().semantics { selected = lit }.then(behind).pressable(shape, onClick = onPress), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(56.dp).clip(shape).background(Ditto.colors.surfaceLowest), Alignment.Center) { pick.picture() }
        Text(pick.name, style = Ditto.type.caption, color = if (lit) Ditto.colors.onSecondaryContainer else Ditto.colors.onSurface)
    }
}

/** What the pictures lie on, in every scheme: alphas and stamps are light on black. */
private val PICTURE_GROUND = Color(0xFF07070B)

@Composable
private fun PickCard(name: String, chosen: Boolean, lit: Boolean, onPress: () -> Unit, picture: @Composable () -> Unit) {
    val colors = Ditto.colors
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier.fillMaxWidth().then(if (chosen) Modifier.insideLine(2.dp, colors.primary, shape) else Modifier)
            .choosable(shape, chosen, ground = if (chosen) colors.primaryContainer else if (lit) colors.stateHover else Color.Transparent, onClick = onPress)
            .padding(6.dp),
        Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(PICTURE_GROUND), propagateMinConstraints = true) { picture() }
        Text(name, style = Ditto.type.caption.copy(fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal), color = if (chosen) colors.onPrimaryContainer else colors.onSurface)
    }
}
