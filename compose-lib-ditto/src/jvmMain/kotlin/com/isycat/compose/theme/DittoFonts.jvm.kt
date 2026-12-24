package com.isycat.compose.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

private val carried by lazy {
    DittoFonts.of { file ->
        checkNotNull(DittoFonts::class.java.getResourceAsStream("/ditto-fonts/$file")) { "compose-lib-ditto lacks its font $file" }.use { it.readBytes() }
    }
}

public actual fun carriedFonts(): DittoFonts? = carried

internal actual fun fontOf(name: String, bytes: ByteArray, weight: FontWeight, style: FontStyle, variation: FontVariation.Settings): Font =
    Font(name, bytes, weight, style, variation)
