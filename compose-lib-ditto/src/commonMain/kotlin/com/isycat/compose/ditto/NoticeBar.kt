package com.isycat.compose.ditto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp

/** What a [NoticeBar] offers: the fix, named as what it does. Where the notice asks, the answers are buttons with a ground. */
public class NoticeAction(
    public val text: String,
    public val kind: ButtonKind = ButtonKind.Text,
    public val enabled: Boolean,
    /** Says more in a tooltip, as why it can't be done now. */
    public val tip: String = "",
    public val onClick: () -> Unit,
) {
    public constructor(text: String, kind: ButtonKind = ButtonKind.Text, onClick: () -> Unit) : this(text, kind, true, "", onClick)
}

/** How far along what a [NoticeBar] tells of is: [share] of it, 0 to 1, or null where that is not known. */
public class Progress(public val share: Float? = null)

/**
 * Says what is wrong, in one sentence, where it is wrong, with a way out; it stays until that is solved or it is
 * closed. [tone] changes its mark alone: yellow is worth knowing, red has failed, and anything else informs. Over a page, the standard,
 * it floats 8 under the title bar, in the middle, as wide as its words, or with [progress] 460; [inPanel] it takes
 * the panel's width, says all of its words, and has its [actions] under them, at the right, where too little room is left beside them.
 * Over a view, it waits while a question stands there ([Questions]).
 */
@Composable
public fun NoticeBar(
    text: String,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Quiet,
    about: String = "",
    /** How many of its kind there are; they are one notice. */
    count: Int = 1,
    actions: List<NoticeAction> = emptyList(),
    onClose: (() -> Unit)? = null,
    /** Goes to the thing it is about. */
    onText: (() -> Unit)? = null,
    progress: Progress? = null,
    inPanel: Boolean = false,
    /** In place of its tone's own mark. */
    icon: ImageVector? = null,
    /** Stands before the [actions]: a box to tick. */
    aside: @Composable () -> Unit = {},
): Unit = NoticeBar(AnnotatedString(text), modifier, tone, about, count, actions, onClose, onText, progress, inPanel, icon, aside)

/** [NoticeBar] whose [text] has parts in styles of their own, as one word that carries the weight; no shortcut in such a text is on keycaps. */
@Composable
public fun NoticeBar(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Quiet,
    about: String = "",
    count: Int = 1,
    actions: List<NoticeAction> = emptyList(),
    onClose: (() -> Unit)? = null,
    onText: (() -> Unit)? = null,
    progress: Progress? = null,
    inPanel: Boolean = false,
    icon: ImageVector? = null,
    aside: @Composable () -> Unit = {},
) {
    if (!inPanel && LocalQuestions.current?.stands == true) return
    val spoken = Modifier.semantics { liveRegion = if (tone == Tone.Failed) LiveRegionMode.Assertive else LiveRegionMode.Polite }
    val words: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (progress != null && icon == null) LoadingMark(size = 16.dp, atOnce = true)
            else Icon(
                icon ?: when (tone) {
                    Tone.Warning -> DittoIcons.Warning
                    Tone.Failed -> DittoIcons.Error
                    Tone.Good -> DittoIcons.Check
                    else -> DittoIcons.Info
                }, null, size = 16.dp, tint = if (tone == Tone.Quiet) Ditto.colors.primary else tone.ink(),
            )
            Column(Modifier.weight(1f, fill = progress != null).then(if (onText != null) Modifier.wordsPressable(RoundedCornerShape(4.dp), onClick = onText) else Modifier), Arrangement.spacedBy(1.dp)) {
                if (text.spanStyles.isEmpty()) NamingText(text.text, color = Ditto.colors.onSurface, lines = if (inPanel) Int.MAX_VALUE else 3)
                else Text(text, color = Ditto.colors.onSurface, lines = if (inPanel) Int.MAX_VALUE else 3)
                if (about.isNotEmpty()) NamingText(about, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant, lines = if (inPanel) Int.MAX_VALUE else 3)
                if (progress != null) ProgressBar(progress.share, Modifier.padding(top = 5.dp, bottom = 2.dp))
            }
            if (count > 1) Badge(count.toString())
        }
    }
    val offered: @Composable () -> Unit = { actions.forEach { Button(it.text, it.onClick, kind = it.kind, enabled = it.enabled, tip = it.tip) } }
    val answers: @Composable () -> Unit = {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            aside()
            offered()
        }
    }
    val close: @Composable () -> Unit = { if (onClose != null) IconButton(DittoIcons.Close, Ditto.words.close, onClose) }
    val body: @Composable () -> Unit = {
        DittoSized(DittoSizes.Compact) { Row(Modifier.heightIn(min = 48.dp).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Box(Modifier.weight(1f, fill = progress != null)) { words() }
            Row(Modifier.padding(start = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                aside()
                if (actions.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { offered() }
                close()
            }
        } }
    }
    if (inPanel) Box(modifier.then(spoken).background(Ditto.raised, RoundedCornerShape(8.dp)), propagateMinConstraints = true) {
        DittoSized(DittoSizes.Compact) { BesideOrUnder(words, answers, close) }
    }
    else Box(modifier.then(if (progress != null) Modifier.widthIn(max = 460.dp) else Modifier).then(spoken).floating(Floating.Menu, RoundedCornerShape(12.dp)), propagateMinConstraints = true) { FloatingContent(body) }
}

/** In a panel: [answers] beside the [words] where those keep [WORDS] of room, else under them at the right; [close] stays at the top's end. */
@Composable
private fun BesideOrUnder(words: @Composable () -> Unit, answers: @Composable () -> Unit, close: @Composable () -> Unit) {
    Layout(listOf(words, answers, close), Modifier.heightIn(min = 48.dp).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) { (said, offered, closing), constraints ->
        val gap = 8.dp.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val cross = closing.firstOrNull()?.measure(loose)
        val room = if (cross == null) constraints.maxWidth else constraints.maxWidth - cross.width - gap
        val asked = offered.first().maxIntrinsicWidth(Constraints.Infinity)
        val under = asked > 0 && room - asked - gap < minOf(said.first().maxIntrinsicWidth(Constraints.Infinity), WORDS.roundToPx())
        val text = said.first().measure(loose.copy(maxWidth = (if (under || asked == 0) room else room - asked - gap).coerceAtLeast(0)))
        val buttons = offered.first().measure(loose.copy(maxWidth = if (under) constraints.maxWidth else asked))
        val line = maxOf(text.height, cross?.height ?: 0, if (under) 0 else buttons.height).coerceAtLeast(if (under) 0 else constraints.minHeight)
        val wide = constraints.constrainWidth(text.width + gap + buttons.width + (cross?.width ?: 0) + gap)
        layout(wide, line + if (under) gap + buttons.height else 0) {
            text.place(0, (line - text.height) / 2)
            cross?.let { it.place(wide - it.width, (line - it.height) / 2) }
            if (under) buttons.place(wide - buttons.width, line + gap) else buttons.place(wide - buttons.width - (cross?.let { it.width + gap } ?: 0), (line - buttons.height) / 2)
        }
    }
}

private val WORDS = 120.dp
