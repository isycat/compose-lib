package com.isycat.compose.ditto

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The outlined Material Icons (Apache License 2.0) of a sketch's constraints. The symbols of [DittoIcons] of the same names look different. */
internal object SketchIcons {
    val HorizontalRule: ImageVector by lazy { material("M4 11h16v2h-16z") }
    val Height: ImageVector by lazy { material("M13 6.99l3 0l-4 -3.99l-4 3.99l3 0l0 10.02l-3 0l4 3.99l4 -3.99l-3 0z") }
    val Pause: ImageVector by lazy { material("M6 19h4L10 5L6 5v14zM14 5v14h4L18 5h-4z") }
    val LinearScale: ImageVector by lazy { material("M19.5 9.5c-1.03 0 -1.9 0.62 -2.29 1.5h-2.92c-0.39 -0.88 -1.26 -1.5 -2.29 -1.5s-1.9 0.62 -2.29 1.5H6.79c-0.39 -0.88 -1.26 -1.5 -2.29 -1.5C3.12 9.5 2 10.62 2 12s1.12 2.5 2.5 2.5c1.03 0 1.9 -0.62 2.29 -1.5h2.92c0.39 0.88 1.26 1.5 2.29 1.5s1.9 -0.62 2.29 -1.5h2.92c0.39 0.88 1.26 1.5 2.29 1.5c1.38 0 2.5 -1.12 2.5 -2.5s-1.12 -2.5 -2.5 -2.5z") }
    val Compare: ImageVector by lazy { material("M10 3L5 3c-1.1 0 -2 0.9 -2 2v14c0 1.1 0.9 2 2 2h5v2h2L12 1h-2v2zM10 18L5 18l5 -6v6zM19 3h-5v2h5v13l-5 -6v9h5c1.1 0 2 -0.9 2 -2L21 5c0 -1.1 -0.9 -2 -2 -2z") }
    val SquareFoot: ImageVector by lazy { material("M17.66 17.66l-1.06 1.06l-0.71 -0.71l1.06 -1.06l-1.94 -1.94l-1.06 1.06l-0.71 -0.71l1.06 -1.06l-1.94 -1.94l-1.06 1.06l-0.71 -0.71l1.06 -1.06L9.7 9.7l-1.06 1.06l-0.71 -0.71l1.06 -1.06L7.05 7.05L5.99 8.11L5.28 7.4l1.06 -1.06L4 4v14c0 1.1 0.9 2 2 2h14L17.66 17.66zM7 17v-5.76L12.76 17H7z") }
    val DragHandle: ImageVector by lazy { material("M20 9H4v2h16V9zM4 15h16v-2H4v2z") }
    val Adjust: ImageVector by lazy { material("M12 2C6.49 2 2 6.49 2 12s4.49 10 10 10s10 -4.49 10 -10S17.51 2 12 2zM12 20c-4.41 0 -8 -3.59 -8 -8s3.59 -8 8 -8s8 3.59 8 8s-3.59 8 -8 8zM15 12c0 1.66 -1.34 3 -3 3s-3 -1.34 -3 -3s1.34 -3 3 -3s3 1.34 3 3z") }
    val RadioButtonChecked: ImageVector by lazy { material("M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10s10 -4.48 10 -10S17.52 2 12 2zM12 20c-4.42 0 -8 -3.58 -8 -8s3.58 -8 8 -8s8 3.58 8 8s-3.58 8 -8 8z", "M12 12m-5 0a5 5 0 1 1 10 0a5 5 0 1 1 -10 0") }
    val TripOrigin: ImageVector by lazy { material("M2 12C2 6.48 6.48 2 12 2s10 4.48 10 10s-4.48 10 -10 10S2 17.52 2 12zM12 18c3.31 0 6 -2.69 6 -6s-2.69 -6 -6 -6s-6 2.69 -6 6s2.69 6 6 6z") }
    val Commit: ImageVector by lazy { material("M16.9 11L16.9 11c-0.46 -2.28 -2.48 -4 -4.9 -4s-4.44 1.72 -4.9 4h0H2v2h5.1h0c0.46 2.28 2.48 4 4.9 4s4.44 -1.72 4.9 -4h0H22v-2H16.9zM12 15c-1.66 0 -3 -1.34 -3 -3s1.34 -3 3 -3s3 1.34 3 3S13.66 15 12 15z") }
    val VerticalAlignCenter: ImageVector by lazy { material("M8 19h3v4h2v-4h3l-4 -4l-4 4zM16 5h-3L13 1h-2v4L8 5l4 4l4 -4zM4 11v2h16v-2L4 11z") }
    val PushPin: ImageVector by lazy { material("M14 4v5c0 1.12 0.37 2.16 1 3H9c0.65 -0.86 1 -1.9 1 -3V4H14M17 2H7C6.45 2 6 2.45 6 3c0 0.55 0.45 1 1 1c0 0 0 0 0 0l1 0v5c0 1.66 -1.34 3 -3 3v2h5.97v7l1 1l1 -1v-7H19v-2c0 0 0 0 0 0c-1.66 0 -3 -1.34 -3 -3V4l1 0c0 0 0 0 0 0c0.55 0 1 -0.45 1 -1C18 2.45 17.55 2 17 2L17 2z") }
    val Link: ImageVector by lazy { material("M17 7h-4v2h4c1.65 0 3 1.35 3 3s-1.35 3 -3 3h-4v2h4c2.76 0 5 -2.24 5 -5s-2.24 -5 -5 -5zM11 15L7 15c-1.65 0 -3 -1.35 -3 -3s1.35 -3 3 -3h4L11 7L7 7c-2.76 0 -5 2.24 -5 5s2.24 5 5 5h4v-2zM8 11h8v2L8 13z") }

    private fun material(vararg paths: String): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
            for (path in paths) addPath(addPathNodes(path), fill = SolidColor(Color.Black))
        }.build()
}
