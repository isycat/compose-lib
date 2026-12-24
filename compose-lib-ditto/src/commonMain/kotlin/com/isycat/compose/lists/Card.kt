package com.isycat.compose.lists

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.theme.CardContent
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Text
import com.isycat.compose.theme.insideLine

/** Which of a page's grounds a [Card] is: their corners shrink as they nest. */
public enum class CardKind {
    /** The main thing of a page. */
    Stage,
    Card,
    /** One thing in a card. */
    Item,
}

/**
 * A page's panel: things that belong together, on a ground of their own, 16 from the next. No line and no shadow. One
 * that can be pressed is pressed anywhere, and the [chosen] one has a ring. Over a view use a [com.isycat.compose.window.Panel].
 */
@Composable
public fun Card(modifier: Modifier = Modifier, title: String = "", kind: CardKind = CardKind.Card, chosen: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(if (kind == CardKind.Stage) 18.dp else if (kind == CardKind.Card) 16.dp else 12.dp)
    val ground = if (kind == CardKind.Card) Ditto.colors.card else Ditto.colors.surfaceContainer
    val inside = if (kind == CardKind.Item) Modifier.padding(horizontal = 10.dp, vertical = 8.dp) else Modifier.padding(20.dp)
    Box(modifier.then(if (onClick != null) Modifier.pressable(shape, ground = ground, onClick = onClick) else Modifier.background(ground, shape)).insideLine(2.dp, if (chosen) Ditto.colors.primary else Color.Transparent, shape)) {
        CardContent {
            Column(Modifier.fillMaxWidth().then(inside), Arrangement.spacedBy(8.dp)) {
                if (title.isNotEmpty()) Text(title, style = if (kind == CardKind.Item) Ditto.type.page else Ditto.type.title, color = Ditto.colors.onSurface, lines = 2)
                content()
            }
        }
    }
}
