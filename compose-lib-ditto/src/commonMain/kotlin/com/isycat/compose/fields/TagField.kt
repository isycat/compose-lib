package com.isycat.compose.fields

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.dp
import com.isycat.compose.actions.ChipFace
import com.isycat.compose.popups.Suggestion
import com.isycat.compose.popups.SuggestionPopup
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons
import com.isycat.compose.theme.insideLine
import kotlinx.coroutines.delay

/**
 * Several short words in one field, which grows by rows. Enter or a comma adds the word typed; those [used] before are
 * offered, and adding a new one stands last. Backspace in the empty text chooses the last tag and again removes it.
 */
@Composable
public fun TagField(tags: List<String>, onTags: (List<String>) -> Unit, name: String, modifier: Modifier = Modifier, used: List<String> = emptyList(), placeholder: String = Ditto.words.addTag, enabled: Boolean = true) {
    val typing = rememberTyping()
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    var chosen by remember { mutableIntStateOf(-1) }
    var twice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(twice) {
        if (twice == null) return@LaunchedEffect
        delay(BLINK)
        twice = null
    }
    fun add(typed: String) {
        val words = typed.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        val (there, new) = words.partition { word -> tags.any { it.equals(word, ignoreCase = true) } }
        twice = there.firstOrNull()?.let { word -> tags.first { it.equals(word, ignoreCase = true) } }
        if (new.isNotEmpty()) onTags(tags + new)
        typing.clear()
    }
    val adds = Ditto.words
    val offered = rememberSuggestions(
        typing,
        { typed ->
            val known = used.filter { it !in tags }.mapNotNull { word -> matchScore(word, typed)?.let { word to it } }.sortedByDescending { it.second }.map { Suggestion(it.first) }
            if (known.any { it.text.equals(typed.trim(), ignoreCase = true) } || typed.isBlank()) known else known + Suggestion(typed.trim(), adds.add, DittoIcons.Add)
        },
        firstLit = true,
    ) { add(it.text) }
    Box(modifier) {
        FieldFrame(ringOf(false, typing.focused, pointed), Modifier.fillMaxWidth(), enabled, lines = true, side = 4.dp, end = 4.dp) {
            val height = Ditto.sizes.control - 8.dp
            FlowRow(Modifier.weight(1f).padding(vertical = 4.dp), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(4.dp)) {
                tags.forEachIndexed { at, tag ->
                    ChipFace(
                        tag, true, height, Modifier.alpha(if (twice == tag) 0.4f else 1f), null, Color.Unspecified, opensMenu = false, onRemove = { onTags(tags - tag) },
                        pressed = Modifier.background(Ditto.colors.secondaryContainer, CHIP).insideLine(1.dp, if (at == chosen) Ditto.colors.primary else Color.Transparent, CHIP),
                        side = 6.dp,
                    )
                }
                Box(Modifier.widthIn(min = 72.dp).height(height).weight(1f), Alignment.CenterStart) {
                    TypedText(
                        typing, "", name, ::add, Modifier.fillMaxWidth(), placeholder = placeholder, enabled = enabled, source = source, chosen = Chosen.None,
                        onDraft = { typed ->
                            chosen = -1
                            if (typed != null && (',' in typed || '\n' in typed)) add(typed)
                        },
                        onKey = { event ->
                            val empty = typing.field.text.isEmpty()
                            when {
                                offered.keyed(event) -> true
                                !empty -> false
                                event.key == Key.Backspace && chosen >= 0 -> true.also {
                                    onTags(tags - tags[chosen])
                                    chosen = -1
                                }
                                event.key == Key.Backspace && tags.isNotEmpty() -> true.also { chosen = tags.lastIndex }
                                event.key == Key.DirectionLeft && tags.isNotEmpty() -> true.also { chosen = if (chosen < 0) tags.lastIndex else (chosen - 1).coerceAtLeast(0) }
                                event.key == Key.DirectionRight && chosen >= 0 -> true.also { chosen = if (chosen == tags.lastIndex) -1 else chosen + 1 }
                                else -> false
                            }
                        },
                    )
                }
            }
        }
        SuggestionPopup(offered)
    }
}

private val CHIP = RoundedCornerShape(8.dp)

private const val BLINK = 240L
