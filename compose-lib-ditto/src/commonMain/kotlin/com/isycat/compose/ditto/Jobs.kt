package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Something the program is busy with, or was: anything over a second that stops no other work. */
public class Job(
    /** What it does, with what it does it to: “Reading gearbox.step”; done, what it did. */
    public val name: String,
    public val state: State = State.Running,
    /** How much of it is done, 0 to 1, only where that is true. */
    public val share: Float? = null,
    /** Why it failed. */
    public val why: String = "",
    /** When it ended, as the program writes a time. */
    public val at: String = "",
    /** Stops it, and leaves the document as it was. */
    public val onStop: (() -> Unit)? = null,
    public val onRetry: (() -> Unit)? = null,
    /** Opens what it made. */
    public val onOpen: (() -> Unit)? = null,
    /** What it is at now, or what it came to, under its name. */
    public val about: String = "",
    /** Takes it off the list once it has ended. */
    public val onDismiss: (() -> Unit)? = null,
) {
    public enum class State { Running, Failed, Done, Stopped }
}

/** The newest of the running [jobs] with its bar, or how many there are, for the status line; a press lists them all. Nothing where none runs or failed, unless [onDismissEnded] can take away those that ended: the sign then stays until they are gone. */
@Composable
public fun JobsSign(jobs: List<Job>, modifier: Modifier = Modifier, onDismissEnded: (() -> Unit)? = null) {
    val busy = jobs.filter { it.state == Job.State.Running }
    val failed = jobs.count { it.state == Job.State.Failed }
    var open by remember { mutableStateOf(false) }
    if (busy.isEmpty() && failed == 0 && !open && (onDismissEnded == null || jobs.isEmpty())) return
    Box(modifier) {
        Row(Modifier.height(20.dp).pressable(RoundedCornerShape(4.dp)) { open = !open }.padding(horizontal = 4.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            val quiet = Ditto.colors.onSurfaceVariant
            if (busy.isEmpty()) {
                if (failed > 0) Dot(Tone.Failed)
                Text((jobs.lastOrNull { it.state == Job.State.Failed } ?: jobs.lastOrNull().takeIf { onDismissEnded != null })?.name ?: Ditto.words.nothingRunning, style = Ditto.type.caption, color = quiet)
            } else {
                Text(if (busy.size == 1) busy.single().name else Ditto.words.jobs(busy.size), style = Ditto.type.caption, color = quiet)
                ProgressBar(busy.last().share.takeIf { busy.size == 1 }, Modifier.width(64.dp))
            }
        }
        if (open) {
            val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
            Layer(remember(gap) { Beside(Side.Above, Along.End, gap) }, { open = false }, focusable = true) { JobsList(jobs, onDismissEnded = onDismissEnded) }
        }
    }
}

/** Every one of the [jobs]: those that failed on top with their reason, those running, then those that ended, which [onDismissEnded] takes away. */
@Composable
public fun JobsList(jobs: List<Job>, modifier: Modifier = Modifier, onDismissEnded: (() -> Unit)? = null) {
    Box(modifier.width(380.dp).floating(Floating.Menu)) {
        FloatingContent {
            ScrollColumn(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(4.dp)) {
                    val now = jobs.filter { it.state == Job.State.Running || it.state == Job.State.Failed }.sortedBy { it.state != Job.State.Failed }
                    val done = jobs.filter { it.state == Job.State.Done || it.state == Job.State.Stopped }
                    if (jobs.isEmpty()) Text(Ditto.words.nothingRunning, Modifier.padding(8.dp), color = Ditto.colors.onSurfaceVariant)
                    if (now.isNotEmpty()) Heading(Ditto.words.working)
                    now.forEach { BusyJob(it) }
                    if (done.isNotEmpty()) JobRow(Modifier, 8) {
                        Heading(Ditto.words.earlier, Modifier.weight(1f))
                        if (onDismissEnded != null) Button(Ditto.words.dismissEnded, onDismissEnded, kind = ButtonKind.Text)
                    }
                    done.forEach { job ->
                        JobRow(Modifier.heightIn(min = Ditto.sizes.menuRow).then(job.onOpen?.let { Modifier.pressable(RoundedCornerShape(12.dp), onClick = it) } ?: Modifier).padding(horizontal = 12.dp), 12) {
                            val stopped = job.state == Job.State.Stopped
                            Icon(if (stopped) DittoIcons.Remove else DittoIcons.Check, null, size = Ditto.sizes.smallIcon, tint = if (stopped) Ditto.colors.onSurfaceVariant else Ditto.colors.success)
                            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                                Text(job.name, color = Ditto.colors.onSurface)
                                WhatOf(job)
                            }
                            Text(job.at, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant)
                            Dismissed(job)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String, modifier: Modifier = Modifier) = Text(text, modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), Ditto.type.caption.copy(fontWeight = FontWeight.SemiBold), Ditto.colors.onSurfaceVariant)

@Composable
private fun JobRow(modifier: Modifier, gap: Int, content: @Composable RowScope.() -> Unit) = Row(modifier.fillMaxWidth(), Arrangement.spacedBy(gap.dp), Alignment.CenterVertically, content)

@Composable
private fun BusyJob(job: Job) {
    val failed = job.state == Job.State.Failed
    Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp), Arrangement.spacedBy(4.dp)) {
        JobRow(Modifier, 8) {
            if (failed) Icon(DittoIcons.Error, null, size = Ditto.sizes.smallIcon, tint = Ditto.colors.error)
            Text(job.name, Modifier.weight(1f), color = Ditto.colors.onSurface)
            if (!failed && job.share != null) Text("${(job.share * 100).roundToInt()}%", style = Ditto.type.body.copy(fontFeatureSettings = "tnum"), color = Ditto.colors.onSurfaceVariant)
            if (failed && job.onRetry != null) Button(Ditto.words.retry, job.onRetry, kind = ButtonKind.Text)
            if (failed) Dismissed(job)
            if (!failed && job.onStop != null) IconButton(DittoIcons.Close, Ditto.words.stop, job.onStop, size = IconSize.Small)
        }
        if (failed) Text(job.why, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant, lines = 4) else {
            ProgressBar(job.share)
            WhatOf(job)
        }
    }
}

@Composable
private fun WhatOf(job: Job) {
    if (job.about.isNotEmpty()) Text(job.about, style = Ditto.type.caption, color = Ditto.colors.onSurfaceVariant, lines = 2)
}

@Composable
private fun Dismissed(job: Job) {
    if (job.onDismiss != null) IconButton(DittoIcons.Close, Ditto.words.dismiss, job.onDismiss, size = IconSize.Small)
}
