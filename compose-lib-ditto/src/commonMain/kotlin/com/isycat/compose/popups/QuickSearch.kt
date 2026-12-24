package com.isycat.compose.popups

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.isycat.compose.actions.Keycap
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.fields.found
import com.isycat.compose.fields.matchScore
import com.isycat.compose.lists.ScrollHints
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.floating

/** One thing [QuickSearch] finds and [run]s: a command, whose name starts with its verb, or a thing, file or setting. */
public class SearchItem(
    public val name: String,
    /** What it is or where it lives: “Preferences”, “Environment”, a command's menu. */
    public val kind: String = "",
    public val icon: ImageVector? = null,
    public val keys: String = "",
    /** Other words it is found by, as other programs call it. */
    public val others: List<String> = emptyList(),
    /** What keeps count of its use; its name, unless two share one. */
    public val key: String = name,
    public val run: () -> Unit,
)

/** How often, and how lately, each thing was run from [QuickSearch], for it to say those first. A program keeps [saved]. */
@Stable
public class SearchUse(saved: String? = null) {
    private var used: List<Pair<String, Int>> by mutableStateOf(
        saved.orEmpty().lines().mapNotNull { line -> line.substringBefore('|').toIntOrNull()?.let { line.substringAfter('|') to it } },
    )

    public val saved: String get() = used.joinToString("\n") { (key, times) -> "$times|$key" }

    /** [key] was run just now. */
    public fun note(key: String) {
        val times = used.firstOrNull { it.first == key }?.second ?: 0
        used = (listOf(key to times + 1) + used.filter { it.first != key }).take(200)
    }

    internal fun times(key: String) = used.firstOrNull { it.first == key }?.second ?: 0
    internal fun age(key: String) = used.indexOfFirst { it.first == key }.let { if (it < 0) Int.MAX_VALUE else it }
}

/** The [items] that [query] finds, best first, then those used more, then those used later; all in their own order where nothing is typed. */
internal fun ranked(items: List<SearchItem>, query: String, use: SearchUse?): List<SearchItem> {
    if (query.isBlank()) return items
    // Found by another word it stands below what has the word in its name.
    fun score(item: SearchItem) = listOfNotNull(matchScore(item.name, query), item.others.filter { query.trim().lowercase() in it.lowercase() }.mapNotNull { matchScore(it, query) }.maxOrNull()?.minus(200)).maxOrNull()
    return items.mapNotNull { item -> score(item)?.let { item to it } }
        .sortedWith(compareByDescending<Pair<SearchItem, Int>> { it.second }.thenByDescending { use?.times(it.first.key) ?: 0 }.thenBy { use?.age(it.first.key) ?: 0 })
        .map { it.first }
}

/**
 * The one box that finds and runs anything the program can do now: give it only what can run. While nothing is typed,
 * the [quick] ones stand first and run by their number, 1 to 9 and then 0. Escape clears it, then closes. [shades]
 * darkens the window behind it, as over text, and never over a view.
 */
@Composable
public fun QuickSearch(
    items: List<SearchItem>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    quick: List<SearchItem> = emptyList(),
    use: SearchUse? = null,
    placeholder: String = Ditto.words.searchEverything,
    shades: Boolean = false,
) {
    Box(
        modifier.fillMaxSize().background(if (shades) Ditto.colors.scrim.copy(alpha = Ditto.colors.scrim.alpha / 2) else Color.Transparent).pointerInput(Unit) { detectTapGestures { onClose() } }
            .padding(start = 16.dp, end = 16.dp, top = if (Ditto.touch) 16.dp else 80.dp, bottom = 16.dp),
        Alignment.TopCenter,
    ) { QuickSearchBox(items, onClose, Modifier.pointerInput(Unit) { detectTapGestures {} }, quick, use, placeholder) }
}

