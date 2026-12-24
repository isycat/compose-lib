package com.isycat.compose.actions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Text

/** A word that lights where it is chosen, always as wide as it is lit, so choosing another moves nothing. */
@Composable
internal fun LitWord(word: String, lit: Boolean, modifier: Modifier = Modifier) {
    val bold = Ditto.type.label.copy(fontWeight = FontWeight.Bold)
    Box(modifier, Alignment.Center) {
        Text(word, Modifier.alpha(if (lit) 1f else 0f), bold, if (lit) Ditto.colors.accentText else Color.Transparent)
        if (!lit) Text(word, style = Ditto.type.label, color = Ditto.colors.onSurfaceVariant)
    }
}

/** The line under what is chosen: 3 high, round on top alone, [inset] in from each side, on the bar's own foot. */
internal fun Modifier.lineUnder(color: Color, inset: Dp = 2.dp): Modifier =
    fillMaxWidth().padding(horizontal = inset).height(3.dp).background(color, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
