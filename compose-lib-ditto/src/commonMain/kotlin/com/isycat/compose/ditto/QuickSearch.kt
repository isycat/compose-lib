package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.first

/**
 * One thing [QuickSearch] finds and [run]s: a command, whose name starts with its verb, or a thing, file or setting. In
 * code a kind has a [mark] for an icon, as in the suggestions, both in [iconColor].
 */
@Stable
public class SearchItem(
    public val name: String,
    /** What it is or where it lives: “Preferences”, “Environment”, a command's menu. */
    public val kind: String = "",
    public val icon: ImageVector? = null,
    /** The keys that run it too, drawn as caps: “Ctrl+Shift+F”, “Ctrl E”, or a Mac's “⇧⌘F”. */
    public val keys: String = "",
    /** Other words it is found by, as other programs call it. */
    public val others: List<String> = emptyList(),
    /** What keeps count of its use; its name, unless two share one. */
    public val key: String = name,
    /** Quieter words after its name that say where it lives, as a file's directory. */
    public val detail: String = "",
    /** What Enter does to it, where it is not run: “opens”. */
    public val verb: String = "",
    public val mark: String = "",
    public val iconColor: Color = Color.Unspecified,
    /** Where the letters it was found by stand in its name, for a program that matches by rules of its own ([matched]). */
    public val matched: List<Int>? = null,
    /** How deep it lies in what is listed as a tree. */
    public val depth: Int = 0,
    public val run: () -> Unit,
) {
    /** As it was in 1.0.2, for programs compiled against that. */
    @Deprecated("Has mark, iconColor, matched and depth", level = DeprecationLevel.HIDDEN)
    public constructor(
        name: String, kind: String = "", icon: ImageVector? = null, keys: String = "", others: List<String> = emptyList(), key: String = name, detail: String = "", verb: String = "",
        run: () -> Unit,
    ) : this(name, kind, icon, keys, others, key, detail, verb, "", Color.Unspecified, null, 0, run)
}

/**
 * What a [QuickSearch] has typed and which of what it finds is chosen, for a program to read and set: one whose own search
 * goes on after a letter is typed, or that opens on one of its things. [first] says which of what a text finds is chosen as
 * it is typed. The [query] it opens with is selected where [selected], for typing over.
 */
@Stable
public class SearchState(query: String = "", selected: Boolean = false, private val first: (query: String) -> Int = { 0 }) {
    internal var typed by mutableStateOf(TextFieldValue(query, if (selected) TextRange(0, query.length) else TextRange(query.length)))
        private set

    public val query: String get() = typed.text
    public var chosen: Int by mutableIntStateOf(0)

    internal fun type(text: TextFieldValue) {
        val other = text.text != query
        typed = text
        if (other) chosen = first(text.text)
    }
}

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
 * darkens the window behind it. It is [width] wide at most and stands [top] under the window's top, but 16 where fingers use it.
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
    width: Dp = SEARCH_WIDTH,
    top: Dp = SEARCH_TOP,
): Unit = QuickSearch(remember(items, quick, use) { finding(items, quick, use) }, onClose, modifier, quick, use, placeholder, shades, width = width, top = top)

/** As it was in 1.0.11, for programs compiled against that. */
@Deprecated("Has width and top", level = DeprecationLevel.HIDDEN)
@Composable
public fun QuickSearch(
    items: List<SearchItem>, onClose: () -> Unit, modifier: Modifier = Modifier, quick: List<SearchItem> = emptyList(), use: SearchUse? = null,
    placeholder: String = Ditto.words.searchEverything, shades: Boolean = false,
): Unit = QuickSearch(items, onClose, modifier, quick, use, placeholder, shades, SEARCH_WIDTH, SEARCH_TOP)

private fun finding(items: List<SearchItem>, quick: List<SearchItem>, use: SearchUse?): (String) -> List<SearchItem> {
    val all = (quick + items).distinct()
    return { query -> if (query.isBlank()) items.filter { it !in quick } else ranked(all, query, use) }
}

/**
 * The same for a program with an index of its own: [find] gives what a query finds, best first, and what stands under
 * the [quick] ones where it is blank.
 */
