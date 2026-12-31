package com.isycat.compose.ditto

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import java.lang.ref.WeakReference
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which presses of Tab are repeats of one held down, and that no key's event is kept, with what it was typed into. */
@OptIn(InternalComposeUiApi::class)
class TabHeldTest {
    @AfterTest
    fun letGo() = TabHeld.letGo()

    private fun key(key: Key, down: Boolean = true) = KeyEvent(key, if (down) KeyEventType.KeyDown else KeyEventType.KeyUp)

    @Test
    fun aPressOfTabHeardTwiceIsNoRepeatAndTheNextOneIs() {
        val first = key(Key.Tab)
        val second = key(Key.Tab)
        assertEquals(listOf(false, false, true, true), listOf(first, first, second, second).map(TabHeld::hears))
        val up = key(Key.Tab, down = false)
        val again = key(Key.Tab)
        assertEquals(listOf(false, false, false, false), listOf(up, up, again, again).map(TabHeld::hears))
    }

    @Test
    fun anotherKeyBetweenEndsIt() {
        assertEquals(listOf(false, false, false, false), listOf(key(Key.Tab), key(Key.A), key(Key.A), key(Key.Tab)).map(TabHeld::hears))
    }

    @Test
    fun noEventIsKeptOnceItsKeyIsLetGo() {
        fun heard(code: Key): List<WeakReference<Any>> = listOf(key(code), key(code, down = false)).map { TabHeld.hears(it); WeakReference(it.nativeKeyEvent) }
        val typed = key(Key.A).let { TabHeld.hears(it); WeakReference(it.nativeKeyEvent) }
        for (event in heard(Key.Tab) + heard(Key.A) + typed) assertNull(afterCollecting(event))
    }

    private fun afterCollecting(event: WeakReference<Any>): Any? {
        repeat(50) {
            if (event.get() == null) return null
            System.gc()
            Thread.sleep(20)
        }
        return event.get()
    }
}
