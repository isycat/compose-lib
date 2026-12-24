package com.isycat.compose.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.isycat.compose.actions.ButtonKind
import com.isycat.compose.feedback.NoticeAction
import com.isycat.compose.feedback.NoticeBar
import com.isycat.compose.feedback.Tone
import com.isycat.compose.fields.CheckRow
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoIcons

/**
 * Offers once, as a program starts, to open its kinds of file with it. [types] is how they are said together: “.dittocad, .step and .stp”. It is the notice
 * every other message is, with no cross, since it is answered. What failed stands in place of the question.
 */
@Composable
public fun FileTypesBar(
    program: String,
    types: String,
    /** Not now, or Close after a failure. [never] is the box: not at the next start either. */
    onDecline: (never: Boolean) -> Unit,
    onAccept: (never: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    failure: String? = null,
    working: Boolean = false,
    /** The question and its yes, where a program asks for something else: to be listed among those that open the files. */
    question: String = Ditto.words.openTypes(program, types),
    answer: String = Ditto.words.openThemWith(program),
) {
    var never by remember { mutableStateOf(false) }
    val words = Ditto.words
    if (failure != null) NoticeBar(failure, modifier, Tone.Failed, actions = listOf(NoticeAction(words.close, ButtonKind.Plain) { onDecline(never) }))
    else NoticeBar(
        question, modifier, icon = DittoIcons.FolderOpen, aside = { CheckRow(words.dontAskAgain, never, { never = it }, enabled = !working) },
        actions = listOf(NoticeAction(words.notNow, ButtonKind.Plain) { if (!working) onDecline(never) }, NoticeAction(answer, ButtonKind.Main) { if (!working) onAccept(never) }),
    )
}
