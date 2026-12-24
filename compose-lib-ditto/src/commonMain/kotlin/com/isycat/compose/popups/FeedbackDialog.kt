package com.isycat.compose.popups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.isycat.compose.actions.Button
import com.isycat.compose.actions.ButtonGroup
import com.isycat.compose.actions.ButtonKind
import com.isycat.compose.actions.Choice
import com.isycat.compose.actions.IconButton
import com.isycat.compose.actions.IconSize
import com.isycat.compose.behaviour.Along
import com.isycat.compose.behaviour.Beside
import com.isycat.compose.behaviour.Side
import com.isycat.compose.behaviour.choosable
import com.isycat.compose.behaviour.pressable
import com.isycat.compose.fields.CheckRow
import com.isycat.compose.fields.Field
import com.isycat.compose.fields.TextArea
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.Icon
import com.isycat.compose.theme.Text
import com.isycat.compose.window.Popover

/** A file that goes with feedback. One the server will not take, [tooBig], is shown so and not sent. */
public class Attached(public val name: String, public val size: String, public val tooBig: Boolean = false, public val onRemove: (() -> Unit)? = null)

/** Feedback as it is written. */
@Stable
public class Feedback {
    /** What it is, by its place in [com.isycat.compose.theme.DittoWords.feedbackKinds]; it must be chosen. */
    public var kind: Int? by mutableStateOf(null)

    /** An emoji, or empty. */
    public var vibe: String by mutableStateOf("")
    public var words: String by mutableStateOf("")

    /** Whether the document goes with it: only where that is asked for. */
    public var document: Boolean by mutableStateOf(false)

    public val ready: Boolean get() = kind != null && words.isNotBlank()
}

/**
 * The one dialog for a bug, a wish, a question or anything else. The editor host gives it the [picture] of the window
 * with its marking tools, taken before this opened, and the [files], its own log among them, and stores or sends what comes of it. How
 * large a file may be, and how often one may be sent, is the server's to enforce.
 */
@Composable
public fun FeedbackDialog(
    feedback: Feedback,
    app: String,
    onSubmit: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    files: List<Attached> = emptyList(),
    onAttach: (() -> Unit)? = null,
    /** Whether there is a document that could go with it. */
    offersDocument: Boolean = false,
    busy: Boolean = false,
    /** The keys that work in it, named at the left of its foot. */
    keys: @Composable RowScope.() -> Unit = {},
    picture: (@Composable () -> Unit)? = null,
) {
    val words = Ditto.words
    DialogFrame(
        words.feedback, onCancel, modifier.width(960.dp), under = words.inApp(app), closes = true, onEnter = { if (feedback.ready && !busy) onSubmit() },
        foot = {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                keys()
                Spacer(Modifier.weight(1f))
                Button(words.cancel, onCancel)
                Button(words.saveFeedback, onSave, enabled = feedback.ready)
                Button(words.submitFeedback, onSubmit, kind = ButtonKind.Main, enabled = feedback.ready, busy = busy)
            }
        },
    ) {
        Column(Modifier.weight(1f, fill = false).padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 4.dp), Arrangement.spacedBy(8.dp)) {
            if (picture != null) Box(Modifier.weight(1f, fill = false).fillMaxWidth(), Alignment.Center) { picture() }
            // On one line, or on two where the window is narrow.
            FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Arrangement.spacedBy(8.dp)) {
                Row(Modifier.heightIn(min = 32.dp).padding(end = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Text(words.feedbackKind, color = Ditto.colors.onSurfaceVariant)
                    ButtonGroup(words.feedbackKinds.mapIndexed { at, name -> Choice(at, name) }, feedback.kind ?: -1, { feedback.kind = it })
                }
                Row(Modifier.heightIn(min = 32.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Text(words.vibe, color = Ditto.colors.onSurfaceVariant)
                    Vibes(feedback)
                }
            }
            TextArea(feedback.words, { feedback.words = it }, words.feedback, Modifier.fillMaxWidth(), words.feedbackAsks[feedback.kind ?: words.feedbackAsks.lastIndex], onDraft = { if (it != null) feedback.words = it })
            files.forEach { file ->
                Row(Modifier.fillMaxWidth().heightIn(min = Ditto.sizes.row), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    val ink = if (file.tooBig) Ditto.colors.error else Ditto.colors.onSurface
                    Icon(DittoIcons.AttachFile, null, size = Ditto.sizes.smallIcon, tint = if (file.tooBig) ink else Ditto.colors.onSurfaceVariant)
                    Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        Text(file.name, Modifier.weight(1f, fill = false), color = ink)
                        Text(if (file.tooBig) "${file.size}, ${words.tooBigToSend}" else file.size, style = Ditto.type.caption, color = if (file.tooBig) ink else Ditto.colors.onSurfaceVariant)
                    }
                    if (file.onRemove != null) IconButton(DittoIcons.Close, words.remove(file.name), file.onRemove, size = IconSize.Small)
                }
            }
            if (onAttach != null || offersDocument) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                if (onAttach != null) Button(words.attachFiles, onAttach, icon = DittoIcons.AttachFile)
                if (offersDocument) CheckRow(words.attachDocument, feedback.document, { feedback.document = it })
            }
        }
    }
}

@Composable
private fun Vibes(feedback: Feedback) {
    val names = Ditto.words.vibes
    Row(Modifier.selectableGroup(), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        FACES.forEachIndexed { at, face ->
            if (at == FACES.lastIndex) Spacer(Modifier.width(10.dp))
            Tooltip(names[at]) { Face(face, names[at], feedback.vibe == face) { feedback.vibe = if (feedback.vibe == face) "" else face } }
        }
        val own = feedback.vibe.takeIf { it.isNotEmpty() && it !in FACES }
        if (own != null) Face(own, own, true) { feedback.vibe = "" }
        var open by remember { mutableStateOf(false) }
        Box {
            Tooltip(Ditto.words.anotherEmoji) {
                Row(
                    Modifier.size(44.dp, 32.dp).pressable(RoundedCornerShape(8.dp)) { open = true }, Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
                ) {
                    Icon(DittoIcons.Add, Ditto.words.anotherEmoji, size = 14.dp)
                    Icon(DittoIcons.KeyboardArrowDown, null, size = 12.dp)
                }
            }
            if (open) {
                val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
                Popup(remember(gap) { Beside(Side.Below, Along.End, gap) }, { open = false }, PopupProperties(focusable = true, clippingEnabled = false)) {
                    Popover {
                        Field(own.orEmpty(), {
                            feedback.vibe = it.trim()
                            open = false
                        }, Ditto.words.anotherEmoji, Modifier.width(140.dp), Ditto.words.anotherEmoji)
                    }
                }
            }
        }
    }
}

@Composable
private fun Face(emoji: String, name: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).semantics { contentDescription = name }.choosable(if (on) CircleShape else RoundedCornerShape(8.dp), on, ground = if (on) Ditto.colors.secondaryContainer else Color.Transparent, onClick = onClick),
        Alignment.Center,
    ) { Text(emoji, Modifier.clearAndSetSemantics {}, Ditto.type.body.copy(fontSize = 17.sp, lineHeight = 22.sp)) }
}

private val FACES = listOf("😞", "🙁", "😐", "🙂", "😄", "🤔")