@Composable
public fun QuickSearch(
    find: (query: String) -> List<SearchItem>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    quick: List<SearchItem> = emptyList(),
    use: SearchUse? = null,
    placeholder: String = Ditto.words.searchEverything,
    shades: Boolean = false,
    /** Typed already as it opens. */
    query: String = "",
    /** What it says where a query finds nothing. */
    nothing: (query: String) -> String = Ditto.words.nothingByThatName.let { words -> { "$words." } },
    /** Marks its field for tests. */
    tag: String? = null,
    /** Hears each key it has no use for, before its field does. */
    onPreviewKey: (KeyEvent) -> Boolean = { false },
    width: Dp = SEARCH_WIDTH,
    top: Dp = SEARCH_TOP,
): Unit = QuickSearch(remember { SearchState(query) }, find, onClose, modifier, quick, use, placeholder, shades, nothing, tag, onPreviewKey, width, top)

/** As it was in 1.0.11, for programs compiled against that. */
@Deprecated("Has width and top", level = DeprecationLevel.HIDDEN)
@Composable
public fun QuickSearch(
    find: (query: String) -> List<SearchItem>, onClose: () -> Unit, modifier: Modifier = Modifier, quick: List<SearchItem> = emptyList(), use: SearchUse? = null,
    placeholder: String = Ditto.words.searchEverything, shades: Boolean = false, query: String = "",
    nothing: (query: String) -> String = Ditto.words.nothingByThatName.let { words -> { "$words." } }, tag: String? = null, onPreviewKey: (KeyEvent) -> Boolean = { false },
): Unit = QuickSearch(find, onClose, modifier, quick, use, placeholder, shades, query, nothing, tag, onPreviewKey, SEARCH_WIDTH, SEARCH_TOP)

/** The same with its [state] the program's to hold. */
@Composable
public fun QuickSearch(
    state: SearchState,
    find: (query: String) -> List<SearchItem>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    quick: List<SearchItem> = emptyList(),
    use: SearchUse? = null,
    placeholder: String = Ditto.words.searchEverything,
    shades: Boolean = false,
    nothing: (query: String) -> String = Ditto.words.nothingByThatName.let { words -> { "$words." } },
    tag: String? = null,
    onPreviewKey: (KeyEvent) -> Boolean = { false },
    width: Dp = SEARCH_WIDTH,
    top: Dp = SEARCH_TOP,
) {
    val shade = if (shades) Ditto.colors.scrim else Color.Transparent
    Box(
        modifier.fillMaxSize().shade(shade).pointerInput(Unit) { detectTapGestures { onClose() } }
            .padding(start = 16.dp, end = 16.dp, top = if (Ditto.touch) 16.dp else top, bottom = 16.dp),
        Alignment.TopCenter,
    ) {
        CompositionLocalProvider(LocalShade provides shade) { QuickSearchBox(find, onClose, Modifier.pointerInput(Unit) { detectTapGestures {} }, quick, use, placeholder, state, nothing, tag, onPreviewKey, width) }
    }
}

/** As it was in 1.0.11, for programs compiled against that. */
@Deprecated("Has width and top", level = DeprecationLevel.HIDDEN)
@Composable
public fun QuickSearch(
    state: SearchState, find: (query: String) -> List<SearchItem>, onClose: () -> Unit, modifier: Modifier = Modifier, quick: List<SearchItem> = emptyList(), use: SearchUse? = null,
    placeholder: String = Ditto.words.searchEverything, shades: Boolean = false, nothing: (query: String) -> String = Ditto.words.nothingByThatName.let { words -> { "$words." } },
    tag: String? = null, onPreviewKey: (KeyEvent) -> Boolean = { false },
): Unit = QuickSearch(state, find, onClose, modifier, quick, use, placeholder, shades, nothing, tag, onPreviewKey, SEARCH_WIDTH, SEARCH_TOP)

