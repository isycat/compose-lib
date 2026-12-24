package com.isycat.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoTheme
import com.isycat.compose.theme.Scheme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Draws every part in every scheme, so none fails to, and leaves the pictures where -Pditto.pictures says. */
class GalleryTest {
    @Test
    fun everyPartDraws() {
        val into = System.getProperty("ditto.pictures")?.let(::File)
        val only = System.getProperty("ditto.only")?.split(',')
        for ((name, sample) in SAMPLES) {
            if (only != null && name !in only) continue
            val look = sample.look
            for (scheme in Scheme.entries) for (touch in listOf(false, true)) {
                val scene = ImageComposeScene(sample.width, sample.height, Density(1f)) {
                    DittoTheme(scheme, touch, reduceMotion = false) {
                        Box(Modifier.fillMaxSize().background(Ditto.colors.surface)) { Box(Modifier.padding(20.dp)) { look() } }
                    }
                }
                try {
                    // Long enough after its first frame for what waits, or slides into place, to have done so.
                    scene.render(0)
                    val image = (1..12).map { scene.render(it * 100_000_000L) }.last()
                    val png = checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes
                    assertTrue(png.isNotEmpty(), name)
                    if (into != null) File(into.apply { mkdirs() }, listOfNotNull(name, scheme.name.takeIf { it != "Dark" }, "touch".takeIf { touch }).joinToString("-") + ".png").writeBytes(png)
                } finally {
                    scene.close()
                }
            }
        }
    }
}

/** What the gallery draws of one part, on [width] by [height]. */
class Sample(val height: Int, val width: Int = 720, val look: @Composable () -> Unit)

/** Rows of a sample, [gap] apart. */
@Composable
fun Rows(gap: Int = 12, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(gap.dp)) { content() }

@Composable
fun Line(gap: Int = 12, content: @Composable () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(gap.dp), verticalAlignment = Alignment.CenterVertically) { content() }

val SAMPLES: Map<String, Sample> = ACTIONS + FIELDS + WINDOWS + POPUPS + LISTS + FRAME + CANVAS + FILES
