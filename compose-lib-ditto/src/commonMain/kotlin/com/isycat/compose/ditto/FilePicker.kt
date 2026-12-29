package com.isycat.compose.ditto

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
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
 * directory, that one's tree. The files have the keyboard, and get it back from whatever else is pressed: the arrows go about them, and
 * letters go to the search, which narrows them. Saving starts in the name, everything but its ending chosen.
 *
 * Escape goes one step back at each press: a search with letters is emptied, a field gives the keyboard back to the files, and from
 * there it cancels.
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
        // Its row is gone, and a name that nothing types would hold back every key.
        picking.renaming = null
        browser.read()
    }
    LaunchedEffect(disk) { if (browser.within == null) places = runCatching { disk.places() }.getOrDefault(emptyList()) }
    LaunchedEffect(Unit) {
        picking.part = if (work == FileWork.Save) PickerPart.Name else PickerPart.Files
    }
    val listed = places.map { it.path }
    val named = work == FileWork.Save
    ListDialog(
        title, onCancel, modifier.widthIn(max = 1000.dp).fillMaxWidth().heightIn(max = 640.dp).fillMaxHeight().wayButtons(browser).keepsKeyboard { if (picking.part == null) picking.part = PickerPart.Files }
            .onPreviewKeyEvent { picking.typedAgain(it) || it.type == KeyEventType.KeyDown && picking.keyed(it, listed, onCancel) }, 204.dp,
        onEnter = picking::confirm, heading = {}, tools = { Tools(picking, browser, disk) },
        above = if (!named && browser.kinds.isEmpty() && options == null) null else ({
            if (named) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(words.fileName, Modifier.widthIn(min = 76.dp), color = Ditto.colors.onSurfaceVariant)
                NameField(picking, browser, naming, Modifier.weight(1f))
                Kinds(picking, browser)
            } else if (browser.kinds.isNotEmpty()) Row(Modifier.fillMaxWidth(), Arrangement.End) { Kinds(picking, browser) }
            if (options != null) options()
            picking.replacing?.let { file ->
                NoticeBar(
                    words.alreadyThere(disk.name(file)), Modifier.fillMaxWidth().padding(end = 4.dp), Tone.Warning, inPanel = true,
                    actions = listOf(NoticeAction(words.keepIt, ButtonKind.Plain, picking::keep), NoticeAction(words.replace, ButtonKind.Main) { pick(listOf(file)) }),
                )
            }
        }),
        answers = { AnswerRow(main, picking::confirm, Modifier.leavesToFiles(picking), onCancel, enabled = picking.ready && picking.replacing == null, why = picking.missing(words)) { Said(picking, disk) } },
        apart = if (picking.replacing != null) 12.dp else 16.dp,
        around = { inner -> DropTarget({ Dropped.Taken(words.open) }, { files -> files.firstNotNullOfOrNull { it.path }?.let(picking::reveal) }, whole = true) { inner() } },
        list = { if (browser.within != null) WithinTree(browser, disk, Modifier.leavesToFiles(picking).fillMaxSize()) else Places(places, browser, picking, disk, Modifier.fillMaxSize()) },
    ) { Rows(picking, browser, disk, Modifier.fillMaxSize()) }
}

/** The mouse's own back and forward buttons, anywhere over the dialog. */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.wayButtons(browser: FileBrowser) = pointerInput(browser) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type != PointerEventType.Press) continue
            when (event.button) {
                PointerButton.Back -> browser.back()
                PointerButton.Forward -> browser.forward()
                else -> continue
            }
            event.changes.forEach { it.consume() }
        }
    }
}

/** Where the keyboard is, or is asked to go. */
private enum class PickerPart { Path, Places, Search, Files, Name, Button }

/** What a picker is doing: its keys, its name and what it asks. */
@Stable
private class Picking(val browser: FileBrowser, private val disk: Disk, val work: FileWork, name: String, private val scope: CoroutineScope, val pick: (List<String>) -> Unit) {
    var name by mutableStateOf(name)

    /** The file that saving would replace, while that is asked. */
    var replacing by mutableStateOf<String?>(null)
    var renaming by mutableStateOf<String?>(null)

    /** The part asked to take the keyboard, until it has. */
    var part by mutableStateOf<PickerPart?>(null)
    var on by mutableStateOf(PickerPart.Files)

