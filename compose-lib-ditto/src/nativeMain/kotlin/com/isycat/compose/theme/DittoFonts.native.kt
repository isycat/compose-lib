package com.isycat.compose.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

public actual fun carriedFonts(): DittoFonts? = null

internal actual fun fontOf(name: String, bytes: ByteArray, weight: FontWeight, style: FontStyle, variation: FontVariation.Settings): Font =
    Font(name, bytes, weight, style, variation)
