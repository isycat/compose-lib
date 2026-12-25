package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Lines of text that are kept, against the same laid out by themselves. */
class LinesTest {
    /** Cut off at the same letter and on the same side, also where the direction is set within the theme. */
    @Test
    fun aKeptLineIsDrawnAsTextIs() {
        val names = listOf("Select every part of the model", "הוסף חלק חדש לתוך הדגם")
        for (direction in LayoutDirection.entries) for (width in 60..90 step 5) {
            fun drawn(text: @Composable (AnnotatedString) -> Unit): ByteArray {
                val scene = ImageComposeScene(120, 60, Density(1f)) {
                    DittoTheme {
                        CompositionLocalProvider(LocalLayoutDirection provides direction) {
                            Column { for (name in names) Box(Modifier.width(width.dp)) { text(AnnotatedString(name)) } }
                        }
                    }
                }
                try {
                    return checkNotNull(scene.render().encodeToData(EncodedImageFormat.PNG)).bytes
                } finally {
                    scene.close()
                }
            }
            assertContentEquals(drawn { Text(it, color = Color.White) }, drawn { Line(it, color = Color.White) }, "$direction, $width wide")
        }
    }

    /** The line under a list, which is put together from its digits, against the same text laid out whole. */
    @Test
    fun aListsFootIsDrawnAsTextIs() {
        val feet = listOf("2 of 25", "111 of 1741", "Enter ↵ takes 7, 14 more", "3 من 1741", "‏3 מתוך 25", "عنصر 11", "Keycap 1️⃣ of 9")
        for (direction in LayoutDirection.entries) for (density in listOf(1f, 1.25f, 2f)) for (foot in feet) {
            fun drawn(byItself: Boolean): IntArray {
                val scene = ImageComposeScene(600, 200, Density(density)) {
                    DittoTheme {
                        CompositionLocalProvider(LocalLayoutDirection provides direction) {
                            Box {
                                SuggestionList(listOf(Suggestion("one")), 0, {}, foot = if (byItself) foot else " ")
                                if (!byItself) Text(
                                    foot, Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 8.dp),
                                    style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                try {
                    return scene.render().toComposeImageBitmap().toPixelMap().buffer
                } finally {
                    scene.close()
                }
            }
            val whole = drawn(false)
            // On a layer of its own, a colour may be rounded otherwise.
            val off = drawn(true).withIndex().maxOf { (at, color) -> listOf(0, 8, 16, 24).maxOf { abs((color ushr it and 255) - (whole[at] ushr it and 255)) } }
            assertTrue(off <= 2, "'$foot', $direction, density $density: $off off")
        }
    }
}