    /** Letters typed on the files, until the search has the keyboard to take them. */
    var letters = ""

    /** The letter whose press was the last to go to the search from the files. */
    private var pressed: Char? = null

    /** The place the keys are on. */
    var place by mutableStateOf(-1)

    /** What choosing a directory takes: the one chosen, or the one open. */
    val directory get() = browser.chosenDirectory?.leads ?: browser.directory

    val ready
        get() = when (work) {
            FileWork.Open -> browser.files.isNotEmpty() || browser.shown.getOrNull(browser.cursor)?.directory == true
            FileWork.Save -> name.isNotBlank()
            FileWork.Directory -> directory != null
        }

    /** What is missing before it can be confirmed. */
    fun missing(words: DittoWords): String = when {
        replacing != null -> words.answerFirst
        ready -> ""
        work == FileWork.Save -> words.nameTheFile
        work == FileWork.Open -> words.chooseFileFirst
        else -> words.chooseDirectoryFirst
    }

    fun later(what: suspend () -> Unit) {
        scope.launch { what() }
    }

    fun confirm() {
        if (replacing != null) return
        when (work) {
            FileWork.Open -> browser.files.ifEmpty { null }?.let(::give) ?: browser.shown.getOrNull(browser.cursor)?.takeIf { it.directory }?.let(::open)
            FileWork.Save -> later {
                val to = browser.target(name) ?: return@later
                if (browser.exists(to) && !browser.takes(to)) replacing = to else pick(listOf(to))
            }
            FileWork.Directory -> {
                val taken = directory ?: return
                if (browser.chosenDirectory?.target == null) pick(listOf(taken)) else later { if (browser.isThere(taken)) pick(listOf(taken)) }
            }
        }
    }

    fun keep() {
        replacing = null
        part = PickerPart.Name
    }

    fun named(text: String) {
        // Leaving the field for the question's buttons gives the same name again.
        if (text == name) return
        name = text
        replacing = null
    }

    /** Has files be of [kind]. A name to save as then takes its ending in place of the one of the kind before. */
    fun ofKind(kind: FileKind?) {
        val before = browser.kind
        browser.kind = kind
        if (work != FileWork.Save || kind == null || kind.has(name)) return
        before?.endings?.filter { name.endsWith(it, ignoreCase = true) }?.maxByOrNull { it.length }?.let { named(name.dropLast(it.length)) }
    }

    fun press(row: Int, adds: Boolean, runs: Boolean) {
        val entry = browser.shown.getOrNull(row) ?: return
        if (work == FileWork.Directory && !entry.directory) return
        browser.press(row, adds, runs)
        if (work == FileWork.Save && !entry.directory) named(entry.target ?: entry.name)
    }

    /** A press beside the files, or a drag begun there: takes the pick away, where it doesn't add to it. */
    fun clear(adds: Boolean) {
        begun = if (adds && browser.many) browser.chosen else emptySet()
        browser.choose(begun)
    }

    /** The drag is over the rows at [rows]; where one thing alone can be picked, over the last of them. */
    fun touched(rows: List<Int>) {
        val taken = rows.mapNotNull { browser.shown.getOrNull(it) }.filter { work != FileWork.Directory || it.directory }.map { it.path }
        browser.choose(if (browser.many) begun + taken else setOfNotNull(taken.lastOrNull()))
        if (work == FileWork.Save) browser.shown.firstOrNull { it.path in browser.chosen && !it.directory }?.let { named(it.target ?: it.name) }
    }
    private var begun = emptySet<String>()

    /** Enter on a row, or a second press. */
    fun enter(row: Int) {
        val entry = browser.shown.getOrNull(row)
        when {
            entry == null -> confirm()
            entry.directory -> {
                open(entry)
                part = PickerPart.Files
            }
            work == FileWork.Open -> {
                if (entry.path !in browser.chosen) browser.press(row)
                give(browser.files)
            }
            work == FileWork.Save -> {
                named(entry.target ?: entry.name)
                confirm()
            }
        }
    }

    /** Gives the program [files], or what they lead to. */
    private fun give(files: List<FileEntry>) {
        if (files.all { it.target == null }) pick(files.map { it.path }) else later { browser.led(files)?.let(pick) }
    }

    private fun open(directory: FileEntry) {
        if (directory.target == null) browser.go(directory.path) else later { browser.led(directory) }
    }

