package com.isycat.compose.ditto

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.coroutines.cancellation.CancellationException

/**
 * A file or a directory, by its [path]. [size] is in bytes and [modified] in milliseconds since 1970; null is not known.
 *
 * A shortcut, a file that only says where another is (Windows' `.lnk`, a Mac's alias), has that one's path as its [target], and is a
 * [directory] where that is one. The picker opens and gives the target, and goes by its ending; a shortcut whose target is gone is
 * listed all the same, and says so as it is opened. A link that the system itself follows is no shortcut: it is what it leads to.
 */
public class FileEntry(
    public val path: String,
    public val name: String,
    public val directory: Boolean,
    public val size: Long?,
    public val modified: Long?,
    public val hidden: Boolean,
    /** In place of what its kind has. */
    public val icon: ImageVector?,
    public val target: String?,
) {
    public constructor(path: String, name: String, directory: Boolean, size: Long? = null, modified: Long? = null, hidden: Boolean = false, icon: ImageVector? = null) :
        this(path, name, directory, size, modified, hidden, icon, null)

    /** Where opening it goes. */
    internal val leads get() = target ?: path
}

/** The directories that a system's own dialog has keys for. */
public enum class Usual { Home, Desktop, Documents, Downloads }

/** A directory to go straight to, under the heading [group]: “Places”, “Project”, “Drives”. The [usual] ones have keys too. */
public class FilePlace(public val name: String, public val path: String, public val icon: ImageVector, public val group: String, public val usual: Usual? = null)

/**
 * The files a [FilePicker] shows, as the program's system has them. Paths are whole and normal, so that one place has one path.
 * Everything that looks at the disk suspends, off the interface's thread; what it throws says why in its message.
 */
public interface Disk {
    /** What is in [directory], in any order, or the drives for null. */
    public suspend fun list(directory: String?): List<FileEntry>

    /** What is at [path], or null where nothing is. */
    public suspend fun entry(path: String): FileEntry?
    public suspend fun places(): List<FilePlace>

    /** Makes a directory called [name], and gives its path. */
    public suspend fun make(directory: String, name: String): String

    /** Gives [path] another [name], and gives what its path is then. */
    public suspend fun rename(path: String, name: String): String

    /** The directory [path] is in, or null for a drive. */
    public fun parent(path: String): String?
    public fun name(path: String): String

    /** What [typed] means in [directory], where it is no whole path itself; null where it can be no path. */
    public fun resolve(directory: String?, typed: String): String?

    /** Why nothing may be called [name], or null where it may. */
    public fun refuses(name: String): String?

    /** The path that was copied, as a file from the file manager is; null where no path was. */
    public suspend fun copied(): String? = null

    /** How a moment is written, in the person's own time. */
    public fun written(modified: Long): String
}

/**
 * A kind of file: [name] says it, “STEP files”, and [endings] are what its files end in, `.step` first. One with no endings is
 * a project's directory, “Project directory (for git)”, for a document that can be saved as one file or as a project: the picker
 * then gives the path of the new directory, which the program makes. [about] is said as the pointer rests on it in the list.
 *
 * A project can be saved [intoEmpty] directories that are there already, as one just cloned: those that hold nothing, or only
 * git's own files, a readme and a licence. The program leaves those as they are. Any other directory opens instead.
 */
@Stable
public class FileKind(public val name: String, public val endings: List<String>, public val about: String, public val intoEmpty: Boolean) {
    public constructor(name: String, endings: List<String>, about: String) : this(name, endings, about, false)

    public constructor(name: String, endings: List<String>) : this(name, endings, "")

    /** Its name in the list. Beside a project's directory a kind is one file, not all that end so. */
    internal fun whole(one: Boolean) = if (isProject) name else "$name (${endings.joinToString(", ") { if (one) it else "*$it" }})"
    /** Whether a directory that is there already, and holds the [files] and [directories] named, takes a project of this kind. */
    public fun takes(files: List<String>, directories: List<String>): Boolean =
        isProject && intoEmpty && directories.all { it == ".git" } && files.all { it in GITS || it.substringBefore('.').lowercase() in SAID }

    internal val isProject get() = endings.isEmpty()
    internal fun has(file: String) = endings.any { file.endsWith(it, ignoreCase = true) }
}