@Composable
internal fun QuickSearchBox(
    find: (query: String) -> List<SearchItem>, onClose: () -> Unit, modifier: Modifier, quick: List<SearchItem>, use: SearchUse?, placeholder: String,
    state: SearchState = remember { SearchState() }, nothing: (String) -> String = { "" }, tag: String? = null, onPreviewKey: (KeyEvent) -> Boolean = { false },
    width: Dp = SEARCH_WIDTH,
) {
    val query = state.query
    val chosen = state.chosen
    fun finds(query: String) = if (query.isBlank()) quick + find(query) else find(query)
    val found = remember(find, quick, query) { finds(query) }
    /** What the text finds as it is now: keys come faster than frames where a view is slow, and [found] is the last frame's. */
    fun current() = if (state.query == query) found else finds(state.query)
    val list = rememberLazyListState()
    val mouse = rememberPointerMoves()
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { keys.requestFocus() }
    LaunchedEffect(chosen, found) {
        if (found.isEmpty()) return@LaunchedEffect
        // Once what is found now is laid out: the last text may have found fewer.
        val seen = snapshotFlow { list.layoutInfo }.first { it.totalItemsCount == found.size && it.visibleItemsInfo.isNotEmpty() }.visibleItemsInfo
        // Without the room above and under the rows, where they show too as they are scrolled.
        val room = list.layoutInfo.run { viewportEndOffset - afterContentPadding }
        val row = seen.find { it.index == chosen }
        when {
            row != null && row.offset >= 0 && row.offset + row.size <= room -> {}
            chosen < (seen.find { it.offset >= 0 } ?: seen.first()).index -> list.scrollToItem(chosen)
            else -> list.scrollToItem(chosen, (row ?: seen.last()).size - room)
        }
    }
    fun run(item: SearchItem) {
        use?.note(item.key)
        onClose()
        item.run()
    }
    fun move(by: Int) {
        val now = current()
        if (now.isNotEmpty()) state.chosen = (state.chosen + by).mod(now.size)
    }
    Box(
        modifier.widthIn(max = width).fillMaxWidth().then(mouse.over).floating(Floating.Dialog).onPreviewKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (it.key) {
                Key.DirectionDown -> move(1)
                Key.DirectionUp -> move(-1)
                Key.PageDown -> state.chosen = (state.chosen + ROWS).coerceAtMost(current().lastIndex).coerceAtLeast(0)
                Key.PageUp -> state.chosen = (state.chosen - ROWS).coerceAtLeast(0)
                Key.Enter, Key.NumPadEnter -> current().getOrNull(state.chosen)?.let(::run)
                Key.Escape -> if (state.query.isEmpty()) onClose() else state.type(TextFieldValue(""))
                else -> {
                    val number = DIGITS.indexOfFirst { digit -> it.key in digit }
                    val item = if (state.query.isEmpty() && number >= 0) quick.getOrNull(number) else null
                    if (item == null) return@onPreviewKeyEvent onPreviewKey(it)
                    run(item)
                }
            }
            true
        },
    ) {
        FloatingContent {
            Column {
                Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 20.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Icon(DittoIcons.Search, null, size = 20.dp)
                    Box(Modifier.weight(1f)) {
                        val style = Ditto.type.body.copy(fontSize = 16.sp, lineHeight = 24.sp)
                        if (query.isEmpty()) Text(placeholder, style = style, color = Ditto.colors.onSurfaceVariant)
                        BasicTextField(
                            state.typed, state::type,
                            LocalTypedIn.current.fillMaxWidth().then(if (tag == null) Modifier else Modifier.testTag(tag)).focusRequester(keys).semantics { contentDescription = placeholder }, textStyle = style.copy(color = Ditto.colors.onSurface), singleLine = true,
                            cursorBrush = SolidColor(Ditto.colors.primary),
                        )
                    }
                }
                SearchLine()
                if (found.isEmpty()) Text(nothing(query), Modifier.padding(horizontal = 20.dp, vertical = 12.dp), color = Ditto.colors.onSurfaceVariant)
                else ScrollHints(list, Modifier.weight(1f, fill = false)) {
                    // Names stand in one column: one with no icon keeps the room where others have theirs.
                    val iconed = remember(found) { found.any { it.icon != null || it.mark.isNotEmpty() } }
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = ROW * ROWS + 14.dp).middleScroll(list).padding(horizontal = 8.dp), list, PaddingValues(top = 6.dp, bottom = 8.dp)) {
                        itemsIndexed(found) { at, item ->
                            val numbered = query.isBlank() && at < quick.size
                            Column {
                                SearchRow(item, query, at == chosen, if (!numbered || at > 9) null else (at + 1) % 10, iconed, mouse, { state.chosen = at }) { run(item) }
                                if (numbered && at == quick.lastIndex && at < found.lastIndex) Spacer(Modifier.padding(horizontal = 12.dp, vertical = 3.dp).fillMaxWidth().height(1.dp).background(Ditto.colors.outlineVariant))
                            }
                        }
                    }
                }
                if (!Ditto.touch) {
                    SearchLine()
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 12.dp), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
                        SearchKeys(Ditto.words.chooses, "↑", "↓")
                        SearchKeys(found.getOrNull(chosen)?.verb.orEmpty().ifEmpty { Ditto.words.runs }, "Enter")
                        SearchKeys(Ditto.words.closes, "Esc")
                    }
                }
            }
        }
    }
}

