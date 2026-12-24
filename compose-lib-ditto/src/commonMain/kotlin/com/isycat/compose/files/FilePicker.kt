package com.isycat.compose.files

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.AnswerRow
import com.isycat.compose.actions.Button
import com.isycat.compose.actions.ButtonKind
import com.isycat.compose.actions.IconButton
import com.isycat.compose.behaviour.choosable
import com.isycat.compose.behaviour.onMac
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.behaviour.within
import com.isycat.compose.feedback.NoticeAction
import com.isycat.compose.feedback.NoticeBar
import com.isycat.compose.feedback.Tone
import com.isycat.compose.feedback.ink
import com.isycat.compose.fields.Chosen
import com.isycat.compose.fields.FieldFrame
import com.isycat.compose.fields.InlineEdit
import com.isycat.compose.fields.Option
import com.isycat.compose.fields.Refusal
import com.isycat.compose.fields.SearchField
import com.isycat.compose.fields.SelectField
import com.isycat.compose.fields.TypedText
import com.isycat.compose.fields.Typing
import com.isycat.compose.fields.rememberSuggestions
import com.isycat.compose.fields.rememberTyping
import com.isycat.compose.fields.ringOf
import com.isycat.compose.fields.writtenNumber
import com.isycat.compose.lists.ScrollColumn
import com.isycat.compose.lists.Scrollbar
import com.isycat.compose.lists.Tree
import com.isycat.compose.lists.TreeItem
import com.isycat.compose.lists.middleScroll
import com.isycat.compose.lists.scrolled
import com.isycat.compose.popups.DialogFrame
import com.isycat.compose.popups.Suggestion
import com.isycat.compose.popups.SuggestionPopup
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.insideLine
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What a [FilePicker] is asked for. */
public enum class FileWork { Open, Save, Directory }

/** A [FileBrowser] for as long as its picker is up. */
@Composable
public fun rememberFileBrowser(disk: Disk, start: String?, kinds: List<FileKind> = emptyList(), many: Boolean = false, within: String? = null): FileBrowser {
    val words = Ditto.words
    return remember(disk) { FileBrowser(disk, start, kinds, many, within, words) }
}

/**
 * Opens files, saves one or chooses a directory: one dialog in every program. Down its side are the [disk]'s places, or, kept [FileBrowser.within] a
 * directory, that one's tree. The search has the keyboard, so that letters narrow the rows while the arrows go about them; saving
 * starts in the name, everything but its ending chosen.
 *
 * It takes the keys of every system's own dialog, since none of them means something else in another. A path can be typed,
 * pasted or dropped. Saving over a file asks first, in the dialog itself.
 */