/** What git itself keeps beside a project's files; `.git` is a file in a submodule. */
private val GITS = setOf(".git", ".gitignore", ".gitattributes", ".gitmodules", ".gitkeep")

/** What a repository is begun with, whatever its ending. */
private val SAID = setOf("readme", "license", "licence", "copying")

public enum class FileOrder { Name, Modified, Size }

/**
 * Where a [FilePicker] is and what it has chosen, apart from how it looks: the [directory] open, null being the drives,
 * what [shown] of it the search, the kind and the hidden files let through, and the way back and forward. Kept [within] a
 * directory, nothing outside that opens.
 */
@Stable
public class FileBrowser(
    private val disk: Disk,
    start: String?,
    public val kinds: List<FileKind> = emptyList(),
    public val many: Boolean = false,
    public val within: String? = null,
    private val words: DittoWords = DittoWords(),
) {
    public var directory: String? by mutableStateOf(start)
        private set
    internal var entries by mutableStateOf<List<FileEntry>>(emptyList())
        private set

    /** Whether the directory is being read. */
    public var reading: Boolean by mutableStateOf(false)
        private set

    /** Why something could not be read, made, named or found. */
    public var problem: String? by mutableStateOf(null)
        internal set
    public var query: String by mutableStateOf("")
        private set

    /** Which files show; null has all of them. */
    public var kind: FileKind? by mutableStateOf(kinds.firstOrNull())
    public var showHidden: Boolean by mutableStateOf(false)
    public var order: FileOrder by mutableStateOf(FileOrder.Name)
        private set
    public var descending: Boolean by mutableStateOf(false)
        private set

    /** Directories first, whatever they are sorted by, and by name where they have nothing else to be sorted by. */
    public val shown: List<FileEntry> by derivedStateOf {
        val byName = Comparator<FileEntry> { a, b -> compareNames(a.name, b.name) }
        val by = when (order) {
            FileOrder.Name -> byName
            FileOrder.Modified -> compareBy<FileEntry> { it.modified ?: 0 }.then(byName)
            FileOrder.Size -> compareBy<FileEntry> { it.size ?: 0 }.then(byName)
        }.let { if (descending) it.reversed() else it }
        val (directories, files) = entries.filter { (showHidden || !it.hidden) && (it.directory || kind?.has(it.leads) != false) && it.name.contains(query.trim(), ignoreCase = true) }.partition { it.directory }
        directories.sortedWith(if (order == FileOrder.Size) byName else by) + files.sortedWith(by)
    }

    /** The paths of what is chosen. */
    public var chosen: Set<String> by mutableStateOf(emptySet())
        private set

    // By their paths: sorting or searching moves rows, but not which row the keys are on.
    private var at by mutableStateOf<String?>(null)
    private var from: String? = null

    /** The row the keys are on, as its place in [shown]; -1 is none. */
    internal val cursor: Int by derivedStateOf { shown.indexOfFirst { it.path == at } }
    internal val files get() = shown.filter { !it.directory && it.path in chosen }

    /** The directory chosen, or null where none is. */
    internal val chosenDirectory get() = shown.firstOrNull { it.directory && it.path in chosen }

    private val before = mutableStateListOf<String?>()
    private val after = mutableStateListOf<String?>()
    internal val canGoBack get() = before.isNotEmpty()
    internal val canGoForward get() = after.isNotEmpty()
    internal val canGoUp get() = directory != null && directory != within

    /** What is chosen once the directory now opening has been read. */
    private var awaited: String? = null

    internal fun holds(path: String?): Boolean = within == null || generateSequence(path) { disk.parent(it) }.any { it == within }

    public fun go(to: String?) {
        if (to == directory || !holds(to)) return
        before += directory
        after.clear()
        show(to)
    }

    /** To the directory open before this one, with this one chosen where it is there. */
    internal fun back() {
        if (before.isEmpty()) return
        val left = directory
        after += left
        show(before.removeAt(before.lastIndex))
        awaited = left
    }

    internal fun forward() {
        if (after.isEmpty()) return
        val left = directory
        before += left
        show(after.removeAt(after.lastIndex))
        awaited = left
    }

    /** To the directory that this one is in, with this one chosen there. */
    internal fun up() {
        if (!canGoUp) return
        val left = directory
        go(left?.let(disk::parent))
        awaited = left
    }

    private fun show(to: String?) {
        directory = to
        entries = emptyList()
        choose(emptySet())
        query = ""
        problem = null
        awaited = null
    }

    internal fun choose(what: Set<String>, on: String? = null) {
        chosen = what
        at = on
        from = on
    }

    /** Reads the directory; what is chosen stays so where it is still there. */
    internal suspend fun read() {
        val here = directory
        reading = true
        val found = runCatching { disk.list(here) }
        found.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        if (here != directory) return
        reading = false
        found.onSuccess { rows ->
            entries = rows
            problem = null
            val there = rows.map { it.path }.toSet()
            chosen = chosen.intersect(there)
            if (at !in there) at = null
            // A directory come out of may have been gone into by its shortcut here.
            awaited?.let { path -> path.takeIf { it in there } ?: rows.firstOrNull { it.target == path }?.path }?.let { choose(setOf(it), it) }
            awaited = null
        }.onFailure {
            entries = emptyList()
            problem = words.cannotRead(here?.let(disk::name), it.message.orEmpty())
        }
    }

    /** Narrows the rows, with the first chosen, so that Enter takes it. */
    internal fun search(text: String) {
        if (text == query) return
        query = text
        if (text.isBlank()) choose(emptySet()) else shown.firstOrNull().let { choose(setOfNotNull(it?.path), it?.path) }
    }

    internal fun sort(by: FileOrder) {
        descending = if (order == by) !descending else by != FileOrder.Name
        order = by
    }

    internal fun press(row: Int, adds: Boolean = false, runs: Boolean = false) {
        val path = shown.getOrNull(row)?.path ?: return
        val first = shown.indexOfFirst { it.path == from }
        when {
            many && runs && first >= 0 -> {
                chosen = shown.subList(minOf(first, row), maxOf(first, row) + 1).map { it.path }.toSet()
                at = path
            }
            many && adds -> choose(if (path in chosen) chosen - path else chosen + path, path)
            else -> choose(setOf(path), path)
        }
    }

    internal fun move(by: Int, runs: Boolean = false) {
        if (shown.isEmpty()) return
        press(if (cursor < 0) (if (by > 0) 0 else shown.lastIndex) else (cursor + by).coerceIn(shown.indices), runs = runs)
    }

    internal fun chooseAll() {
        if (many) chosen = shown.filter { !it.directory }.map { it.path }.toSet()
    }

    /**
     * The paths [entries] lead to, those of shortcuts looked for first; null says why in [problem]. Where a shortcut turns out to
     * lead to a directory, that opens instead.
     */
    internal suspend fun led(entries: List<FileEntry>): List<String>? = entries.map { led(it) ?: return null }

    internal suspend fun led(entry: FileEntry): String? {
        val target = entry.target ?: return entry.path
        val from = directory
        val there = there(target)
        // Looking for it can take a while, as on a network, and the person may be elsewhere by then.
        if (there == null || from != directory) return null
        return if (there.directory) null.also { go(target) } else target
    }

    /** Whether what a shortcut leads to is still at [path]; says so in [problem] where it isn't. */
    internal suspend fun isThere(path: String): Boolean = there(path) != null

    /** What is at [path], or null, which says why in [problem]. */
    private suspend fun there(path: String): FileEntry? {
        if (!holds(path)) return null.also { problem = words.isOutside(path, disk.name(within!!)) }
        return runCatching { disk.entry(path) }.getOrNull() ?: null.also { problem = words.nothingAt(path) }
    }

    /** Goes to [path]: a directory opens, and a file is chosen in its own. Gives the file. */
    internal suspend fun reveal(path: String): FileEntry? {
        val entry = there(path) ?: return null
        if (entry.target != null) return led(entry)?.let { reveal(it) }
        if (entry.directory) return null.also { go(path) }
        val here = disk.parent(path) == directory
        // Elsewhere, the picker reads the directory as it opens.
        if (!here) go(disk.parent(path))
        awaited = path
        if (here) read()
        return entry
    }

    /** What was typed as a path: a directory opens, and a file is given. */
    internal suspend fun typed(text: String): String? {
        val path = disk.resolve(directory, bare(text)) ?: return null.also { problem = words.noPath(text) }
        val entry = there(path) ?: return null
        if (entry.target != null) return led(entry)
        if (entry.directory) go(path) else return path
        return null
    }

    /** The one of the [kinds] whose ending [file] has, where that is not the one chosen: typing its ending chooses it. */
    internal fun other(file: String): FileKind? = kind?.takeIf { !it.isProject && !it.has(file) }?.let { kinds.firstOrNull { other -> other.has(file) } }

    /**
     * Where a file called [name] is saved, with the ending of its [kind] where it has none of them; null says why in [problem]. With the
     * ending of another of the [kinds], it is saved as that one.
     */
    internal suspend fun target(name: String): String? {
        val typed = bare(name)
        if (typed.isEmpty()) return null
        val path = disk.resolve(directory, typed) ?: return null.also { problem = disk.refuses(typed) ?: words.noPath(typed) }
        if (!holds(path)) return null.also { problem = words.isOutside(path, disk.name(within!!)) }
        // A directory typed is opened, as every system's own dialog does, unless a project may be saved into it.
        runCatching { disk.entry(path) }.getOrNull()?.takeIf { it.directory }?.let { return if (it.target == null && takes(path)) path else null.also { _ -> led(it)?.let(::go) } }
        disk.refuses(disk.name(path))?.let { return null.also { _ -> problem = it } }
        val parent = disk.parent(path)
        if (parent == null || runCatching { disk.entry(parent) }.getOrNull()?.directory != true) return null.also { problem = words.nothingAt(parent ?: path) }
        other(path)?.let { kind = it }
        val ending = kind?.takeIf { !it.has(path) }?.endings?.firstOrNull() ?: return path
        return disk.resolve(parent, disk.name(path) + ending)
    }

    /** Whether what is chosen to save as goes into the directory at [path], which is there already. */
    internal suspend fun takes(path: String): Boolean {
        val kind = kind?.takeIf { it.isProject && it.intoEmpty } ?: return false
        if (runCatching { disk.entry(path) }.getOrNull()?.directory != true) return false
        val (directories, files) = runCatching { disk.list(path) }.getOrNull()?.partition { it.directory } ?: return false
        return kind.takes(files.map { it.name }, directories.map { it.name })
    }

    internal suspend fun exists(path: String): Boolean = runCatching { disk.entry(path) }.getOrNull() != null

    /** Makes a directory with a name that is free, chooses it and gives its path. */
    internal suspend fun make(): String? {
        val here = directory ?: return null
        val taken = entries.map { it.name.lowercase() }.toSet()
        val name = generateSequence(1) { it + 1 }.map { if (it == 1) words.newDirectory else "${words.newDirectory} $it" }.first { it.lowercase() !in taken }
        return changes { disk.make(here, name) }
    }

    /** Gives what is at [path] another name; whether it could be. */
    internal suspend fun rename(path: String, name: String): Boolean {
        val typed = name.trim()
        if (typed == disk.name(path)) return true
        disk.refuses(typed)?.let { return false.also { _ -> problem = it } }
        return changes { disk.rename(path, typed) } != null
    }

    private suspend fun changes(what: suspend () -> String): String? {
        val done = runCatching { what() }
        done.exceptionOrNull()?.let {
            if (it is CancellationException) throw it
            problem = it.message
        }
        return done.getOrNull()?.also {
            awaited = it
            read()
        }
    }

    private fun bare(text: String) = text.trim().removeSurrounding("\"")
}

/** Puts names in the order a person would: whatever their case, and 2 before 10. */
internal fun compareNames(a: String, b: String): Int {
    var i = 0
    var j = 0
    while (i < a.length && j < b.length) {
        if (a[i].isDigit() && b[j].isDigit()) {
            val x = a.substring(i).takeWhile { it.isDigit() }
            val y = b.substring(j).takeWhile { it.isDigit() }
            val (m, n) = x.trimStart('0') to y.trimStart('0')
            val by = if (m.length != n.length) m.length - n.length else m.compareTo(n)
            if (by != 0) return by
            i += x.length
            j += y.length
        } else {
            val by = a[i].lowercaseChar().compareTo(b[j].lowercaseChar())
            if (by != 0) return by
            i++
            j++
        }
    }
    return ((a.length - i) - (b.length - j)).takeIf { it != 0 } ?: a.compareTo(b)
}
