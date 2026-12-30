package com.isycat.compose.ditto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A shortcut in a menu reads as its computer writes it ([written]). */
class KeysWrittenTest {
    @Test
    fun aMacsSignsHaveNothingBetweenThem() {
        assertEquals("⇧⌘S", written(listOf("⇧", "⌘", "S")))
        assertEquals("Ctrl+Shift+S", written(listOf("Ctrl", "Shift", "S")))
        assertEquals("R", written(listOf("R")))
        assertEquals("", written(emptyList()))
    }

    @Test
    fun onlyKeysAreDrawnAsKeys() {
        for (keys in listOf("P", "Ctrl+Shift+S", "Ctrl+K Ctrl+S", "⇧⌘S", "Ctrl++", "Page Up", "Shift+double-click", "Alt+click", "G P", "F2", "Entf", "2")) assertTrue(areKeys(capsOf(keys)), keys)
        for (words in listOf("", "18 styles", "1920 × 1080", "× 1", "@ella", "coordinator")) assertFalse(areKeys(capsOf(words)), words)
    }

    @Test
    fun aShortcutOfTwoLettersHasTwoSteps() {
        assertEquals(listOf(listOf("G"), listOf("P")), capsOf("G P"))
        assertEquals(listOf(listOf("Ctrl", "V")), capsOf("Ctrl V"))
        assertEquals(listOf(listOf("Page Up")), capsOf("Page Up"))
        assertEquals(listOf(listOf("Delete")), capsOf("Delete, Backspace"))
        assertEquals(listOf(listOf("Ctrl", ",")), capsOf("Ctrl+,"))
        assertEquals(listOf(listOf("Ctrl", "Y"), listOf("Ctrl", "Shift", "Z")), capsOf("Ctrl+Y  Ctrl+Shift+Z"))
    }

    @Test
    fun shortcutsAreFoundInASentence() {
        fun marked(text: String, vararg keys: String) = keyedParts(text, keys.toList()).joinToString("") { if (it.keys) "[${it.text}]" else it.text }
        assertEquals("Reformat Code [Ctrl+Alt+L] does. The first", marked("Reformat Code (Ctrl+Alt+L) does. The first"))
        assertEquals("is for [Ctrl+S], and [⇧⌘S]", marked("is for Ctrl+S, and ⇧⌘S"))
        assertEquals("With [Alt] or [Shift] it keeps", marked("With Alt or Shift it keeps"))
        assertEquals("Shift the rows. Enter a name", marked("Shift the rows. Enter a name"))
        assertEquals("[Tab] goes on, [Shift+Tab] back; [Esc] ends", marked("Tab goes on, Shift+Tab back; Esc ends", "Tab"))
        assertEquals("[Ctrl+Alt] drag, [Ctrl++] and [F2]", marked("Ctrl+Alt drag, Ctrl++ and F2"))
        assertEquals("([Ctrl+Z] once more)", marked("(Ctrl+Z once more)"))
        for (plain in listOf("Tab", "Ctrl.txt", "Alternate", "Escape rooms", "A+B", "my-Alt-file", "RF2", "F2a", "W + H", "")) assertEquals(plain, marked(plain))
    }

    @Test
    fun aGivenNameIsNoKey() {
        fun marked(text: String) = keyedParts(text, alone = false).joinToString("") { if (it.keys) "[${it.text}]" else it.text }
        assertEquals("Delete Shift and F2? [Ctrl+Z] brings them back", marked("Delete Shift and F2? Ctrl+Z brings them back"))
        assertEquals("[⌘Z] brings Enter back", marked("⌘Z brings Enter back"))
    }

    @Test
    fun severalShortcutsAreSteps() {
        assertEquals(listOf(listOf("Ctrl", "K"), listOf("Ctrl", "S")), stepsOf(listOf("Ctrl+K", "Ctrl+S")))
        assertEquals(listOf(listOf("Ctrl", "K"), listOf("Ctrl", "S")), stepsOf(listOf("Ctrl+K Ctrl+S")))
        assertEquals(listOf(listOf("Ctrl", "K")), stepsOf(listOf("Ctrl", "K")))
        assertEquals(listOf(listOf("Ctrl", "Shift", "S")), stepsOf(listOf("Ctrl+Shift", "S")))
        assertEquals(listOf(listOf("G"), listOf("P")), stepsOf(listOf("G P")))
        assertEquals(listOf(listOf("↑", "↓")), stepsOf(listOf("↑↓")))
        assertEquals(emptyList(), stepsOf(emptyList()).flatten())
    }

    @Test
    fun aTooltipsKeysAreFoundAtItsEnd() {
        assertEquals("Reload" to "Ctrl+R", keysAtEnd("Reload (Ctrl+R)"))
        assertEquals("Save" to "⌘S", keysAtEnd("Save (⌘S)"))
        assertEquals("Play" to "Space", keysAtEnd("Play  (Space)"))
        assertEquals("Rename" to "F2", keysAtEnd("Rename (F2)"))
        for (text in listOf("Mirror horizontal (U)", "Width (mm)", "Size (W + H)", "Alt + numpad (CP1252)", "Reload", "(Ctrl+R)", "Two files  (copy)")) assertEquals(text to null, keysAtEnd(text))
    }
}
