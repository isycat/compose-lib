package com.isycat.compose.ditto

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import kotlin.test.Test
import kotlin.test.assertEquals

/** A notice's words keep the styles they are given. */
@OptIn(ExperimentalTestApi::class)
class NoticeBarStylesTest {
    @Test
    fun aWordKeepsItsStyle() = runComposeUiTest {
        val strong = SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
        setContent { DittoTheme(Scheme.Dark, touch = false) { NoticeBar(buildAnnotatedString { append("Get the "); withStyle(strong) { append("native") }; append(" app") }) } }
        val said = onNodeWithText("Get the native app").fetchSemanticsNode().config[SemanticsProperties.Text].single()
        assertEquals(listOf("native" to strong), said.spanStyles.map { said.text.substring(it.start, it.end) to it.item })
    }
}