    fun reveal(path: String) = later {
        val file = browser.reveal(path)
        if (file != null && work == FileWork.Save) named(file.name)
    }

    /** What a right press on [row] offers, or beside the rows, where it is null. */
    fun offered(row: Int?, words: DittoWords, copy: (String) -> Unit): List<MenuEntry> = buildList {
        val entry = row?.let(browser.shown::getOrNull)
        if (entry != null) {
            // It speaks of what is chosen, so what it falls on is chosen first.
            if (entry.path !in browser.chosen) press(row, adds = false, runs = false)
            if (entry.directory || work == FileWork.Open) add(MenuItem(words.open, keys = "Enter") { enter(row) })
            if (browser.within == null) add(MenuItem(words.rename, keys = "F2") { renaming = entry.path })
            add(MenuItem(words.copyPath) { copy(entry.path) })
            add(MenuLine)
        }
        add(MenuItem(words.newDirectory, keys = if (onMac) "⇧⌘N" else "Ctrl+Shift+N", enabled = browser.directory != null, why = words.openADrive) { make() })
        add(MenuItem(words.showHiddenFiles, keys = if (onMac) "⇧⌘." else "Ctrl+H", checked = browser.showHidden) { browser.showHidden = !browser.showHidden })
        add(MenuItem(words.readAgain, keys = "F5") { later(browser::read) })
    }

    fun make() = later {
        // Its row has to show for its name to be typed.
        browser.search("")
        browser.make()?.let { renaming = it }
    }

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
        if (renaming != null) return false
        // Its suggestions hear Escape first, and it itself the rest.
        if (on == PickerPart.Path) return false
        replacing?.let { file ->
            when {
                alt && (key == Key.Y || key == Key.R) -> pick(listOf(file))
                key == Key.Escape || enter && on != PickerPart.Button || alt && key == Key.N -> keep()
                else -> return false
            }
            return true
        }
        val typing = on == PickerPart.Name || on == PickerPart.Search && browser.query.isNotEmpty()
        val arrows = alt || command && !typing
        val free = browser.within == null
        when {
            key == Key.Escape -> when {
                on == PickerPart.Search && browser.query.isNotEmpty() -> browser.search("")
                on == PickerPart.Search || on == PickerPart.Name -> part = PickerPart.Files
                else -> cancel()
            }
            alt && key == Key.D || key == Key.F4 || ctrl && key == Key.L || command && shift && key == Key.G -> part = PickerPart.Path
            alt && key == Key.N && work == FileWork.Save -> part = PickerPart.Name
            alt && key == when (work) { FileWork.Open -> Key.O; FileWork.Save -> Key.S; FileWork.Directory -> Key.C } -> confirm()
            arrows && key == Key.DirectionLeft || command && key == Key.LeftBracket -> browser.back()
            arrows && key == Key.DirectionRight || command && key == Key.RightBracket -> browser.forward()
            arrows && key == Key.DirectionUp -> browser.up()
            arrows && key == Key.DirectionDown -> browser.shown.getOrNull(browser.cursor)?.takeIf { it.directory }?.let(::open)
            free && (alt && key == Key.MoveHome || command && shift && key == Key.H) -> go(Usual.Home)
            free && command && shift && key == Key.D -> go(Usual.Desktop)
            free && command && shift && key == Key.O -> go(Usual.Documents)
            free && command && shift && key == Key.L -> go(Usual.Downloads)
            (ctrl || command) && shift && key == Key.N -> make()
            ctrl && key == Key.H || command && shift && key == Key.Period -> browser.showHidden = !browser.showHidden
            key == Key.F5 -> later(browser::read)
            key == Key.F2 && free -> renaming = browser.shown.getOrNull(browser.cursor)?.path
            on == PickerPart.Button -> return false
            on == PickerPart.Places -> return placed(event, places)
            on == PickerPart.Name -> if (enter) confirm() else return false
            // Something copied to be found by its letters is left to the field.
            (ctrl || command) && key == Key.V -> return false.also { later { disk.copied()?.let { path -> browser.search(""); reveal(path) } } }
            ctrl && key == Key.A && !typing && browser.many -> browser.chooseAll()
            key == Key.DirectionDown -> browser.move(1, shift)
            key == Key.DirectionUp -> browser.move(-1, shift)
            key == Key.PageDown -> browser.move(PAGE, shift)
            key == Key.PageUp -> browser.move(-PAGE, shift)
            key == Key.MoveHome && !typing -> browser.move(-browser.shown.size, shift)
            key == Key.MoveEnd && !typing -> browser.move(browser.shown.size, shift)
            key == Key.Backspace && !typing && !ctrl -> browser.up()
            enter -> enter(browser.cursor)
            on == PickerPart.Files -> return typed(event)
            else -> return false
        }
        return true
    }

    /**
     * Whether [event] is the system's typed letter after a press that went to the search already. The search may have the keyboard
     * by the time it comes, and would take the letter twice.
     */
    fun typedAgain(event: KeyEvent): Boolean {
        val letter = pressed ?: return false
        if (event.type == KeyEventType.KeyUp) return false
        pressed = null
        return event.type == KeyEventType.Unknown && event.utf16CodePoint == letter.code
    }

    /** A letter on the files goes to the search, and the keyboard with it. */
    private fun typed(event: KeyEvent): Boolean {
        // Ctrl and Alt together type letters on many keyboards, and Option on a Mac.
        if (event.isMetaPressed || event.isCtrlPressed != event.isAltPressed && !(onMac && event.isAltPressed)) return false
        val letter = event.utf16CodePoint.takeIf { it > ' '.code && it != 127 && it < 0xE000 }?.toChar() ?: return false
        letters += letter
        pressed = letter
        part = PickerPart.Search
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

    private fun after(by: Int): PickerPart {
        val all = listOfNotNull(PickerPart.Path, PickerPart.Search, PickerPart.Places.takeIf { browser.within == null }, PickerPart.Files, PickerPart.Name.takeIf { work == FileWork.Save })
        return all[(all.indexOf(if (on == PickerPart.Button) PickerPart.Files else on) + by).mod(all.size)]
    }
}

