package com.isycat.compose.window

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.isycat.compose.behaviour.focusRing
import com.isycat.compose.feedback.CountBadge
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text

/** One of the places a program of pages has, by its [key]. */
public class NavPlace(
    public val key: Any,
    public val name: String,
    public val icon: ImageVector,
    /** What waits there unread. */
    public val unread: Int = 0,
)

/**
 * The places of a program of pages, down its left side: three to nine, with the program's mark or a “new” button at the
 * [top] and [last], Preferences, alone at the foot.
 */
@Composable
public fun NavRail(places: List<NavPlace>, at: Any, onGo: (key: Any) -> Unit, modifier: Modifier = Modifier, last: NavPlace? = null, top: (@Composable () -> Unit)? = null) {
    Column(modifier.width(88.dp).fillMaxHeight().padding(vertical = 12.dp).selectableGroup(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        top?.invoke()
        places.forEach { Destination(it, it.key == at, onGo) }
        if (last != null) {
            Spacer(Modifier.weight(1f))
            Destination(last, last.key == at, onGo)
        }
    }
}

/** [NavRail] on a phone: the first four places, along the foot. */
@Composable
public fun NavBar(places: List<NavPlace>, at: Any, onGo: (key: Any) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(80.dp).background(Ditto.colors.surfaceContainer).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
        places.take(4).forEach { Box(Modifier.weight(1f), Alignment.Center) { Destination(it, it.key == at, onGo) } }
    }
}

/**
 * A program of pages whole: its [NavRail], or its [NavBar] where the window is under 600 wide, and the [page] of the place
 * it is [at]. Each place keeps its scroll and what was chosen there while another shows; Ctrl 1 to 9 go to them.
 */
@Composable
public fun NavPages(
    places: List<NavPlace>, at: Any, onGo: (key: Any) -> Unit, modifier: Modifier = Modifier, last: NavPlace? = null, top: (@Composable () -> Unit)? = null, page: @Composable (key: Any) -> Unit,
) {
    val kept = rememberSaveableStateHolder()
    val keys = Modifier.onPreviewKeyEvent { event ->
        val place = places.getOrNull(PLACES.indexOf(event.key))
        val taken = place != null && event.type == KeyEventType.KeyDown && (event.isCtrlPressed || event.isMetaPressed) && !event.isShiftPressed && !event.isAltPressed
        if (taken) onGo(place.key)
        taken
    }
    BoxWithConstraints(modifier.fillMaxSize().then(keys)) {
        if (maxWidth < 600.dp) Column {
            Box(Modifier.weight(1f).fillMaxWidth()) { kept.SaveableStateProvider(at.toString()) { page(at) } }
            NavBar(places, at, onGo)
        } else Row {
            NavRail(places, at, onGo, last = last, top = top)
            Box(Modifier.weight(1f).fillMaxHeight()) { kept.SaveableStateProvider(at.toString()) { page(at) } }
        }
    }
}

@Composable
private fun Destination(place: NavPlace, on: Boolean, onGo: (Any) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    val ink = if (on) Ditto.colors.onPrimaryContainer else Ditto.colors.onSurfaceVariant
    // Pressed anywhere, but only its mark answers.
    Column(
        Modifier.width(84.dp).pointerHoverIcon(PointerIcon.Hand).selectable(on, source, null, role = Role.Tab) { onGo(place.key) },
        Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp, 32.dp), Alignment.Center) {
            Box(Modifier.matchParentSize().focusRing(shape, source).clip(shape).background(if (on) Ditto.colors.primaryContainer else Color.Transparent).indication(source, LocalIndication.current))
            Icon(place.icon, null, size = 20.dp, tint = ink)
            if (place.unread > 0) CountBadge(place.unread, Modifier.align(Alignment.TopCenter).offset(12.dp, (-3).dp))
        }
        Text(place.name, style = Ditto.type.small.copy(fontWeight = FontWeight.Medium), color = Ditto.colors.onSurfaceVariant)
    }
}
