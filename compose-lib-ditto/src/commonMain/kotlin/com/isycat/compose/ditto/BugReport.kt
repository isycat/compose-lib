package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A file that goes with feedback. One the server will not take, [tooBig], is shown so and not sent. */
public class Attached(public val name: String, public val size: String, public val tooBig: Boolean = false, public val onRemove: (() -> Unit)? = null)

/** Feedback as it is written. */
@Stable
public class Feedback {
    /** What it is, by its place in [DittoWords.feedbackKinds]; it must be chosen. */
    public var kind: Int? by mutableStateOf(null)

    /** An emoji, or empty. */
    public var vibe: String by mutableStateOf("")
    public var words: String by mutableStateOf("")

    /** Whether the document goes with it: only where that is asked for. */
    public var document: Boolean by mutableStateOf(false)

    public val ready: Boolean get() = kind != null && words.isNotBlank()

    /** How often it was to be sent with something missing. */
    internal var asked: Int by mutableIntStateOf(0)
        private set

    /** Whether its [kind] was asked for, as it was to be sent without, and is still missing. */
    public val lacksKind: Boolean get() = asked > 0 && kind == null

    /** The same of its [words]. */
    public val lacksWords: Boolean get() = asked > 0 && words.isBlank()

    /** Has [then] send it, once it is [ready]; what is missing is asked for. */
    public fun send(then: () -> Unit) {
        if (ready) then() else asked++
    }
}

/**
 * The one dialog for a bug, a wish, a question or anything else. The editor host gives it the [picture] of the window
 * with its marking tools, taken before this opened, and the [files], its own log among them, and stores or sends what comes of it. How
 * large a file may be, and how often one may be sent, is the server's to enforce. Sent with no kind chosen or nothing written, it marks
 * what is missing and says so beside the button.
 */
@Composable
public fun BugReport(
    feedback: Feedback,
    app: String,
    /** Null where the app can only keep it. */
    onSubmit: (() -> Unit)?,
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
    /** Where it goes, beside the title. */
    where: String = Ditto.words.inApp(app),
    /** What the person should know of the [files]. */
    aboutFiles: String = "",
    /** The faces, where the app has its own. */
    vibes: (@Composable () -> Unit)? = null,
    /** The field the words are written in, where the app has its own, as one that checks spelling. */
    field: (@Composable () -> Unit)? = null,
    picture: (@Composable () -> Unit)? = null,
) {
    val words = Ditto.words
    val kinds = remember { FocusRequester() }
    val quiet = Ditto.colors.onSurfaceVariant
    val missing = if (feedback.lacksKind) words.chooseKind else if (feedback.lacksWords) words.writeFirst else ""
    // Asked again, the keys go there again.
    LaunchedEffect(feedback.asked) { if (feedback.lacksKind) kinds.requestFocus() }
    DialogFrame(
        words.feedback, onCancel, modifier.width(960.dp), closes = true, onEnter = { if (!busy) feedback.send(onSubmit ?: onSave) },
        mark = { Icon(DittoIcons.Feedback, null, size = 22.dp, tint = Ditto.colors.primary) },
        heading = { Text(where, Modifier.padding(end = 8.dp), color = quiet) },
        foot = {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                // In a narrow window the keys give way, never the buttons. What is missing is said beside the button that was pressed.
                if (missing.isNotEmpty()) Text(missing, Modifier.weight(1f), color = Ditto.colors.error, align = TextAlign.End, lines = 2)
                else Row(Modifier.weight(1f).clipToBounds(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically, keys)
                Button(words.cancel, onCancel)
                Button(words.saveFeedback, { feedback.send(onSave) }, kind = if (onSubmit == null) ButtonKind.Main else ButtonKind.Plain)
                if (onSubmit != null) Button(words.submitFeedback, { feedback.send(onSubmit) }, kind = ButtonKind.Main, busy = busy)
            }
        },
    ) {
        Column(Modifier.weight(1f, fill = false).padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 4.dp), Arrangement.spacedBy(8.dp)) {
            if (picture != null) Box(Modifier.weight(1f, fill = false).fillMaxWidth(), Alignment.Center) { picture() }
            // On one line, or on two where the window is narrow.
            FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Arrangement.spacedBy(8.dp)) {
                Row(Modifier.heightIn(min = Ditto.sizes.control).padding(end = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Text(words.feedbackKind, color = quiet)
                    ButtonGroup(
                        words.feedbackKinds.mapIndexed { at, name -> Choice(at, name, KIND_ICONS.getOrNull(at), color = kindColor(at)) }, feedback.kind ?: -1, { feedback.kind = it }, Modifier.focusRequester(kinds).focusGroup(),
                        unchosen = words.chooseKind, wrong = feedback.lacksKind,
                    )
                }
                Row(Modifier.heightIn(min = Ditto.sizes.control), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Text(words.vibe, color = quiet)
                    if (vibes != null) vibes() else Vibes(feedback)
                }
            }
            if (field != null) field()
            else TextArea(feedback.words, { feedback.words = it }, words.feedback, Modifier.fillMaxWidth(), words.feedbackAsks[feedback.kind ?: words.feedbackAsks.lastIndex], error = if (feedback.lacksWords) "" else null, onDraft = { if (it != null) feedback.words = it })
            if (files.isNotEmpty() || onAttach != null) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text(words.files, color = quiet)
                Text(aboutFiles, Modifier.weight(1f), Ditto.type.caption, quiet, lines = 2)
                if (onAttach != null) Button(words.attachFiles, onAttach, kind = ButtonKind.Text, icon = DittoIcons.AttachFile)
            }
            if (files.isNotEmpty()) ScrollColumn(Modifier.fillMaxWidth().heightIn(max = 176.dp).clip(RoundedCornerShape(12.dp))) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { files.forEach { AttachedRow(it) } }
            }
            if (offersDocument) CheckRow(words.attachDocument, feedback.document, { feedback.document = it })
        }
    }
}

/** As dittoSPACE shows the items they become, a task for what is neither a bug nor a feature, in the order of [DittoWords.feedbackKinds]. */
private val KIND_ICONS = listOf(DittoIcons.BugReport, DittoIcons.Star, DittoIcons.Assignment)

@Composable
private fun kindColor(at: Int): Color = when (at) {
    0 -> Ditto.colors.error
    1 -> Ditto.colors.primary
    2 -> Ditto.colors.tertiary
    else -> Color.Unspecified
}

@Composable
private fun AttachedRow(file: Attached) {
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp).background(Ditto.colors.surface, RoundedCornerShape(4.dp)).padding(start = 12.dp, end = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        val ink = if (file.tooBig) Ditto.colors.error else Ditto.colors.onSurface
        Icon(if (file.tooBig) DittoIcons.Error else DittoIcons.AttachFile, null, size = Ditto.sizes.smallIcon, tint = if (file.tooBig) ink else Ditto.colors.onSurfaceVariant)
        Text(file.name, Modifier.weight(1f), color = ink)
        Text(if (file.tooBig) Ditto.words.tooBigToSend else file.size, style = Ditto.type.caption, color = if (file.tooBig) ink else Ditto.colors.onSurfaceVariant)
        if (file.onRemove != null) IconButton(DittoIcons.Close, Ditto.words.remove(file.name), file.onRemove, size = IconSize.Small)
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
                Layer(remember(gap) { Beside(Side.Below, Along.End, gap) }, { open = false }, focusable = true) {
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
