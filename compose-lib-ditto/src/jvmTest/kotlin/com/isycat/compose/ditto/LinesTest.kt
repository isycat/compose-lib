package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertContentEquals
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
}
