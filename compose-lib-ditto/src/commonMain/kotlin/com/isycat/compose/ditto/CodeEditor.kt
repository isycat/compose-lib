package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** What a piece of code is, which is what colours it. */
public enum class Syntax { Keyword, Declaration, Function, Static, Field, Local, Parameter, Annotation, Type, String, Number, Comment }

/** The letters of a text at [range] are [syntax]. What no span covers is plain. */
public class CodeSpan(public val range: IntRange, public val syntax: Syntax) {
    override fun toString(): String = "$range $syntax"
}

/**
 * Code to be edited: its lines numbered and never wrapped, in the colours [syntax] finds in it, as [rustSyntax] does. It
 * is as high as the place gives it and scrolls both ways, with a bar; where the place sets no height it is as high as its
 * lines. [onCode] hears each letter. A tab is four spaces, typed or pasted, and Escape leaves.
 */
@Composable
public fun CodeEditor(
    code: String,
    onCode: (String) -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    syntax: (String) -> List<CodeSpan> = { emptyList() },
) {
    val given = remember(code) { code.replace("\t", TAB) }
    var field by remember { mutableStateOf(TextFieldValue(given)) }
    // Set from outside: the caret stays as near as it can.
    if (field.text != given) field = TextFieldValue(given, TextRange(field.selection.end.coerceAtMost(given.length)))
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val keys = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val colors = Ditto.colors
    val style = Ditto.type.code.copy(lineHeight = 22.sp)
    val drawn = remember(colors, syntax) { CodeDrawn(colors, syntax) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val down = rememberScrollState()
    val across = rememberScrollState()
    val lines = remember(field.text) { field.text.count { it == '\n' } + 1 }
    val caretLine = if (!focused) -1 else remember(field.text, field.selection.end) { (0 until field.selection.end).count { field.text[it] == '\n' } }

    FieldFrame(
        ringOf(false, focused, pointed),
        // Beside or under the lines it is the editor all the same.
        modifier.then(if (enabled) Modifier.pointerInput(Unit) { detectTapGestures { keys.requestFocus() } } else Modifier),
        enabled, height = 0.dp, lines = true, gap = 0.dp, ground = colors.syntaxGround, side = 8.dp, end = 2.dp,
    ) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val high = if (constraints.hasBoundedHeight) maxHeight else null
            Row(if (high == null) Modifier else Modifier.verticalScroll(down), Arrangement.spacedBy(16.dp)) {
                val numbers = remember(lines, caretLine, colors) {
                    buildAnnotatedString {
                        for (line in 0 until lines) {
                            if (line > 0) append('\n')
                            val from = length
                            append("${line + 1}")
                            if (line == caretLine) addStyle(SpanStyle(color = colors.onSurface), from, length)
                        }
                    }
                }
                Text(numbers, Modifier.padding(vertical = 12.dp).widthIn(min = 34.dp).clearAndSetSemantics {}, style, colors.onSurfaceVariant, Int.MAX_VALUE, TextAlign.End)
                BoxWithConstraints(Modifier.weight(1f)) {
                    BasicTextField(
                        field,
                        {
                            val typed = it.spaced()
                            val changed = typed.text != field.text
                            field = typed
                            if (changed) onCode(typed.text)
                        },
                        Modifier.drawBehind {
                            val at = layout?.takeIf { caretLine in 0 until it.lineCount } ?: return@drawBehind
                            val top = at.getLineTop(caretLine)
                            drawRect(colors.syntaxLine, Offset(0f, top + 12.dp.toPx()), Size(size.width, at.getLineBottom(caretLine) - top))
                        }.horizontalScroll(across).widthIn(min = maxWidth).heightIn(min = high ?: 0.dp).padding(top = 12.dp, bottom = 12.dp, end = 8.dp)
                            .focusRequester(keys).semantics { contentDescription = name }.onPreviewKeyEvent {
                                val leaves = it.type == KeyEventType.KeyDown && it.key == Key.Escape
                                if (leaves) focus.clearFocus()
                                leaves
                            },
                        enabled,
                        textStyle = style.copy(color = colors.syntaxText),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii),
                        visualTransformation = drawn,
                        interactionSource = source,
                        cursorBrush = SolidColor(colors.primary),
                        onTextLayout = { layout = it },
                    )
                }
            }
        }
        // A code's bar is always there, as a place in it is looked for by it.
        BoxWithConstraints { if (constraints.hasBoundedHeight) Scrollbar(scrolled(down), Modifier.padding(vertical = 2.dp), always = true) }
    }
}

private const val TAB = "    "

/** With its tabs as spaces, the caret where it was among the letters. */
private fun TextFieldValue.spaced(): TextFieldValue {
    if ('\t' !in text) return this
    fun moved(at: Int) = at + (TAB.length - 1) * (0 until at).count { text[it] == '\t' }
    return TextFieldValue(text.replace("\t", TAB), TextRange(moved(selection.start), moved(selection.end)))
}

/** Draws code in the colours of what [syntax] finds in it. */
private class CodeDrawn(private val colors: DittoColors, private val syntax: (String) -> List<CodeSpan>) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val out = AnnotatedString.Builder(text.text)
        for (span in syntax(text.text)) out.addStyle(span.syntax.style(colors), span.range.first, span.range.last + 1)
        return TransformedText(out.toAnnotatedString(), OffsetMapping.Identity)
    }
}

private fun Syntax.style(colors: DittoColors): SpanStyle = when (this) {
    Syntax.Keyword -> SpanStyle(colors.syntaxKeyword, fontWeight = FontWeight.Bold)
    Syntax.Declaration -> SpanStyle(colors.syntaxDeclaration)
    Syntax.Function -> SpanStyle(colors.syntaxFunction)
    Syntax.Static -> SpanStyle(colors.syntaxStatic, fontStyle = FontStyle.Italic)
    Syntax.Field -> SpanStyle(colors.syntaxField)
    Syntax.Local -> SpanStyle(colors.syntaxLocal)
    Syntax.Parameter -> SpanStyle(colors.syntaxParameter)
    Syntax.Annotation -> SpanStyle(colors.syntaxAnnotation)
    Syntax.Type -> SpanStyle(colors.syntaxType)
    Syntax.String -> SpanStyle(colors.syntaxString)
    Syntax.Number -> SpanStyle(colors.syntaxNumber)
    Syntax.Comment -> SpanStyle(colors.syntaxComment, fontStyle = FontStyle.Italic)
}