/** Keeps [Picking.on] while the keyboard is in [part], and gives it to [requester] when it is asked for there. */
@Composable
private fun Modifier.part(picking: Picking, part: PickerPart, requester: FocusRequester, onTaken: () -> Unit = {}): Modifier {
    LaunchedEffect(picking.part) {
        if (picking.part != part) return@LaunchedEffect
        requester.requestFocus()
        onTaken()
        picking.part = null
    }
    return onFocusChanged { if (it.hasFocus) picking.on = part else if (picking.on == part) picking.on = PickerPart.Button }
}

/** A press of the pointer on what this holds does its work and leaves the keyboard to the files. Tab still stops at it. */
private fun Modifier.leavesToFiles(picking: Picking) = leavesKeyboard().givesFiles { picking.part = PickerPart.Files }

/** A press in this gives the files the keyboard. */
private fun Modifier.givesFiles(give: () -> Unit) = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            // The mouse's own back and forward are used by now.
            if (event.type == PointerEventType.Press && event.changes.none { it.isConsumed }) give()
        }
    }
}

@Composable
private fun Tools(picking: Picking, browser: FileBrowser, disk: Disk) {
    val words = Ditto.words
    val search = remember { FocusRequester() }
    val typing = rememberTyping()
    // What is typed goes too where the search is emptied, as by Escape or on opening a directory.
    LaunchedEffect(browser.query) { if (browser.query.isEmpty()) typing.clear() }
    fun keys(mac: String, others: String) = if (onMac) listOf("⌘", mac) else listOf("Alt", others)
    val leaves = Modifier.leavesToFiles(picking)
    val ways: @Composable () -> Unit = {
        IconButton(DittoIcons.ArrowBack, words.back, browser::back, leaves, keys = keys("[", "←"), enabled = browser.canGoBack, why = words.nothingBack)
        IconButton(DittoIcons.ArrowForward, words.forward, browser::forward, leaves, keys = keys("]", "→"), enabled = browser.canGoForward, why = words.nothingForward)
        IconButton(DittoIcons.ArrowUpward, words.upDirectory, browser::up, leaves, keys = keys("↑", "↑"), enabled = browser.canGoUp, why = words.atTheTop)
    }
    val finds: @Composable (Modifier) -> Unit = { where ->
        Box(where.focusRequester(search).focusGroup().part(picking, PickerPart.Search, search) {
            if (picking.letters.isNotEmpty()) typing.replace(browser.query + picking.letters)
            picking.letters = ""
        }) {
            SearchField(typing, browser.query, browser::search, words.searchDirectory, Modifier.fillMaxWidth())
        }
    }
    val does: @Composable () -> Unit = {
        IconButton(DittoIcons.CreateNewFolder, words.newDirectory, picking::make, leaves, keys = if (onMac) listOf("⇧", "⌘", "N") else listOf("Ctrl", "Shift", "N"), enabled = browser.directory != null, why = words.openADrive)
        IconButton(
            if (browser.showHidden) DittoIcons.Visibility else DittoIcons.VisibilityOff, if (browser.showHidden) words.hideHiddenFiles else words.showHiddenFiles, { browser.showHidden = !browser.showHidden }, leaves,
            keys = if (onMac) listOf("⇧", "⌘", ".") else listOf("Ctrl", "H"), on = browser.showHidden,
        )
        IconButton(DittoIcons.Refresh, words.readAgain, { picking.later(browser::read) }, leaves, keys = listOf("F5"))
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 10.dp)) {
        val row = Modifier.fillMaxWidth().heightIn(min = 40.dp)
        // In a narrow window the search and what stands after it go under the path, which would have no room beside them.
        if (maxWidth < Ditto.sizes.control * 6 + FIND + LEAST_PATH + 6.dp * 7) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(row, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                ways()
                PathLine(picking, browser, disk, Modifier.weight(1f))
            }
            Row(row, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                finds(Modifier.weight(1f))
                does()
            }
        } else Row(row, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            ways()
            PathLine(picking, browser, disk, Modifier.weight(1f))
            finds(Modifier.width(FIND))
            does()
        }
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
            ringOf(false, typing.focused, pointed), Modifier.fillMaxWidth().hoverable(source).asksMenuAround(typing),
            lead = { Icon(DittoIcons.Folder, null, size = Ditto.fieldIcon, tint = Ditto.colors.onSurfaceVariant) },
        ) {
            Box(Modifier.weight(1f)) {
                TypedText(
                    typing, here.orEmpty(), Ditto.words.directoryOrFile, { text ->
                        picking.later { browser.typed(text)?.let { if (picking.work == FileWork.Open) picking.pick(listOf(it)) else picking.reveal(it) } }
                        picking.part = PickerPart.Files
                    }, Modifier.fillMaxWidth().alpha(if (typing.focused) 1f else 0f).part(picking, PickerPart.Path, typing.requester) { typing.select(Chosen.All) },
                    placeholder = Ditto.words.directoryOrFile, chosenByPress = true,
                    onKey = { event ->
                        when {
                            offered.keyed(event) -> true
                            event.type != KeyEventType.KeyDown || event.key != Key.Escape -> false
                            else -> {
                                typing.revert()
                                picking.part = PickerPart.Files
                                true
                            }
                        }
                    },
                )
                if (!typing.focused) Row(Modifier.horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
                    if (steps.isEmpty()) Text(Ditto.words.thisComputer, style = Ditto.fieldText.copy(fontWeight = FontWeight.SemiBold))
                    steps.forEachIndexed { at, step ->
                        val last = at == steps.lastIndex
                        if (at > 0 && !disk.name(steps[at - 1]).endsWith('/')) Text("/", Modifier.padding(horizontal = 2.dp), Ditto.fieldText, color = Ditto.colors.onSurfaceVariant)
                        Text(
                            disk.name(step), (if (last) Modifier else Modifier.leavesToFiles(picking).pressable(RoundedCornerShape(4.dp)) { browser.go(step) }).padding(horizontal = 2.dp),
                            if (last) Ditto.fieldText.copy(fontWeight = FontWeight.SemiBold) else Ditto.fieldText, if (last) Ditto.ink else Ditto.colors.onSurfaceVariant,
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
    browser.shown.filter { it.directory && it.target == null && it.path.startsWith(disk.resolve(browser.directory, text) ?: return emptyList(), ignoreCase = true) }.take(8).map { Suggestion(it.path, icon = DittoIcons.Folder) }

@Composable
private fun Places(places: List<FilePlace>, browser: FileBrowser, picking: Picking, disk: Disk, modifier: Modifier) {
    // The nearest one that the directory open is in.
    val inside = remember(places, browser.directory) { generateSequence(browser.directory) { disk.parent(it) }.firstOrNull { at -> places.any { it.path == at } } }
    val keys = remember { FocusRequester() }
    ScrollColumn(modifier.part(picking, PickerPart.Places, keys) { if (picking.place < 0) picking.place = places.indexOfFirst { it.path == inside }.coerceAtLeast(0) }.focusRequester(keys).focusable()) {
        Column(Modifier.leavesToFiles(picking).fillMaxWidth().padding(start = 14.dp, end = 8.dp, bottom = 4.dp), Arrangement.spacedBy(1.dp)) {
            places.forEachIndexed { at, place ->
                if (at == 0 || places[at - 1].group != place.group) Text(
                    place.group, Modifier.padding(start = 8.dp, top = if (at == 0) 14.dp else 15.dp, bottom = 7.dp), Ditto.type.caption.copy(fontWeight = FontWeight.SemiBold), Ditto.colors.onSurfaceVariant,
                )
                val here = place.path == inside
                val shape = RoundedCornerShape(Ditto.sizes.fieldRadius)
                Row(
                    Modifier.fillMaxWidth().then(if (picking.on == PickerPart.Places && picking.place == at) Modifier.insideLine(1.dp, Ditto.colors.primary, shape) else Modifier)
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
    LaunchedEffect(unread) { for (path in unread) inside[path] = runCatching { disk.list(path) }.getOrDefault(emptyList()).filter { it.directory && it.target == null && !it.hidden }.sortedWith { a, b -> compareNames(a.name, b.name) } }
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
    }, modifier.padding(start = 14.dp, end = 8.dp, top = 8.dp), onOpen = { path, now -> open[path] = now })
}

@Composable
private fun Rows(picking: Picking, browser: FileBrowser, disk: Disk, modifier: Modifier) {
    val rows = browser.shown
    // Each directory begins at its top.
    val list = remember(browser.directory) { LazyListState() }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    LaunchedEffect(browser.cursor, rows) {
        list.keepSeen(browser.cursor)
    }
    Column(modifier) {
        TabularHead(Modifier.leavesToFiles(picking).padding(start = 8.dp, end = 14.dp, top = 8.dp)) {
            Head(browser, FileOrder.Name, Ditto.words.name, Modifier.weight(1f))
            Head(browser, FileOrder.Modified, Ditto.words.modified, Modifier.width(DATE))
            Head(browser, FileOrder.Size, Ditto.words.size, Modifier.width(SIZE), end = true)
        }
        val under = remember { arrayOf<Int?>(null) }
        val keys = remember { FocusRequester() }
        val clipboard = LocalClipboardManager.current
        val words = Ditto.words
        ContextMenu({ picking.offered(under[0], words) { clipboard.setText(AnnotatedString(it)) } }, Modifier.weight(1f).fillMaxWidth().pointerInput(list) {
            // Which row a press falls on, before the menu asks.
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val y = event.changes.first().position.y
                    if (event.type != PointerEventType.Press) continue
                    under[0] = list.layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size }?.index
                    // Not from the name being typed there.
                    val named = picking.renaming != null && under[0]?.let(browser.shown::getOrNull)?.path == picking.renaming
                    if (!named && event.changes.none { it.isConsumed }) picking.part = PickerPart.Files
                }
            }
        }) { Box(Modifier.fillMaxSize().hoverable(source)) {
            LazyColumn(
                Modifier.part(picking, PickerPart.Files, keys) { picking.letters = "" }.focusRequester(keys).focusable().fillMaxSize().padding(start = 8.dp, end = 14.dp).picksByDrag(list, isRow = { true }, onStart = picking::clear, onTouch = picking::touched), list,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(rows, { _, entry -> entry.path }) { at, entry -> FileRow(picking, browser, disk, entry, at, at == rows.lastIndex) }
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
                browser.entries.any { !it.hidden } -> browser.kind?.takeIf { !it.isProject }?.let { kind -> Ditto.words.noneOfThatKind(kind.endings.joinToString(", ")) }
                else -> Ditto.words.onlyHiddenFiles
            }
            if (says != null) Text(says, Modifier.align(Alignment.Center).padding(24.dp), color = Ditto.colors.onSurfaceVariant, lines = 3)
            if (problem != null) NoticeBar(problem, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 8.dp, end = 14.dp), Tone.Warning, inPanel = true, onClose = { browser.problem = null })
        } }
    }
}

@Composable
private fun Head(browser: FileBrowser, by: FileOrder, name: String, modifier: Modifier, end: Boolean = false): Unit =
    TabularName(name, browser.order == by, browser.descending, modifier, end) { browser.sort(by) }

@Composable
private fun FileRow(picking: Picking, browser: FileBrowser, disk: Disk, entry: FileEntry, at: Int, last: Boolean) {
    val row by rememberUpdatedState(at)
    val chosen = entry.path in browser.chosen
    TabularRow(
        chosen, browser.cursor == at, at == 0, last, pickable = picking.work != FileWork.Directory || entry.directory, { adds, runs -> picking.press(row, adds, runs) }, { picking.enter(row) },
    ) { ink, quiet ->
        val facts = Ditto.type.body.copy(fontFeatureSettings = "tnum")
        Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Icon(
                entry.icon ?: if (entry.directory) if (browser.directory == null) DittoIcons.HardDrive else DittoIcons.Folder else DittoIcons.Description, null, size = if (Ditto.touch) 24.dp else 18.dp,
                tint = if (entry.directory) Ditto.colors.primary else Ditto.colors.onSurfaceVariant,
            )
            if (picking.renaming == entry.path) {
                var typed by remember { mutableStateOf<String?>(null) }
                InlineEditor(entry.name, { typed = it }, { end ->
                    picking.renaming = null
                    typed?.let { name -> picking.later { browser.rename(entry.path, name) } }
                    if (end != NameEnd.Away) picking.part = PickerPart.Files
                }, Modifier.weight(1f), file = !entry.directory && entry.target == null, check = { name -> disk.refuses(name.trim())?.let { Refusal(it) } })
            } else Text(entry.name, Modifier.weight(1f), color = if (entry.hidden && !chosen) quiet else ink)
        }
        Text(entry.modified?.let(disk::written).orEmpty(), Modifier.width(DATE), facts, quiet)
        Text(if (entry.directory) "" else entry.size?.let(::fileSize).orEmpty(), Modifier.width(SIZE), facts, quiet, align = TextAlign.End)
    }
}

/** The name to save as, and the ending it is given where it has none. */
@Composable
private fun NameField(picking: Picking, browser: FileBrowser, typing: Typing, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    // Asked again as the field is entered: it has no text yet where it is first drawn.
    fun added() = browser.kind?.takeIf { !it.has(typing.field.text) && browser.other(typing.field.text) == null }?.endings?.firstOrNull()
    val ending = added()
    FieldFrame(ringOf(false, typing.focused, pointed), modifier.asksMenuAround(typing), trail = { if (ending != null) Text(ending, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant) }) {
        TypedText(
            typing, picking.name, Ditto.words.fileName, picking::named, Modifier.weight(1f).part(picking, PickerPart.Name, typing.requester) { typing.select(if (added() == null) Chosen.NameWithoutEnding else Chosen.All) },
            onDraft = { if (it != null && it != picking.name) picking.named(it) }, placeholder = Ditto.words.nameTheFile, source = source,
        )
    }
}

@Composable
private fun Kinds(picking: Picking, browser: FileBrowser) {
    val projects = browser.kinds.any { it.isProject }
    val options: List<Option<FileKind?>> = browser.kinds.map { kind -> Option<FileKind?>(kind, kind.whole(one = projects)).apply { tip = kind.about } } + if (projects) emptyList() else listOf(Option<FileKind?>(null, Ditto.words.allFiles))
    SelectField(options, browser.kind, picking::ofKind, Ditto.words.allFiles, Modifier.leavesToFiles(picking).width(220.dp))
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

/** [name] without the ending its kind puts back. Any other it has is its own, and stays. */
private fun bareName(name: String, browser: FileBrowser) = browser.kind?.endings?.firstOrNull()?.let(name::removeSuffix) ?: name

/** How large a file is, as a person reads it: “14 kB”. */
public fun fileSize(bytes: Long): String = when {
    bytes < 1000 -> "$bytes B"
    bytes < 1_000_000 -> "${(bytes + 999) / 1000} kB"
    bytes < 1_000_000_000 -> "${writtenNumber(bytes / 1e6, 1)} MB"
    else -> "${writtenNumber(bytes / 1e9, 1)} GB"
}

private val DATE = 112.dp
private val FIND = 200.dp
private val LEAST_PATH = 160.dp
private val SIZE = 72.dp

/** How many rows Page Up and Page Down go. */
private const val PAGE = 12

/** How long a directory is read before that is said, in milliseconds. */
private const val SLOW = 150L