@Composable
public fun FilePicker(
    title: String,
    work: FileWork,
    disk: Disk,
    browser: FileBrowser,
    /** Hears the paths chosen: one, unless the [browser] takes [FileBrowser.many]. */
    onPick: (List<String>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    /** The name to save as, at first. */
    name: String = "",
    main: String = when (work) {
        FileWork.Open -> Ditto.words.open
        FileWork.Save -> Ditto.words.save
        FileWork.Directory -> Ditto.words.chooseDirectory
    },
    /** What an export asks besides: rows under the name. */
    options: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val words = Ditto.words
    val scope = rememberCoroutineScope()
    val pick by rememberUpdatedState(onPick)
    val picking = remember(browser) { Picking(browser, disk, work, bareName(name, browser), scope) { pick(it) } }
    var places by remember { mutableStateOf(emptyList<FilePlace>()) }
    val naming = rememberTyping()
    LaunchedEffect(browser, browser.directory) {
        picking.replacing = null
        browser.read()
    }
    LaunchedEffect(disk) { if (browser.within == null) places = runCatching { disk.places() }.getOrDefault(emptyList()) }
    LaunchedEffect(Unit) {
        picking.part = if (work == FileWork.Save) Part.Name else Part.Search
    }
    val listed = places.map { it.path }
    DialogFrame(
        title, onCancel, modifier.widthIn(max = 1000.dp).fillMaxWidth().heightIn(max = 640.dp).fillMaxHeight().onPreviewKeyEvent { it.type == KeyEventType.KeyDown && picking.keyed(it, listed, onCancel) },
        closes = true, onEnter = picking::confirm,
        foot = {
            AnswerRow(main, picking::confirm, onCancel = onCancel, enabled = picking.ready && picking.replacing == null, gap = 8.dp) { Said(picking, disk) }
        },
    ) {
        DropTarget({ Dropped.Taken(words.open) }, { files -> files.firstNotNullOfOrNull { it.path }?.let(picking::reveal) }, Modifier.weight(1f), whole = true) {
            Column {
                Tools(picking, browser, disk)
                Row(Modifier.weight(1f)) {
                    val side = Modifier.width(196.dp).fillMaxHeight()
                    if (browser.within != null) WithinTree(browser, disk, side) else Places(places, browser, picking, disk, side)
                    Rows(picking, browser, disk, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 4.dp), Arrangement.spacedBy(10.dp)) {
            if (work == FileWork.Save) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(words.fileName, color = Ditto.colors.onSurfaceVariant)
                NameField(picking, browser, naming, Modifier.weight(1f))
                Kinds(browser)
            } else if (browser.kinds.isNotEmpty()) Row(Modifier.fillMaxWidth(), Arrangement.End) { Kinds(browser) }
            if (options != null) options()
            picking.replacing?.let { file ->
                NoticeBar(
                    words.alreadyThere(disk.name(file)), Modifier.fillMaxWidth(), Tone.Warning, inPanel = true,
                    actions = listOf(NoticeAction(words.keepIt, ButtonKind.Plain, picking::keep), NoticeAction(words.replace, ButtonKind.Main) { pick(listOf(file)) }),
                )
            }
        }
    }
}

/** Where the keyboard is, or is asked to go. */
private enum class Part { Path, Places, Search, Name, Button }

/** What a picker is doing: its keys, its name and what it asks. */
@Stable
private class Picking(val browser: FileBrowser, private val disk: Disk, val work: FileWork, name: String, private val scope: CoroutineScope, val pick: (List<String>) -> Unit) {
    var name by mutableStateOf(name)

    /** The file that saving would replace, while that is asked. */
    var replacing by mutableStateOf<String?>(null)
    var renaming by mutableStateOf<String?>(null)

    /** The part asked to take the keyboard, until it has. */
    var part by mutableStateOf<Part?>(null)
    var on by mutableStateOf(Part.Search)

    /** The place the keys are on. */
    var place by mutableStateOf(-1)

    /** What choosing a directory takes: the one chosen, or the one open. */
    val directory get() = browser.shown.firstOrNull { it.directory && it.path in browser.chosen }?.path ?: browser.directory

    val ready
        get() = when (work) {
            FileWork.Open -> browser.files.isNotEmpty() || browser.shown.getOrNull(browser.cursor)?.directory == true
            FileWork.Save -> name.isNotBlank()
            FileWork.Directory -> directory != null
        }

    fun later(what: suspend () -> Unit) {
        scope.launch { what() }
    }

    fun confirm() {
        if (replacing != null) return
        when (work) {
            FileWork.Open -> browser.files.ifEmpty { null }?.let(pick) ?: browser.shown.getOrNull(browser.cursor)?.takeIf { it.directory }?.let { browser.go(it.path) }
            FileWork.Save -> later {
                val to = browser.target(name) ?: return@later
                if (browser.exists(to)) replacing = to else pick(listOf(to))
            }
            FileWork.Directory -> directory?.let { pick(listOf(it)) }
        }
    }

    fun keep() {
        replacing = null
        part = Part.Name
    }

    fun named(text: String) {
        // Leaving the field for the question's buttons gives the same name again.
        if (text == name) return
        name = text
        replacing = null
    }

    fun press(row: Int, adds: Boolean, runs: Boolean) {
        val entry = browser.shown.getOrNull(row) ?: return
        if (work == FileWork.Directory && !entry.directory) return
        browser.press(row, adds, runs)
        if (work == FileWork.Save && !entry.directory) named(entry.name)
    }

    /** Enter on a row, or a second press. */
    fun enter(row: Int, pressed: Boolean) {
        val entry = browser.shown.getOrNull(row)
        when {
            entry == null -> confirm()
            entry.directory -> browser.go(entry.path)
            work == FileWork.Open -> browser.enter(row)?.let(pick)
            work == FileWork.Save -> {
                named(entry.name)
                if (pressed) confirm() else part = Part.Name
            }
        }
    }

    fun reveal(path: String) = later {
        val file = browser.reveal(path)
        if (file != null && work == FileWork.Save) named(file.name)
    }

    fun make() = later { browser.make()?.let { renaming = it } }

    private fun go(to: Usual) = later { runCatching { disk.places() }.getOrDefault(emptyList()).firstOrNull { it.usual == to }?.let { browser.go(it.path) } }

    /**
     * The keys before what has the keyboard hears them: those of Windows (Alt with D, the arrows and N, F2, F4, F5, F6),
     * of Linux (Ctrl with L and H, Alt Home) and of a Mac (Cmd with the arrows and brackets, and with Shift and G, H, D, O, L,
     * N or a full stop).
     */
    fun keyed(event: KeyEvent, places: List<String>, cancel: () -> Unit): Boolean {
        val key = event.key
        val shift = event.isShiftPressed
        val ctrl = event.isCtrlPressed
        val command = event.isMetaPressed
        // Alt with Ctrl types letters on many keyboards, as Option does on a Mac.
        val alt = event.isAltPressed && !ctrl && !onMac
        val enter = key == Key.Enter || key == Key.NumPadEnter
        if (key == Key.F6 && replacing == null) return true.also { part = after(if (shift) -1 else 1) }
        if (on == Part.Path || renaming != null) return false
        replacing?.let { file ->
            when {
                alt && (key == Key.Y || key == Key.R) -> pick(listOf(file))
                key == Key.Escape || enter && on != Part.Button || alt && key == Key.N -> keep()
                else -> return false
            }
            return true
        }
        val typing = on == Part.Name || on == Part.Search && browser.query.isNotEmpty()
        val arrows = alt || command && !typing
        val free = browser.within == null
        when {
            key == Key.Escape -> if (on == Part.Search && browser.query.isNotEmpty()) browser.search("") else cancel()
            alt && key == Key.D || key == Key.F4 || ctrl && key == Key.L || command && shift && key == Key.G -> part = Part.Path
            alt && key == Key.N && work == FileWork.Save -> part = Part.Name
            alt && key == when (work) { FileWork.Open -> Key.O; FileWork.Save -> Key.S; FileWork.Directory -> Key.C } -> confirm()
            arrows && key == Key.DirectionLeft || command && key == Key.LeftBracket -> browser.back()
            arrows && key == Key.DirectionRight || command && key == Key.RightBracket -> browser.forward()
            arrows && key == Key.DirectionUp -> browser.up()
            arrows && key == Key.DirectionDown -> browser.shown.getOrNull(browser.cursor)?.takeIf { it.directory }?.let { browser.go(it.path) }
            free && (alt && key == Key.MoveHome || command && shift && key == Key.H) -> go(Usual.Home)
            free && command && shift && key == Key.D -> go(Usual.Desktop)
            free && command && shift && key == Key.O -> go(Usual.Documents)
            free && command && shift && key == Key.L -> go(Usual.Downloads)
            (ctrl || command) && shift && key == Key.N -> make()
            ctrl && key == Key.H || command && shift && key == Key.Period -> browser.showHidden = !browser.showHidden
            key == Key.F5 -> later(browser::read)
            key == Key.F2 && free -> renaming = browser.shown.getOrNull(browser.cursor)?.path
            on == Part.Button -> return false
            on == Part.Places -> return placed(event, places)
            on == Part.Name -> if (enter) confirm() else return false
            // Something copied to be found by its letters is left to the field.
            (ctrl || command) && key == Key.V -> return false.also { later { disk.copied()?.let { path -> browser.search(""); reveal(path) } } }
            ctrl && key == Key.A && browser.query.isEmpty() && browser.many -> browser.chooseAll()
            key == Key.DirectionDown -> browser.move(1, shift)
            key == Key.DirectionUp -> browser.move(-1, shift)
            key == Key.PageDown -> browser.move(PAGE, shift)
            key == Key.PageUp -> browser.move(-PAGE, shift)
            key == Key.MoveHome && !typing -> browser.move(-browser.shown.size, shift)
            key == Key.MoveEnd && !typing -> browser.move(browser.shown.size, shift)
            key == Key.Backspace && !typing && !ctrl -> browser.up()
            enter -> enter(browser.cursor, pressed = false)
            else -> return false
        }
        return true
    }

    private fun placed(event: KeyEvent, places: List<String>): Boolean {
        if (places.isEmpty()) return false
        when (event.key) {
            Key.DirectionDown -> place = (place + 1).coerceAtMost(places.lastIndex)
            Key.DirectionUp -> place = (place - 1).coerceAtLeast(0)
            Key.MoveHome -> place = 0
            Key.MoveEnd -> place = places.lastIndex
            Key.Enter, Key.NumPadEnter, Key.Spacebar -> places.getOrNull(place)?.let(browser::go)
            else -> return false
        }
        return true
    }

    private fun after(by: Int): Part {
        val all = listOfNotNull(Part.Path, Part.Places.takeIf { browser.within == null }, Part.Search, Part.Name.takeIf { work == FileWork.Save })
        return all[(all.indexOf(if (on == Part.Button) Part.Search else on) + by).mod(all.size)]
    }
}

/** Keeps [Picking.on] while the keyboard is in [part], and gives it to [requester] when it is asked for there. */
@Composable
private fun Modifier.part(picking: Picking, part: Part, requester: FocusRequester, onTaken: () -> Unit = {}): Modifier {
    LaunchedEffect(picking.part) {
        if (picking.part != part) return@LaunchedEffect
        requester.requestFocus()
        onTaken()
        picking.part = null
    }
    return onFocusChanged { if (it.hasFocus) picking.on = part else if (picking.on == part) picking.on = Part.Button }
}

@Composable
private fun Tools(picking: Picking, browser: FileBrowser, disk: Disk) {
    val words = Ditto.words
    val search = remember { FocusRequester() }
    fun keys(mac: String, others: String) = if (onMac) listOf("Cmd", mac) else listOf("Alt", others)
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 14.dp, end = 14.dp, bottom = 8.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        IconButton(DittoIcons.ArrowBack, words.back, browser::back, keys = keys("[", "←"), enabled = browser.canGoBack)
        IconButton(DittoIcons.ArrowForward, words.forward, browser::forward, keys = keys("]", "→"), enabled = browser.canGoForward)
        IconButton(DittoIcons.ArrowUpward, words.upDirectory, browser::up, keys = keys("↑", "↑"), enabled = browser.canGoUp)
        PathLine(picking, browser, disk, Modifier.weight(1f))
        Box(Modifier.width(200.dp).focusRequester(search).focusGroup().part(picking, Part.Search, search)) {
            SearchField(browser.query, browser::search, words.searchDirectory, Modifier.fillMaxWidth())
        }
        if (picking.work != FileWork.Open) IconButton(DittoIcons.CreateNewFolder, words.newDirectory, picking::make, keys = listOf(if (onMac) "Cmd" else "Ctrl", "Shift", "N"), enabled = browser.directory != null)
        IconButton(
            if (browser.showHidden) DittoIcons.Visibility else DittoIcons.VisibilityOff, if (browser.showHidden) words.hideHiddenFiles else words.showHiddenFiles, { browser.showHidden = !browser.showHidden },
            keys = if (onMac) listOf("Cmd", "Shift", ".") else listOf("Ctrl", "H"), on = browser.showHidden,
        )
        IconButton(DittoIcons.Refresh, words.readAgain, { picking.later(browser::read) }, keys = listOf("F5"))
    }
}

/** The way to the directory: a press on a name goes there, and beside them it is typed as text. */
@Composable
private fun PathLine(picking: Picking, browser: FileBrowser, disk: Disk, modifier: Modifier) {
    val typing = rememberTyping()
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val here = browser.directory
    val scroll = rememberScrollState()
    val steps = remember(here) { generateSequence(here) { if (it == browser.within) null else disk.parent(it) }.toList().asReversed() }
    val offered = rememberSuggestions(typing, { text -> offers(browser, disk, text) }) { typing.replace(it.text) }
    // A long way shows its end.
    LaunchedEffect(steps, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    Box(modifier) {
        FieldFrame(
            ringOf(false, typing.focused, pointed), Modifier.fillMaxWidth().hoverable(source),
            lead = { Icon(DittoIcons.Folder, null, size = if (Ditto.touch) 20.dp else 14.dp, tint = Ditto.colors.onSurfaceVariant) },
        ) {
            Box(Modifier.weight(1f)) {
                TypedText(
                    typing, here.orEmpty(), Ditto.words.directoryOrFile, { text ->
                        picking.later { browser.typed(text)?.let { if (picking.work == FileWork.Open) picking.pick(listOf(it)) else picking.reveal(it) } }
                        picking.part = Part.Search
                    }, Modifier.fillMaxWidth().alpha(if (typing.focused) 1f else 0f).part(picking, Part.Path, typing.requester) { typing.select(Chosen.All) },
                    placeholder = Ditto.words.directoryOrFile, chosenByPress = true, onKey = offered::keyed,
                )
                if (!typing.focused) Row(Modifier.horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
                    if (steps.isEmpty()) Text(Ditto.words.thisComputer, style = Ditto.type.body.copy(fontWeight = FontWeight.SemiBold))
                    steps.forEachIndexed { at, step ->
                        val last = at == steps.lastIndex
                        if (at > 0) Text("/", Modifier.padding(horizontal = 2.dp), color = Ditto.colors.onSurfaceVariant)
                        Text(
                            disk.name(step), (if (last) Modifier else Modifier.pressable(RoundedCornerShape(4.dp)) { browser.go(step) }).padding(horizontal = 2.dp),
                            if (last) Ditto.type.body.copy(fontWeight = FontWeight.SemiBold) else Ditto.type.body, if (last) Ditto.ink else Ditto.colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        SuggestionPopup(offered)
    }
}

/** The directories of the one open that go on as [text] does. */
private fun offers(browser: FileBrowser, disk: Disk, text: String): List<Suggestion> =
    browser.shown.filter { it.directory && it.path.startsWith(disk.resolve(browser.directory, text) ?: return emptyList(), ignoreCase = true) }.take(8).map { Suggestion(it.path, icon = DittoIcons.Folder) }

@Composable
private fun Places(places: List<FilePlace>, browser: FileBrowser, picking: Picking, disk: Disk, modifier: Modifier) {
    // The nearest one that the directory open is in.
    val inside = remember(places, browser.directory) { generateSequence(browser.directory) { disk.parent(it) }.firstOrNull { at -> places.any { it.path == at } } }
    val keys = remember { FocusRequester() }
    ScrollColumn(modifier.part(picking, Part.Places, keys) { if (picking.place < 0) picking.place = places.indexOfFirst { it.path == inside }.coerceAtLeast(0) }.focusRequester(keys).focusable()) {
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, bottom = 4.dp), Arrangement.spacedBy(1.dp)) {
            places.forEachIndexed { at, place ->
                if (at == 0 || places[at - 1].group != place.group) Text(
                    place.group, Modifier.padding(start = 8.dp, top = if (at == 0) 6.dp else 14.dp, bottom = 6.dp), Ditto.type.caption.copy(fontWeight = FontWeight.SemiBold), Ditto.colors.onSurfaceVariant,
                )
                val here = place.path == inside
                val shape = RoundedCornerShape(Ditto.sizes.fieldRadius)
                Row(
                    Modifier.fillMaxWidth().then(if (picking.on == Part.Places && picking.place == at) Modifier.insideLine(1.dp, Ditto.colors.primary, shape) else Modifier)
                        .choosable(shape, here, ground = if (here) Ditto.colors.secondaryContainer else Color.Transparent) {
                            picking.place = at
                            browser.go(place.path)
                        }.height(Ditto.sizes.row).padding(start = 26.dp, end = 4.dp),
                    Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
                ) {
                    Icon(place.icon, null, size = if (Ditto.touch) 24.dp else 16.dp, tint = if (here) Ditto.colors.onSecondaryContainer else Ditto.colors.onSurfaceVariant)
                    Text(place.name, color = if (here) Ditto.colors.onSecondaryContainer else Ditto.colors.onSurface)
                }
            }
        }
    }
}

/** The directories of the one the picker is kept within, each read as it first opens. */
@Composable
private fun WithinTree(browser: FileBrowser, disk: Disk, modifier: Modifier) {
    val root = browser.within ?: return
    val inside = remember(root) { mutableStateMapOf<String, List<FileEntry>>() }
    val open = remember(root) { mutableStateMapOf(root to true) }
    LaunchedEffect(browser.directory) { generateSequence(browser.directory) { if (it == root) null else disk.parent(it) }.forEach { open[it] = true } }
    val unread = open.filter { it.value && it.key !in inside }.keys
    LaunchedEffect(unread) { for (path in unread) inside[path] = runCatching { disk.list(path) }.getOrDefault(emptyList()).filter { it.directory && !it.hidden }.sortedWith { a, b -> compareNames(a.name, b.name) } }
    val rows = buildList {
        fun add(path: String, level: Int) {
            val shown = open[path] == true
            add(TreeItem(path, disk.name(path), level, DittoIcons.Folder, open = if (inside[path]?.isEmpty() == true) null else shown))
            if (shown) inside[path]?.forEach { add(it.path, level + 1) }
        }
        add(root, 0)
    }
    Tree(rows, setOfNotNull(browser.directory), { chosen ->
        chosen.singleOrNull()?.let {
            browser.go(it)
            open[it] = true
        }
    }, modifier.padding(start = 14.dp, end = 8.dp), onOpen = { path, now -> open[path] = now })
}

@Composable
private fun Rows(picking: Picking, browser: FileBrowser, disk: Disk, modifier: Modifier) {
    val rows = browser.shown
    // Each directory begins at its top.
    val list = remember(browser.directory) { LazyListState() }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    LaunchedEffect(browser.cursor, rows) {
        val (at, seen) = browser.cursor to list.layoutInfo.visibleItemsInfo
        if (at < 0 || seen.isEmpty() || seen.any { it.index == at && it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }) return@LaunchedEffect
        list.scrollToItem(if (at <= seen.first().index) at else (at - seen.size + 2).coerceAtLeast(0))
    }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(28.dp).padding(start = 18.dp, end = 26.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Head(browser, FileOrder.Name, Ditto.words.name, Modifier.weight(1f))
            Head(browser, FileOrder.Modified, Ditto.words.modified, Modifier.width(DATE))
            Head(browser, FileOrder.Size, Ditto.words.size, Modifier.width(SIZE), end = true)
        }
        Box(Modifier.weight(1f).fillMaxWidth().hoverable(source)) {
            LazyColumn(Modifier.fillMaxWidth().padding(start = 8.dp, end = 14.dp).middleScroll(list), list, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                itemsIndexed(rows, { _, entry -> entry.path }) { at, entry -> FileRow(picking, browser, disk, entry, at) }
            }
            Box(Modifier.matchParentSize(), Alignment.TopEnd) { Scrollbar(scrolled(list), pointed = hovered) }
            // Said only once it has taken a while, so that a quick directory never flickers.
            var slow by remember(browser.directory) { mutableStateOf(false) }
            LaunchedEffect(browser.directory) {
                delay(SLOW)
                slow = true
            }
            val problem = browser.problem
            val says = when {
                rows.isNotEmpty() || problem != null -> null
                browser.reading -> Ditto.words.readingDirectory.takeIf { slow }
                browser.query.isNotBlank() -> Ditto.words.nothingLike(browser.query.trim())
                browser.entries.isEmpty() -> Ditto.words.emptyDirectory
                browser.entries.any { !it.hidden } -> browser.kind?.let { kind -> Ditto.words.noneOfThatKind(kind.endings.joinToString(", ")) }
                else -> Ditto.words.onlyHiddenFiles
            }
            if (says != null) Text(says, Modifier.align(Alignment.Center).padding(24.dp), color = Ditto.colors.onSurfaceVariant, lines = 3)
            if (problem != null) NoticeBar(problem, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 8.dp, end = 14.dp), Tone.Warning, inPanel = true, onClose = { browser.problem = null })
        }
    }
}

@Composable
private fun Head(browser: FileBrowser, by: FileOrder, name: String, modifier: Modifier, end: Boolean = false) {
    val sorted = browser.order == by
    Row(modifier.pressable(RoundedCornerShape(4.dp)) { browser.sort(by) }, Arrangement.spacedBy(6.dp, if (end) Alignment.End else Alignment.Start), Alignment.CenterVertically) {
        Text(name, style = if (sorted) Ditto.type.caption.copy(fontWeight = FontWeight.SemiBold) else Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
        if (sorted) Icon(DittoIcons.ArrowUpward, null, Modifier.rotate(if (browser.descending) 180f else 0f), 12.dp, Ditto.colors.primary)
    }
}

@Composable
private fun FileRow(picking: Picking, browser: FileBrowser, disk: Disk, entry: FileEntry, at: Int) {
    val colors = Ditto.colors
    val chosen = entry.path in browser.chosen
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val row by rememberUpdatedState(at)
    val dim = entry.hidden || picking.work == FileWork.Directory && !entry.directory
    val ink = if (chosen) colors.onSecondaryContainer else if (dim) colors.onSurfaceVariant else colors.onSurface
    val quiet = Ditto.type.caption.copy(fontFeatureSettings = "tnum")
    val shape = RoundedCornerShape(Ditto.sizes.fieldRadius)
    Row(
        Modifier.fillMaxWidth().height(Ditto.sizes.row).semantics { selected = chosen }.hoverable(source).clip(shape)
            .background(if (chosen) colors.secondaryContainer else if (hovered) colors.stateHover else Color.Transparent)
            .then(if (browser.cursor == at && !chosen) Modifier.insideLine(1.dp, colors.outline, shape) else Modifier)
            .pointerInput(entry.path) {
                var last: Long? = null
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (!currentEvent.buttons.isPrimaryPressed && down.type == PointerType.Mouse) return@awaitEachGesture
                    val held = currentEvent.keyboardModifiers
                    val adds = held.isCtrlPressed || held.isMetaPressed
                    val again = !adds && !held.isShiftPressed && last?.let { down.uptimeMillis - it < viewConfiguration.doubleTapTimeoutMillis } == true
                    last = if (again) null else down.uptimeMillis
                    if (again) picking.enter(row, pressed = true) else picking.press(row, adds, held.isShiftPressed)
                }
            }.padding(start = 10.dp, end = 12.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Icon(entry.icon ?: if (entry.directory) if (browser.directory == null) DittoIcons.HardDrive else DittoIcons.Folder else DittoIcons.Description, null, size = if (Ditto.touch) 24.dp else 18.dp, tint = if (entry.directory) colors.primary else colors.onSurfaceVariant)
        if (picking.renaming == entry.path) {
            var typed by remember { mutableStateOf<String?>(null) }
            InlineEdit(entry.name, { typed = it }, {
                picking.renaming = null
                typed?.let { name -> picking.later { browser.rename(entry.path, name) } }
                picking.part = Part.Search
            }, Modifier.weight(1f), file = !entry.directory, check = { name -> disk.refuses(name.trim())?.let { Refusal(it) } })
        } else Text(entry.name, Modifier.weight(1f), color = ink)
        Text(entry.modified?.let(disk::written).orEmpty(), Modifier.width(DATE), quiet, colors.onSurfaceVariant)
        Text(if (entry.directory) "" else entry.size?.let(::sizeOf).orEmpty(), Modifier.width(SIZE), quiet, colors.onSurfaceVariant, align = TextAlign.End)
    }
}

/** The name to save as, and the ending it is given where it has none. */
@Composable
private fun NameField(picking: Picking, browser: FileBrowser, typing: Typing, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val ending = browser.kind?.takeIf { !it.has(typing.field.text) }?.endings?.firstOrNull()
    FieldFrame(ringOf(false, typing.focused, pointed), modifier, trail = { if (ending != null) Text(ending, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant) }) {
        TypedText(
            typing, picking.name, Ditto.words.fileName, picking::named, Modifier.weight(1f).part(picking, Part.Name, typing.requester) { typing.select(if (ending == null) Chosen.NameWithoutEnding else Chosen.All) },
            onDraft = { if (it != null && it != picking.name) picking.named(it) }, placeholder = Ditto.words.nameTheFile, source = source,
        )
    }
}

@Composable
private fun Kinds(browser: FileBrowser) {
    val options: List<Option<FileKind?>> = browser.kinds.map { Option<FileKind?>(it, it.whole) } + Option(null, Ditto.words.allFiles)
    SelectField(options, browser.kind, { browser.kind = it }, Ditto.words.allFiles, Modifier.width(220.dp))
}

/** What the main button takes, where the rows alone don't show it. */
@Composable
private fun RowScope.Said(picking: Picking, disk: Disk) {
    val count = picking.browser.files.size
    val says = when (picking.work) {
        FileWork.Directory -> picking.directory?.let { Ditto.words.choose(disk.name(it)) }
        FileWork.Open -> if (count > 1) Ditto.words.files(count) else null
        FileWork.Save -> null
    }
    if (says != null) Text(says, Modifier.weight(1f), color = Ditto.colors.onSurfaceVariant)
}

/** [name] without the ending its kind puts back. */
private fun bareName(name: String, browser: FileBrowser) = browser.kind?.endings?.firstOrNull { name.endsWith(it, ignoreCase = true) }?.let { name.dropLast(it.length) } ?: name

internal fun sizeOf(bytes: Long): String = when {
    bytes < 1000 -> "$bytes B"
    bytes < 1_000_000 -> "${(bytes + 999) / 1000} kB"
    bytes < 1_000_000_000 -> "${writtenNumber(bytes / 1e6, 1)} MB"
    else -> "${writtenNumber(bytes / 1e9, 1)} GB"
}

private val DATE = 132.dp
private val SIZE = 72.dp

/** How many rows Page Up and Page Down go. */
private const val PAGE = 12

/** How long a directory is read before that is said, in milliseconds. */
private const val SLOW = 150L
