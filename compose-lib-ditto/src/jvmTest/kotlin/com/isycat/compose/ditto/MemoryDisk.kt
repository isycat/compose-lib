package com.isycat.compose.ditto


/** A disk that is only a list of paths: directories end in a slash. */
class MemoryDisk(vararg paths: String) : Disk {
    val paths = paths.toMutableList()
    var clipboard: String? = null

    /** When each file changed, as it is written. */
    var dates = emptyMap<String, String>()
    var sizes = emptyMap<String, Long>()

    /** Where the shortcuts among the paths lead, a directory's ending in `/`. */
    var targets = emptyMap<String, String>()

    private fun entryOf(path: String): FileEntry {
        val bare = path.trimEnd('/')
        val name = name(bare)
        val at = dates.keys.indexOf(name)
        val icon = if (name.endsWith(".step")) DittoIcons.ViewInAr else null
        targets[path]?.let { return FileEntry(bare, name.removeSuffix(".lnk"), it.endsWith("/"), null, null, false, null, it.trimEnd('/')) }
        return FileEntry(bare, name, path.endsWith("/"), sizes[name], at.takeIf { it >= 0 }?.toLong(), name.startsWith("."), icon)
    }

    override suspend fun list(directory: String?) = paths.filter { parent(it.trimEnd('/')) == directory }.map(::entryOf)
    override suspend fun entry(path: String) = paths.firstOrNull { it.trimEnd('/') == path }?.let(::entryOf)
    override suspend fun places() = listOf(
        FilePlace("Home", "/home", DittoIcons.Home, "Places", Usual.Home), FilePlace("Desktop", "/home/Desktop", DittoIcons.DesktopWindows, "Places", Usual.Desktop),
        FilePlace("Documents", "/home/Documents", DittoIcons.Description, "Places", Usual.Documents), FilePlace("Downloads", "/home/Downloads", DittoIcons.Download, "Places", Usual.Downloads),
        FilePlace("parts", "/home/parts", DittoIcons.Folder, "Project"), FilePlace("print queue", "/home/print queue", DittoIcons.Folder, "Project"),
        FilePlace("Workshop (D:)", "/d", DittoIcons.HardDrive, "Drives"),
    )

    override suspend fun make(directory: String, name: String) = "$directory/$name".also { paths += "$it/" }
    override suspend fun rename(path: String, name: String): String {
        val to = parent(path) + "/" + name
        if (entry(to) != null) error("$name is already there")
        paths.replaceAll { if (it.trimEnd('/') == path) to + it.removePrefix(path) else it }
        return to
    }

    override fun parent(path: String) = path.substringBeforeLast('/').ifEmpty { null }
    override fun name(path: String) = path.substringAfterLast('/')
    override fun resolve(directory: String?, typed: String) = (if (typed.startsWith("/")) typed else "${directory.orEmpty()}/$typed").trimEnd('/')
    override fun refuses(name: String) = if (':' in name) "A name can't hold :" else null
    override suspend fun copied() = clipboard
    override fun written(modified: Long) = dates.values.elementAt(modified.toInt())
}
