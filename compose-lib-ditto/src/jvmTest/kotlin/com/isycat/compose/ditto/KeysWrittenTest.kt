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
    fun aTooltipsKeysAreFoundAtItsEnd() {
        assertEquals("Reload" to "Ctrl+R", keysAtEnd("Reload (Ctrl+R)"))
        assertEquals("Save" to "⌘S", keysAtEnd("Save (⌘S)"))
        assertEquals("Play" to "Space", keysAtEnd("Play  (Space)"))
        assertEquals("Rename" to "F2", keysAtEnd("Rename (F2)"))
        for (text in listOf("Mirror horizontal (U)", "Width (mm)", "Size (W + H)", "Alt + numpad (CP1252)", "Reload", "(Ctrl+R)", "Two files  (copy)")) assertEquals(text to null, keysAtEnd(text))
    }
}
