package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * What a list says where it has nothing: [text] what would be here, [about] the first step, and [action] to take it.
 * [text] is a title over [about], and plain words where it stands alone.
 * Nothing yet offers to add, nothing found to widen the search, and nothing to do offers nothing. A page has a [picture] over it.
 */
@Composable
public fun EmptyState(text: String, modifier: Modifier = Modifier, about: String = "", action: String = "", icon: ImageVector? = null, onAction: () -> Unit = {}, picture: (@Composable () -> Unit)? = null) {
    Box(modifier.fillMaxWidth().padding(20.dp), Alignment.Center) {
        Column(Modifier.widthIn(max = 280.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (picture != null) Box(Modifier.padding(bottom = 16.dp).size(96.dp, 72.dp)) { picture() }
            val line = Ditto.type.body.copy(textAlign = TextAlign.Center)
            if (about.isEmpty()) NamingText(text, style = line, color = Ditto.colors.onSurfaceVariant, lines = 4) else {
                Text(text, Modifier.padding(bottom = 8.dp), line.copy(fontWeight = FontWeight.SemiBold), Ditto.colors.onSurface, lines = 2)
                NamingText(about, style = line, color = Ditto.colors.onSurfaceVariant, lines = 4)
            }
            if (action.isNotEmpty()) Button(action, onAction, Modifier.padding(top = 12.dp), ButtonKind.Main, icon)
        }
    }
}
