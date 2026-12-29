package com.isycat.compose.ditto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** One control of a row: its value as text, and what takes a text it can be set to. */
private class Told {
    var text: String? = null
    var takes: ((String) -> (() -> Unit)?)? = null

    /** It says what another control of its row may say too, as a slider beside its number, and is then left out. */
    var spare = false
}

/** The values of a setting's row, which its controls tell ([RowValue]), for the menu of its name. */
internal class RowValues {
    private val all = mutableListOf<Any>()

    fun add(told: Any) {
        all += told
    }

    fun remove(told: Any) {
        all -= told
    }

    private val told: List<Told> get() = all.filterIsInstance<Told>().let { every -> every.filterNot { it.spare }.ifEmpty { every } }

    /** All of them as one text, a tab between two; null where there is none, or the things chosen disagree about one. */
    fun copied(): String? = told.map { it.text ?: return null }.takeIf { it.isNotEmpty() }?.joinToString("\t")

    val disagree: Boolean get() = told.any { it.text == null }

    private val set: List<Told> get() = told.filter { it.takes != null }

    val canSet: Boolean get() = set.isNotEmpty()

    /** [text] for each control that can be set; null where there are more or fewer of them than it has values. */
    private fun parts(text: String): List<String>? {
        val controls = set
        return if (controls.size == 1) listOf(text) else text.split('\t').takeIf { it.size == controls.size }
    }

    fun fits(text: String): Boolean = parts(text)?.zip(set)?.all { (part, told) -> told.takes?.invoke(part) != null } == true

    /** Sets them all to [text]. One after another, each once the one before is drawn: a program often makes one value of several numbers. */
    fun paste(text: String, scope: CoroutineScope) {
        val parts = parts(text) ?: return
        set.firstOrNull()?.takes?.invoke(parts[0])?.invoke()
        if (parts.size > 1) scope.launch {
            for (at in 1..parts.lastIndex) {
                // A frame begins before what is set in it is composed: the next one has it.
                repeat(2) { withFrameNanos {} }
                set.getOrNull(at)?.takes?.invoke(parts[at])?.invoke()
            }
        }
    }
}

internal val LocalRowValues: ProvidableCompositionLocal<RowValues?> = compositionLocalOf { null }

/**
 * Tells the setting's row this stands in ([PropertyRow], [SwitchRow], [AxisField] and the like) what Copy and Paste on its
 * name mean. The fields, switches and choices of this package do that themselves; a control of a program's own calls it.
 * [text] is the value as copied, null where the things chosen disagree. [onPaste] gives what sets the control to a text,
 * or null for a text that doesn't fit it; without it the value is only read. Outside a row it does nothing.
 */
@Composable
public fun RowValue(text: String?, onPaste: ((String) -> (() -> Unit)?)? = null): Unit = RowValue(text, spare = false, onPaste)

@Composable
internal fun RowValue(text: String?, spare: Boolean, onPaste: ((String) -> (() -> Unit)?)?) {
    val row = LocalRowValues.current ?: return
    val told = remember { Told() }
    SideEffect {
        told.text = text
        told.takes = onPaste
        told.spare = spare
    }
    DisposableEffect(row) {
        row.add(told)
        onDispose { row.remove(told) }
    }
}

/** A [RowValue] that is one of [names], as a choice's is. */
@Composable
internal fun <T> RowChoice(names: List<Pair<String, T>>, now: String?, enabled: Boolean, onChoose: (T) -> Unit): Unit =
    RowValue(now) { text -> names.takeIf { enabled }?.firstOrNull { it.first.equals(text.trim(), ignoreCase = true) }?.let { { onChoose(it.second) } } }

/** A [RowValue] that is on or off, or null for some of each. */
@Composable
internal fun RowSwitch(on: Boolean?, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val words = Ditto.words
    RowChoice(listOf(words.on to true, words.off to false), on?.let { if (it) words.on else words.off }, enabled, onChange)
}

/** What was copied last in this program, for a system that doesn't say what its clipboard holds, as a page's doesn't. */
private var lastCopied: String? = null

/** The values that the controls in [content], a setting's row, tell. */
@Composable
internal fun WithRowValues(content: @Composable (RowValues) -> Unit) {
    val values = remember { RowValues() }
    CompositionLocalProvider(LocalRowValues provides values) { content(values) }
}

/**
 * A setting's [name], whose right press offers Copy, Paste and, where the value was [changed], the way back; then the
 * program's own entries, [menu], in place of any of these that it names itself. Where a program hears that press on the name
 * itself, with [heard], the name is left to it.
 */
@Composable
internal fun RowMenu(values: RowValues, modifier: Modifier, changed: String?, back: String, onBack: () -> Unit, menu: (() -> List<MenuEntry>)?, heard: Modifier = Modifier, name: @Composable (Modifier) -> Unit) {
    if (menu == null && heard !== Modifier) return name(modifier.then(heard))
    val words = Ditto.words
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val goBack by rememberUpdatedState(onBack)
    ContextMenu({
        val copied = values.copied()
        val held = runCatching { clipboard.getText()?.text }.getOrNull() ?: lastCopied
        val fits = held != null && values.fits(held)
        val every = listOfNotNull(
            MenuItem(words.copy, enabled = copied != null, why = if (copied != null) "" else if (values.disagree) words.valuesDiffer else words.nothingToCopy) {
                copied?.let {
                    lastCopied = it
                    clipboard.setText(AnnotatedString(it))
                }
            },
            MenuItem(words.paste, enabled = fits, why = if (fits) "" else if (!values.canSet) words.onlyRead else if (held.isNullOrEmpty()) words.nothingCopied else words.doesntFit) {
                held?.let { values.paste(it, scope) }
            },
            if (changed == null) null else MenuItem(back.ifEmpty { words.backToDefault }) { goBack() },
        )
        val own = menu?.invoke().orEmpty()
        val said = own.mapNotNullTo(HashSet()) { (it as? MenuItem)?.text }
        every.filter { it.text !in said } + (if (own.isEmpty()) own else listOf<MenuEntry>(MenuLine) + own)
    }, modifier.then(heard)) { name(Modifier) }
}
