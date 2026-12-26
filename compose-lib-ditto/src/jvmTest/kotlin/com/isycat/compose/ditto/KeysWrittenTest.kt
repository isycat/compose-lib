package com.isycat.compose.ditto

import kotlin.test.Test
import kotlin.test.assertEquals

/** A shortcut in a menu reads as its computer writes it ([written]). */
class KeysWrittenTest {
    @Test
    fun aMacsSignsHaveNothingBetweenThem() {
        assertEquals("⇧⌘S", written(listOf("⇧", "⌘", "S")))
        assertEquals("Ctrl+Shift+S", written(listOf("Ctrl", "Shift", "S")))
        assertEquals("R", written(listOf("R")))
        assertEquals("", written(emptyList()))
    }
}
