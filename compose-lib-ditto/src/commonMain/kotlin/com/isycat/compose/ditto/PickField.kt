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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One thing picked by how it looks. [picture] fills the place it is given, and [about] is its tooltip. */
public class Pick<T>(public val value: T, public val name: String, public val about: String, public val picture: @Composable () -> Unit) {
    public constructor(value: T, name: String, picture: @Composable () -> Unit) : this(value, name, "", picture)
}

/** Things to pick that belong together, under their [name]. */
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
    PressedField(
        name, now?.name.orEmpty(), modifier, enabled, error, placeholder = placeholder,
        picture = now?.let { { Box(Modifier.size(Ditto.sizes.smallIcon).clip(RoundedCornerShape(3.dp)).background(PICTURE_GROUND), propagateMinConstraints = true) { it.picture() } } },
    ) { _, close ->
        FloatingContent {
            Column(Modifier.floating(Floating.Menu).width(288.dp).padding(4.dp)) {
                PickerGrid(all, chosen, onPick, search, Modifier.padding(4.dp), onDone = close)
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
) {
    var query by remember { mutableStateOf("") }
    fun matching(): List<Pick<T>> =
        if (query.isBlank()) all else all.mapNotNull { pick -> matchScore(pick.name, query)?.let { pick to it } }.sortedByDescending { it.second }.map { it.first }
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
        if (enter && query != asked) matching().firstOrNull()?.let(::take) else if (enter) shown.getOrNull(to)?.let(::take) else if (to in shown.indices) lit = to
        return true
    }
    Column(modifier) {
        SearchField(query, { query = it }, search, Modifier.fillMaxWidth(), onKey = ::keyed, focused = focused)
        if (shown.isEmpty()) Text(Ditto.words.nothingByThatName, Modifier.padding(8.dp), color = Ditto.colors.onSurfaceVariant)
        ScrollHints(grid, Modifier.padding(top = 6.dp)) {
            LazyVerticalGrid(GridCells.Fixed(columns), Modifier.fillMaxWidth().heightIn(max = height).middleScroll(grid), grid, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                itemsIndexed(shown) { index, pick -> PickCard(pick.name, pick.value == chosen, index == lit, { take(pick) }) { pick.picture() } }
            }
        }
    }
}

/**
 * What a panel offers to put into the work, as the elements of an interface: [groups] under a search, two tiles to a row,
 * filling the panel. A press picks one, Enter the first that was found, and one can be dragged to where it goes: what is
 * then carried is what [carried] says, for a list with [Takes] or a view that [takesCarried].
 */
@Composable
public fun <T> PickerGrid(groups: List<PickGroup<T>>, onPick: (T) -> Unit, search: String, modifier: Modifier = Modifier, focused: Boolean = false, carried: ((T) -> Any)? = null) {
    var query by remember { mutableStateOf("") }
    fun found() = if (query.isBlank()) groups else groups.map { group -> PickGroup(group.name, group.picks.filter { matchScore(it.name, query) != null }) }.filter { it.picks.isNotEmpty() }
    val shown = found()
    val grid = rememberLazyGridState()
    Column(modifier) {
        SearchField(query, { query = it }, search, Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 6.dp), onEnter = { found().firstOrNull()?.picks?.firstOrNull()?.let { onPick(it.value) } }, focused = focused)
        if (shown.isEmpty()) Text(Ditto.words.nothingByThatName, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = Ditto.colors.onSurfaceVariant)
        ScrollHints(grid, Modifier.weight(1f)) {
            LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize().middleScroll(grid), grid, PaddingValues(start = 10.dp, end = 10.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (group in shown) {
                    if (group.name.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Text(group.name, Modifier.padding(horizontal = 2.dp).semantics { heading() }, Ditto.type.caption, Ditto.colors.onSurfaceVariant) }
                    items(group.picks) { pick ->
                        Tooltip(pick.about) {
                            if (carried == null) PickTile(pick) { onPick(pick.value) }
                            else Carriable(carried(pick.value), face = { Box(Modifier.size(111.dp, 56.dp), Alignment.Center) { pick.picture() } }) { PickTile(pick) { onPick(pick.value) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickTile(pick: Pick<*>, onPress: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Column(Modifier.fillMaxWidth().pressable(shape, onClick = onPress), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(56.dp).clip(shape).background(Ditto.colors.surfaceLowest), Alignment.Center) { pick.picture() }
        Text(pick.name, style = Ditto.type.caption, color = Ditto.colors.onSurface)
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
