package com.isycat.compose.ditto

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/**
 * The families the parts write in. Roboto Flex is variable: titles are set wider, not bigger, so each width it is
 * drawn at is a family of its own here.
 */
@Immutable
public class DittoFonts(
    public val sans: FontFamily,
    /** [sans] a little wider, for a panel's title. */
    public val sansWide: FontFamily,
    /** [sans] wider still, for the large headings. */
    public val sansWider: FontFamily,
    /** Keys, ids and paths. */
    public val mono: FontFamily,
    /** Code. */
    public val code: FontFamily,
) {
    public companion object {
        /** The names of the font files this library carries, each under `ditto-fonts/`. */
        public val files: List<String> = listOf("roboto-flex.ttf", "jetbrains-mono.ttf", "source-code-pro.ttf", "source-code-pro-italic.ttf")

        /** The system's own families, for a program that has not read the library's fonts. */
        public val System: DittoFonts =
            DittoFonts(FontFamily.SansSerif, FontFamily.SansSerif, FontFamily.SansSerif, FontFamily.Monospace, FontFamily.Monospace)

        /**
         * The library's own fonts from their files' bytes, [read] giving each of [files]. The desktop finds them by
         * itself ([carriedFonts]); a page fetches them and a native program reads them from beside itself first.
         */
        public fun of(read: (file: String) -> ByteArray): DittoFonts {
            val flex = read(files[0])
            val mono = read(files[1])
            val code = read(files[2])
            val codeItalic = read(files[3])
            fun sans(width: Float) = FontFamily(
                WEIGHTS.map { fontOf("ditto-sans-$width-${it.weight}", flex, it, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(it.weight), FontVariation.width(width))) },
            )
            fun plain(name: String, bytes: ByteArray, style: FontStyle = FontStyle.Normal) =
                WEIGHTS.map { fontOf("ditto-$name-$style-${it.weight}", bytes, it, style, FontVariation.Settings(FontVariation.weight(it.weight))) }
            return DittoFonts(
                sans = sans(100f),
                sansWide = sans(108f),
                sansWider = sans(110f),
                mono = FontFamily(plain("mono", mono)),
                code = FontFamily(plain("code", code) + plain("code", codeItalic, FontStyle.Italic)),
            )
        }

        private val WEIGHTS = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
    }
}

/**
 * A font of a program's own for the signs its words hold, such as the arrows and ⌘: whatever font the words are in, their
 * [signs] are drawn from [family], so no system draws them its own way or lacks them.
 */
@Immutable
public class SignFont(private val family: FontFamily, private val signs: String) {
    internal fun drawn(text: AnnotatedString): AnnotatedString? {
        if (text.none { it in signs }) return null
        return buildAnnotatedString {
            append(text)
            var at = 0
            while (at < text.length) {
                val from = at
                while (at < text.length && text[at] in signs) at++
                if (at > from) addStyle(SpanStyle(fontFamily = family), from, at) else at++
            }
        }
    }
}

public val LocalSigns: ProvidableCompositionLocal<SignFont?> = staticCompositionLocalOf { null }

/** The fonts the library carries where the platform reads them at once (the desktop's class path), else null. */
public expect fun carriedFonts(): DittoFonts?

internal expect fun fontOf(name: String, bytes: ByteArray, weight: FontWeight, style: FontStyle, variation: FontVariation.Settings): Font
