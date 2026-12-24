package com.isycat.compose.ditto

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.unit.dp

/**
 * What the program is: its [mark], its name, a [line] on what it is for and its [version], which [onCopy] puts on the clipboard
 * with the name. The mark lies behind it once more, large and faint, as on the [StartPage].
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
) {
    DialogFrame("", onClose, modifier.width(DialogWidth.Question), closes = true, onEnter = onClose) {
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.matchParentSize().clipToBounds()) {
                Image(mark, null, Modifier.align(Alignment.CenterEnd).offset(90.dp, 10.dp).requiredSize(340.dp).rotate(-14f).alpha(0.05f))
            }
            Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 24.dp, top = 32.dp, bottom = 24.dp), Arrangement.spacedBy(8.dp)) {
                Image(mark, null, Modifier.offset((-4).dp).size(104.dp))
                Spacer(Modifier.height(8.dp))
                if (wordmark != null) wordmark() else Text(name, Modifier.semantics { heading() }, Ditto.type.headline, Ditto.colors.onSurface)
                Text(line, color = Ditto.colors.onSurfaceVariant, lines = 4)
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(Ditto.words.version, Modifier.width(66.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant)
                    Text(version, Modifier.weight(1f), Ditto.type.caption, Ditto.colors.onSurface)
                    if (onCopy != null) IconButton(DittoIcons.ContentCopy, Ditto.words.copyAbout, onCopy)
                }
            }
        }
    }
}
