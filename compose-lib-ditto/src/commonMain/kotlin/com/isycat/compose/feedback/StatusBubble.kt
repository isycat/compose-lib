package com.isycat.compose.feedback

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.isycat.compose.behaviour.Along
import com.isycat.compose.behaviour.Beside
import com.isycat.compose.behaviour.Side
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Floating
import com.isycat.compose.theme.FloatingContent
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.floating
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What a [StatusBubble] says: [say] it as the thing happens. */
@Stable
public class Status {
    internal class Word(val text: String)

    internal var word: Word? by mutableStateOf(null)

    /** One to three words, in the place of any still showing: “Copied”. */
    public fun say(text: String) {
        word = Word(text)
    }
}

/**
 * [content], with a word 8 above it that says something worked, then goes: for what has nothing else to see, as a copy.
 * Round the button that was pressed, or round the action bar for what came from a key. It never takes a press, and
 * never says that something failed, since it goes away.
 */
@Composable
public fun StatusBubble(status: Status, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        content()
        val word = status.word
        if (word != null) {
            val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
            Popup(remember(gap) { Beside(Side.Above, Along.Middle, gap) }, properties = PopupProperties(focusable = false, clippingEnabled = false)) {
                val shown = remember(word) { Animatable(0f) }
                val scale = remember(word) { Animatable(0.85f) }
                val still = Ditto.motion.reduced
                LaunchedEffect(word) {
                    if (still) {
                        shown.snapTo(1f)
                        scale.snapTo(1f)
                    } else {
                        launch { shown.animateTo(1f, tween(IN)) }
                        scale.animateTo(1.06f, tween(IN * 2 / 3))
                        scale.animateTo(1f, tween(IN / 3))
                    }
                    delay(HOLDS)
                    shown.animateTo(0f, tween(if (still) 0 else OUT))
                    if (status.word === word) status.word = null
                }
                StatusWord(
                    word.text,
                    Modifier.graphicsLayer {
                        alpha = shown.value
                        scaleX = scale.value
                        scaleY = scale.value
                    },
                )
            }
        }
    }
}

@Composable
internal fun StatusWord(text: String, modifier: Modifier = Modifier) {
    Box(modifier.semantics { liveRegion = LiveRegionMode.Polite }.floating(Floating.Tooltip, CircleShape)) {
        FloatingContent { Text(text, Modifier.padding(horizontal = 12.dp, vertical = 5.dp), Ditto.type.small, Ditto.colors.onSurface) }
    }
}

private const val IN = 140
private const val HOLDS = 900L
private const val OUT = 450
