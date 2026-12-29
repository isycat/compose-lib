package com.isycat.compose.ditto

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * On the web a class' `$stable` is 0 until something at the top level of its file has been read, and 8 from then on: a page
 * that composes such a class across that moment stops with a ClassCastException. The JVM's classes tell which ones it can
 * happen to: a public class that isn't stable, in a file that sets something as it is first used.
 */
class StableOnWebTest {
    @Test
    fun noPublicClassChangesItsStabilityAsItsFileIsFirstUsed() {
        val directory = File(Tool::class.java.protectionDomain.codeSource.location.toURI())
        val classes = directory.walk().filter { it.extension == "class" && '$' !in it.name }.toList()
        assertTrue(classes.size > 100, "the module's classes in $directory")
        val texts = classes.associateWith { it.readText(Charsets.ISO_8859_1) }
        // Which file a class comes from, by its package's directory, and the files with something to set.
        fun source(file: File) = SOURCE.find(texts.getValue(file))?.let { file.resolveSibling(it.value) }
        val sets = classes.filter { it.name.endsWith("Kt.class") && "<clinit>" in texts.getValue(it) }.mapNotNullTo(HashSet(), ::source)
        assertTrue(sets.size > 10, "files that set something: $sets")
        // An internal class is public to the JVM, so the sources tell which are: other modules alone ask for `$stable` this way.
        val shown = File("src/commonMain/kotlin").walk().filter { it.extension == "kt" }
            .flatMap { file -> PUBLIC.findAll(file.readText()).map { it.groupValues[1] } }.toSet()
        val changing = classes.filter { !it.name.endsWith("Kt.class") && source(it) in sets }.mapNotNull { file ->
            val type = Class.forName(file.relativeTo(directory).path.removeSuffix(".class").replace(File.separatorChar, '.'))
            type.simpleName.takeIf { it in shown && type.declaredFields.find { it.name == "\$stable" }?.getInt(null) == 8 }
        }
        assertEquals(emptyList(), changing.sorted(), "mark these @Stable or @Immutable, or move what their files set to another file")
    }

    private companion object {
        val PUBLIC = Regex("""(?m)^(?:@.* )?public (?:[a-z]+ )*class (\w+)""")
        val SOURCE = Regex("""\w+\.kt(?=\W)""")
    }
}
