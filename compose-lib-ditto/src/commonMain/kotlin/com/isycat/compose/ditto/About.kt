package com.isycat.compose.ditto

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * What the program is: its [mark], its name, a [line] on what it is for, its [version] and under that what else a bug report
 * needs ([facts]: graphics, Java), each by its name. [onCopy] puts them on the clipboard with the program's name. The mark lies behind it once more, large and faint, running off the corner.
 * [links] stand under all that, each on a line of its own: a page of licences, say.
 */
@Composable
public fun About(
    name: String,
    line: String,
    version: String,
    mark: Painter,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onCopy: (() -> Unit)? = null,
    /** The name as the program writes it, in place of plain text. */
    wordmark: (@Composable () -> Unit)? = null,
    facts: List<Pair<String, String>> = emptyList(),
    /** What it leads to, each by its words and what a press on them does. */
    links: List<Pair<String, () -> Unit>> = emptyList(),
) {
    DialogFrame("", onClose, modifier.width(480.dp), closes = true, onEnter = onClose) {
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.matchParentSize().clipToBounds()) {
                Image(mark, null, Modifier.align(Alignment.TopEnd).offset(96.dp, (-30).dp).requiredSize(340.dp).rotate(-14f).alpha(0.07f))
            }
            Column(Modifier.fillMaxWidth().padding(start = 36.dp, end = 24.dp, top = 36.dp, bottom = 24.dp), Arrangement.spacedBy(4.dp)) {
                Image(mark, null, Modifier.offset((-6).dp).size(120.dp))
                Spacer(Modifier.height(14.dp))
                if (wordmark != null) wordmark() else Text(name, Modifier.semantics { heading() }, Ditto.type.headline.copy(fontSize = 40.sp, lineHeight = 48.sp), Ditto.colors.onSurface)
                if (line.isNotEmpty()) Text(line, style = Ditto.type.page, color = Ditto.colors.onSurfaceVariant, lines = 4)
                Row(Modifier.fillMaxWidth().padding(top = 24.dp), verticalAlignment = if (facts.isEmpty() && links.isEmpty()) Alignment.CenterVertically else Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        for ((what, says) in listOf(Ditto.words.version to version) + facts) Row(Modifier.heightIn(min = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(what, Modifier.width(72.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant)
                            Text(says, Modifier.weight(1f), Ditto.type.caption, Ditto.colors.onSurface, lines = 2)
                        }
                        links.forEachIndexed { at, (words, go) ->
                            val text = buildAnnotatedString { withLink(LinkAnnotation.Clickable(words) { go() }) { append(words) } }
                            Text(linked(text), Modifier.padding(top = if (at == 0) 8.dp else 4.dp), Ditto.type.caption, lines = 2)
                        }
                    }
                    if (onCopy != null) IconButton(DittoIcons.ContentCopy, Ditto.words.copyAbout, onCopy)
                }
            }
        }
    }
}

@Deprecated("Kept for programs built against 1.0.15", level = DeprecationLevel.HIDDEN)
@Composable
public fun About(
    name: String, line: String, version: String, mark: Painter, onClose: () -> Unit, modifier: Modifier = Modifier, onCopy: (() -> Unit)? = null, wordmark: (@Composable () -> Unit)? = null,
    facts: List<Pair<String, String>> = emptyList(),
): Unit = About(name, line, version, mark, onClose, modifier, onCopy, wordmark, facts, emptyList())

@Deprecated("Kept for programs built against 1.0.8", level = DeprecationLevel.HIDDEN)
@Composable
public fun About(
    name: String, line: String, version: String, mark: Painter, onClose: () -> Unit, modifier: Modifier = Modifier, onCopy: (() -> Unit)? = null, wordmark: (@Composable () -> Unit)? = null,
): Unit = About(name, line, version, mark, onClose, modifier, onCopy, wordmark, emptyList(), emptyList())