@Composable
internal fun QuickSearchBox(items: List<SearchItem>, onClose: () -> Unit, modifier: Modifier, quick: List<SearchItem>, use: SearchUse?, placeholder: String) {
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableIntStateOf(0) }
    val found = remember(items, quick, query) { if (query.isBlank()) quick + items.filter { it !in quick } else ranked((quick + items).distinct(), query, use) }
    val list = rememberLazyListState()
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { keys.requestFocus() }
    LaunchedEffect(chosen, found) {
        val seen = list.layoutInfo.visibleItemsInfo
        if (seen.isNotEmpty() && seen.none { it.index == chosen && it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }) list.scrollToItem((if (chosen < seen.first().index) chosen else chosen - seen.size + 2).coerceAtLeast(0))
    }
    fun run(item: SearchItem) {
        use?.note(item.key)
        onClose()
        item.run()
    }
    fun move(by: Int) {
        if (found.isNotEmpty()) chosen = (chosen + by).mod(found.size)
    }
    Box(
        modifier.widthIn(max = 600.dp).fillMaxWidth().floating(Floating.Dialog).onPreviewKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (it.key) {
                Key.DirectionDown -> move(1)
                Key.DirectionUp -> move(-1)
                Key.PageDown -> chosen = (chosen + ROWS).coerceAtMost(found.lastIndex).coerceAtLeast(0)
                Key.PageUp -> chosen = (chosen - ROWS).coerceAtLeast(0)
                Key.Enter, Key.NumPadEnter -> found.getOrNull(chosen)?.let(::run)
                Key.Escape -> if (query.isEmpty()) onClose() else query = "".also { chosen = 0 }
                else -> {
                    val number = DIGITS.indexOfFirst { digit -> it.key in digit }
                    val item = if (query.isEmpty() && number >= 0) quick.getOrNull(number) else null
                    if (item == null) return@onPreviewKeyEvent false
                    run(item)
                }
            }
            true
        },
    ) {
        FloatingContent {
            Column {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Icon(DittoIcons.Search, null, size = 20.dp)
                    Box(Modifier.weight(1f)) {
                        val style = Ditto.type.body.copy(fontSize = 16.sp, lineHeight = 24.sp)
                        if (query.isEmpty()) Text(placeholder, style = style, color = Ditto.colors.onSurfaceVariant)
                        BasicTextField(
                            query,
                            {
                                query = it
                                chosen = 0
                            },
                            Modifier.fillMaxWidth().focusRequester(keys).semantics { contentDescription = placeholder }, textStyle = style.copy(color = Ditto.colors.onSurface), singleLine = true,
                            cursorBrush = SolidColor(Ditto.colors.primary),
                        )
                    }
                }
                if (found.isEmpty()) Text(Ditto.words.nothingByThatName + ".", Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp), color = Ditto.colors.onSurfaceVariant)
                else ScrollHints(list, Modifier.weight(1f, fill = false)) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = ROW * ROWS).padding(horizontal = 8.dp), list) {
                        itemsIndexed(found) { at, item ->
                            val numbered = query.isBlank() && at < quick.size
                            Column {
                                SearchRow(item, query, at == chosen, if (!numbered || at > 9) null else (at + 1) % 10, { chosen = at }) { run(item) }
                                if (numbered && at == quick.lastIndex && at < found.lastIndex) Spacer(Modifier.padding(horizontal = 12.dp, vertical = 3.dp).fillMaxWidth().height(1.dp).background(Ditto.colors.outlineVariant))
                            }
                        }
                    }
                }
                if (!Ditto.touch) Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Keycap("↑")
                    Keycap("↓")
                    Text(Ditto.words.chooses, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
                    Keycap("Enter")
                    Text(Ditto.words.runs, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Keycap("Esc")
                    Text(Ditto.words.closes, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SearchRow(item: SearchItem, query: String, lit: Boolean, number: Int?, onPoint: () -> Unit, onClick: () -> Unit) {
    val ink = if (lit) Ditto.colors.onPrimaryContainer else Ditto.colors.onSurface
    val quiet = if (lit) ink else Ditto.colors.onSurfaceVariant
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().height(ROW).pointerInput(Unit) { awaitPointerEventScope { while (true) if (awaitPointerEvent().type == PointerEventType.Move) onPoint() } }
            .pressable(shape, ground = if (lit) Ditto.colors.primaryContainer else Color.Transparent, onClick = onClick).padding(horizontal = 12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        if (number != null) Keycap(number.toString())
        if (item.icon != null) Icon(item.icon, null, size = Ditto.sizes.smallIcon, tint = quiet)
        Text(found(item.name, query), Modifier.weight(1f), color = ink)
        if (item.kind.isNotEmpty()) Text(item.kind, style = Ditto.type.caption, color = quiet)
        if (item.keys.isNotEmpty()) Text(item.keys, style = Ditto.type.caption, color = quiet)
    }
}

private val ROW = 36.dp
private const val ROWS = 14

/** The keys that run the first quick item, the second, and so on to the tenth. */
private val DIGITS = listOf(
    listOf(Key.One, Key.NumPad1), listOf(Key.Two, Key.NumPad2), listOf(Key.Three, Key.NumPad3), listOf(Key.Four, Key.NumPad4), listOf(Key.Five, Key.NumPad5),
    listOf(Key.Six, Key.NumPad6), listOf(Key.Seven, Key.NumPad7), listOf(Key.Eight, Key.NumPad8), listOf(Key.Nine, Key.NumPad9), listOf(Key.Zero, Key.NumPad0),
)
