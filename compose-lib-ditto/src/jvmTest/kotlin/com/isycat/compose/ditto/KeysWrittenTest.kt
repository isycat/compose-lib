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
        for (keys in listOf("P", "Ctrl+Shift+S", "Ctrl+K Ctrl+S", "⇧⌘S", "Ctrl++", "Page Up", "F2", "Entf", "2")) assertTrue(areKeys(capsOf(keys)), keys)
        for (words in listOf("", "18 styles", "1920 × 1080", "× 1", "@ella", "coordinator")) assertFalse(areKeys(capsOf(words)), words)
    }
}
