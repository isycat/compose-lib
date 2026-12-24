package com.isycat.compose.feedback

import androidx.compose.foundation.layout.Arrangement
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
import com.isycat.compose.actions.Button
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Text

/**
 * What a list says where it has nothing: [text] what would be here, [about] the first step, and [action] to take it.
 * Nothing yet offers to add, nothing found to widen the search, and nothing to do offers nothing. A page has a [picture] over it.
 */
@Composable
public fun EmptyState(text: String, modifier: Modifier = Modifier, about: String = "", action: String = "", icon: ImageVector? = null, onAction: () -> Unit = {}, picture: (@Composable () -> Unit)? = null) {
    Box(modifier.fillMaxWidth().padding(20.dp), Alignment.Center) {
        Column(Modifier.widthIn(max = 280.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            if (picture != null) Box(Modifier.padding(bottom = 8.dp).size(96.dp, 72.dp)) { picture() }
            Text(text, style = Ditto.type.body.copy(fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center), color = Ditto.colors.onSurface, lines = 2)
            if (about.isNotEmpty()) Text(about, style = Ditto.type.body.copy(textAlign = TextAlign.Center), color = Ditto.colors.onSurfaceVariant, lines = 4)
            if (action.isNotEmpty()) Button(action, onAction, icon = icon)
        }
    }
}