/** Under the field, and over the keys at the foot. */
@Composable
private fun SearchLine(): Unit = Spacer(Modifier.fillMaxWidth().height(1.dp).background(Ditto.colors.outlineVariant))

/** What [keys] do here. */
@Composable
private fun SearchKeys(does: String, vararg keys: String): Unit = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    Keycaps(keys.asList())
    Text(does, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
}

@Composable
private fun SearchRow(item: SearchItem, query: String, lit: Boolean, number: Int?, iconed: Boolean, mouse: PointerMoves, onPoint: () -> Unit, onClick: () -> Unit) {
    val ink = if (lit) Ditto.colors.onPrimaryContainer else Ditto.colors.onSurface
    val quiet = if (lit) ink else Ditto.colors.onSurfaceVariant
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().height(ROW).then(mouse.row(onPoint))
            .pressable(shape, ground = if (lit) Ditto.colors.primaryContainer else Color.Transparent, onClick = onClick).padding(start = 12.dp + 16.dp * item.depth, end = 12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        if (number != null) Keycap(number.toString())
        val tint = if (item.iconColor != Color.Unspecified) item.iconColor else quiet
        if (item.mark.isNotEmpty()) Box(Modifier.size(16.dp).background(tint.copy(alpha = 0.22f), RoundedCornerShape(4.dp)), Alignment.Center) {
            Line(AnnotatedString(item.mark), style = Ditto.type.caption.copy(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold), color = tint)
        } else if (item.icon != null) Icon(item.icon, null, size = Ditto.sizes.smallIcon, tint = tint)
        else if (iconed) Spacer(Modifier.size(Ditto.sizes.smallIcon))
        Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Line(found(item.name, query, at = item.matched), Modifier.weight(1f, fill = false), color = ink)
            if (item.detail.isNotEmpty()) Line(AnnotatedString(item.detail), Modifier.weight(1f, fill = false), Ditto.type.caption, quiet)
        }
        if (item.keys.isNotEmpty() && !Ditto.touch) KeySequence(remember(item.keys) { capsOf(item.keys) })
        // In a column of their own, so that the keys end alike.
        if (item.kind.isNotEmpty()) Box(Modifier.widthIn(min = KIND), Alignment.CenterEnd) { Line(AnnotatedString(item.kind), style = Ditto.type.caption, color = quiet) }
    }
}

private val SEARCH_WIDTH = 600.dp
private val SEARCH_TOP = 80.dp
private val ROW = 36.dp
private val KIND = 72.dp
private const val ROWS = 14

/** The keys that run the first quick item, the second, and so on to the tenth. */
private val DIGITS = listOf(
    listOf(Key.One, Key.NumPad1), listOf(Key.Two, Key.NumPad2), listOf(Key.Three, Key.NumPad3), listOf(Key.Four, Key.NumPad4), listOf(Key.Five, Key.NumPad5),
    listOf(Key.Six, Key.NumPad6), listOf(Key.Seven, Key.NumPad7), listOf(Key.Eight, Key.NumPad8), listOf(Key.Nine, Key.NumPad9), listOf(Key.Zero, Key.NumPad0),
)
