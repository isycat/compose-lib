// The colours of the ditto design standard (its tokens.json), and the only file of the parts with a colour in it.
package com.isycat.compose.ditto

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Every colour the parts are drawn in. A program that has not moved to a [Scheme] yet gives its own, as a copy of one with what differs. */
@Immutable
public data class DittoColors(
    /** The one main action, the chosen option, focus rings, links and panel headings. Text or icons on any surface token. */
    public val primary: Color,
    /** Text and icons on primary. */
    public val onPrimary: Color,
    /** The active tool, the lit row in a popup. The same as [secondaryContainer]: everything chosen has one colour. */
    public val primaryContainer: Color,
    /** Text and icons on primaryContainer. */
    public val onPrimaryContainer: Color,
    /** Selected rows, selected chips, the rail's pill. */
    public val secondaryContainer: Color,
    /** Text and icons on secondaryContainer. */
    public val onSecondaryContainer: Color,
    /** Second voice: things that come from outside, such as a board, a remote, a linked document. */
    public val tertiary: Color,
    /** Ground of tertiary badges. */
    public val tertiaryContainer: Color,
    /** Text on tertiary-container. */
    public val onTertiaryContainer: Color,
    /** The icon family's violet. Icons, splash art and glow only, never text or controls. */
    public val violet: Color,
    /** Window ground, viewport, the front tab. */
    public val surface: Color,
    /** Wells: every field, slider track, code block. */
    public val surfaceLowest: Color,
    /** Docked panels, page cards. Under floating. */
    public val surfaceLow: Color,
    /** The title bar. Under bar and popup. */
    public val surfaceContainer: Color,
    /** Hover on surface-low. Popups in Contrast. */
    public val surfaceHigh: Color,
    /** Hover on raised things, unselected segments, tooltips. */
    public val surfaceHighest: Color,
    /** The lifted row or tab while it is dragged. */
    public val surfaceBright: Color,
    /** Body text, values, titles on every surface token. */
    public val onSurface: Color,
    /** Labels, captions, resting icons on every surface token. */
    public val onSurfaceVariant: Color,
    /** Borders that carry meaning: unchecked boxes, hovered fields. 3:1 on every surface token. */
    public val outline: Color,
    /** Hairlines: rules, the outline of a resting chip, a divider between sections. */
    public val outlineVariant: Color,
    /** Snackbars on pages. */
    public val inverseSurface: Color,
    /** Text on inverse-surface. */
    public val inverseOnSurface: Color,
    /** Something failed. Never for a warning. */
    public val error: Color,
    /** Ground of error badges and the recording state. */
    public val errorContainer: Color,
    /** Text on error-container. */
    public val onErrorContainer: Color,
    /** Worth knowing, nothing failed. Drivable marks. */
    public val warning: Color,
    /** Ground of warning notices and badges. */
    public val warningContainer: Color,
    /** Text on warning-container. */
    public val onWarningContainer: Color,
    /** Done, connected, up to date. Always with a word or an icon. */
    public val success: Color,
    /** Ground of success badges. */
    public val successContainer: Color,
    /** X: gizmo, grid axis, the letter of an X field. */
    public val axisX: Color,
    /** Y, as above. */
    public val axisY: Color,
    /** Z, as above. */
    public val axisZ: Color,
    /** The thin line at a panel's edge beside a value that was changed. */
    public val changed: Color,
    /** Selection outline in a viewport full of coloured things (moonshine). Lavender elsewhere. */
    public val pick: Color,
    /** What a cut takes away, drawn see-through. */
    public val cut: Color,
    /** Construction geometry and constraints. */
    public val constructing: Color,
    /** Code: the ground behind it. isycat. */
    public val syntaxGround: Color,
    /** Code: the line the caret is on. isycat. */
    public val syntaxLine: Color,
    /** Code: plain text and operators. isycat. */
    public val syntaxText: Color,
    /** Code: keywords, bold. isycat. */
    public val syntaxKeyword: Color,
    /** Code: the name where a function is declared. isycat. */
    public val syntaxDeclaration: Color,
    /** Code: a function where it is called. isycat. */
    public val syntaxFunction: Color,
    /** Code: static and companion functions, in italics. isycat. */
    public val syntaxStatic: Color,
    /** Code: fields and properties. isycat. */
    public val syntaxField: Color,
    /** Code: local variables. isycat. */
    public val syntaxLocal: Color,
    /** Code: parameters. isycat. */
    public val syntaxParameter: Color,
    /** Code: annotations. isycat. */
    public val syntaxAnnotation: Color,
    /** Code: types and type parameters. isycat. */
    public val syntaxType: Color,
    /** Code: strings. isycat. */
    public val syntaxString: Color,
    /** Code: numbers. isycat. */
    public val syntaxNumber: Color,
    /** Code: comments, in italics. isycat. */
    public val syntaxComment: Color,
    /** Code: ground of an added line. isycat. */
    public val syntaxAdded: Color,
    /** Code: ground of a changed line. isycat. */
    public val syntaxModified: Color,
    /** Laid over any surface under the pointer. */
    public val stateHover: Color,
    /** Laid over any surface while pressed. */
    public val statePressed: Color,
    /** The one ground of every panel, bar, menu and popup: 90%, never blurred. Solid in Contrast. */
    public val glass: Color,
    /** The ground of every dialog, 80%, with what lies behind it blurred ([Backdrop]). Where nothing blurs, dialogs take [glass]. */
    public val dialog: Color,
    /** A card on the window's own ground. */
    public val card: Color,
    /** The thin line round what floats over a viewport or canvas, and round menus and dialogs. Never round a card, a page area or a docked panel. */
    public val line: Color,
    /** The 2 px line round a panel, bar or box that ends in an answer: the full accent, with an 18 px glow of the accent at 22%. Takes the place of line. */
    public val lineTool: Color,
    /** Fields, tracks and segment troughs inside a see-through panel. */
    public val well: Color,
    /** A resting button inside a see-through panel. */
    public val raised: Color,
    /** Words and icons on primaryContainer, and the word of the current tab. */
    public val accentText: Color,
    /** The outline of a resting field. Clear in Dark, a breath in Light, drawn in Contrast. */
    public val edge: Color,
    /** Behind a dialog that must be answered. */
    public val scrim: Color,
    /** The halo of expression level 3. Nowhere else. */
    public val glow: Color,
)

/** What is selected, in the dark scheme. */
private val Selected = Color(0xFF4A3A6E)

/** What is selected, in the light scheme. */
private val SelectedLight = Color(0xFFE4DEF6)

/** Under a choice that is made and means off or none: as plain to see as what is chosen, without its violet. */
internal val DittoColors.quietChosen: Color get() = when (primaryContainer) {
    Selected -> Color(0xFF4B4A63)
    SelectedLight -> outlineVariant
    else -> primaryContainer
}

/** The standard's `track`: fills of what is not selected, such as a switch that is off or the track of a slider. Greyer than [Selected] in the dark scheme, darker than [SelectedLight] in the light one, elsewhere the same as [DittoColors.primaryContainer]. */
internal val DittoColors.track: Color get() = when (primaryContainer) {
    Selected -> Color(0xFF37364B)
    SelectedLight -> Color(0xFFC9C0E2)
    else -> primaryContainer
}

/** The knob of a switch that is off, on [track]. On a light ground it is the accent, as [onSurface] would be a black spot there. */
internal val DittoColors.knob: Color get() = if (surface.luminance() > 0.5f) primary else onSurface

/** How far along a number stands in its field, laid on at [FIELD_FILL]: in the dark scheme between [track] and [Selected] and a little lighter, so that a full field reads as filled. */
internal val DittoColors.fieldFill: Color get() = if (primaryContainer == Selected) Color(0xFF4D456B) else primaryContainer

/** The line at the foot of [fieldFill], quieter than the number in the dark scheme. */
internal val DittoColors.fieldLine: Color get() = if (primaryContainer == Selected) primary.copy(alpha = 0.63f) else primary

/** [fieldLine] under the pointer and while it is dragged. */
internal val DittoColors.fieldLineLit: Color get() = if (primaryContainer == Selected) primary.copy(alpha = 0.95f) else primary

public val DarkColors: DittoColors = DittoColors(
    primary = Color(0xFFBCB1F1),
    onPrimary = Color(0xFF1F1650),
    primaryContainer = Selected,
    onPrimaryContainer = Color(0xFFE4DDFF),
    secondaryContainer = Selected,
    onSecondaryContainer = Color(0xFFE4DDFF),
    tertiary = Color(0xFF9FD0E0),
    tertiaryContainer = Color(0xFF1E4652),
    onTertiaryContainer = Color(0xFFC7ECF9),
    violet = Color(0xFF8F63FF),
    surface = Color(0xFF111118),
    surfaceLowest = Color(0xFF0D0C13),
    surfaceLow = Color(0xFF15151D),
    surfaceContainer = Color(0xFF1D1C28),
    surfaceHigh = Color(0xFF242330),
    surfaceHighest = Color(0xFF2B2A3A),
    surfaceBright = Color(0xFF313040),
    onSurface = Color(0xFFECEBF5),
    onSurfaceVariant = Color(0xFFA9A7C1),
    outline = Color(0xFF7E7C96),
    outlineVariant = Color(0xFF363545),
    inverseSurface = Color(0xFFECEBF5),
    inverseOnSurface = Color(0xFF1D1C28),
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF5C1A24),
    onErrorContainer = Color(0xFFFFD9DE),
    warning = Color(0xFFF2C14E),
    warningContainer = Color(0xFF4A3B12),
    onWarningContainer = Color(0xFFFFE3A3),
    success = Color(0xFF9FD9A8),
    successContainer = Color(0xFF1F3D2B),
    axisX = Color(0xFFE5534B),
    axisY = Color(0xFF57AB5A),
    axisZ = Color(0xFF6B9CF6),
    changed = Color(0xFFF0A050),
    pick = Color(0xFFFFB35C),
    cut = Color(0xFFDC5050),
    constructing = Color(0xFFDAAA3F),
    syntaxGround = Color(0xFF131212),
    syntaxLine = Color(0xFF1F1E1F),
    syntaxText = Color(0xFFCCCCCC),
    syntaxKeyword = Color(0xFF9A74B1),
    syntaxDeclaration = Color(0xFFDDDDDD),
    syntaxFunction = Color(0xFFC0A5DC),
    syntaxStatic = Color(0xFFD8CAF3),
    syntaxField = Color(0xFFDFD1FA),
    syntaxLocal = Color(0xFFC8B9EA),
    syntaxParameter = Color(0xFFE5E5E5),
    syntaxAnnotation = Color(0xFFA9A0E2),
    syntaxType = Color(0xFF4D9DC1),
    syntaxString = Color(0xFF9B8DC6),
    syntaxNumber = Color(0xFFAF9BD2),
    syntaxComment = Color(0xFF8A87BE),
    syntaxAdded = Color(0xFF1D2B1D),
    syntaxModified = Color(0xFF1F303B),
    stateHover = Color(0x1C968CD7),
    statePressed = Color(0x2E968CD7),
    glass = Color(0xE615151D),
    dialog = Color(0xCC15151D),
    card = Color(0xC71D1C28),
    line = Color(0xB849475E),
    lineTool = Color(0xFFBCB1F1),
    well = Color(0x4C000000),
    raised = Color(0x1F756D9D),
    accentText = Color(0xFFD3CAF5),
    edge = Color(0x00000000),
    scrim = Color(0x6608080C),
    glow = Color(0x8C8F63FF),
)

public val LightColors: DittoColors = DittoColors(
    primary = Color(0xFF5D50A8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = SelectedLight,
    onPrimaryContainer = Color(0xFF1D1A33),
    secondaryContainer = SelectedLight,
    onSecondaryContainer = Color(0xFF1D1A33),
    tertiary = Color(0xFF2E6574),
    tertiaryContainer = Color(0xFFC7ECF9),
    onTertiaryContainer = Color(0xFF001F27),
    violet = Color(0xFF7A4DF0),
    surface = Color(0xFFFCF8FF),
    surfaceLowest = Color(0xFFFFFFFF),
    surfaceLow = Color(0xFFF6F2FC),
    surfaceContainer = Color(0xFFF0ECF6),
    surfaceHigh = Color(0xFFEBE6F1),
    surfaceHighest = Color(0xFFE5E0EB),
    surfaceBright = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B22),
    onSurfaceVariant = Color(0xFF48454F),
    outline = Color(0xFF79767F),
    outlineVariant = Color(0xFFCAC4D0),
    inverseSurface = Color(0xFF313037),
    inverseOnSurface = Color(0xFFF3EFF7),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    warning = Color(0xFF7A5900),
    warningContainer = Color(0xFFFFDF9E),
    onWarningContainer = Color(0xFF261A00),
    success = Color(0xFF1F6C3B),
    successContainer = Color(0xFFC8EFD3),
    axisX = Color(0xFFC62828),
    axisY = Color(0xFF2E7D32),
    axisZ = Color(0xFF1D5FD6),
    changed = Color(0xFFB45F00),
    pick = Color(0xFFB45F00),
    cut = Color(0xFFB3261E),
    constructing = Color(0xFF7A5900),
    syntaxGround = Color(0xFFFBFAFF),
    syntaxLine = Color(0xFFF1EEFB),
    syntaxText = Color(0xFF33313C),
    syntaxKeyword = Color(0xFF6D3F8A),
    syntaxDeclaration = Color(0xFF1C1B22),
    syntaxFunction = Color(0xFF6A3FA0),
    syntaxStatic = Color(0xFF57408F),
    syntaxField = Color(0xFF4B3A86),
    syntaxLocal = Color(0xFF53439A),
    syntaxParameter = Color(0xFF2B2933),
    syntaxAnnotation = Color(0xFF5A4BB0),
    syntaxType = Color(0xFF1F6787),
    syntaxString = Color(0xFF5F4FA0),
    syntaxNumber = Color(0xFF66509A),
    syntaxComment = Color(0xFF6360A0),
    syntaxAdded = Color(0xFFDCF3DC),
    syntaxModified = Color(0xFFD9ECF7),
    stateHover = Color(0x121C1B22),
    statePressed = Color(0x1F1C1B22),
    glass = Color(0xE6F6F2FC),
    dialog = Color(0xCCF6F2FC),
    card = Color(0xC7F0ECF6),
    line = Color(0xB8B9B2CC),
    lineTool = Color(0xFF5849B8),
    well = Color(0x9EFFFFFF),
    raised = Color(0x171C1B22),
    accentText = Color(0xFF3D3186),
    edge = Color(0x1A1C1B22),
    scrim = Color(0x661C1B22),
    glow = Color(0x597A4DF0),
)

public val ContrastColors: DittoColors = DittoColors(
    primary = Color(0xFFD9D0FF),
    onPrimary = Color(0xFF0B0430),
    primaryContainer = Color(0xFF45435F),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF45435F),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = Color(0xFFBDEEFF),
    tertiaryContainer = Color(0xFF123C48),
    onTertiaryContainer = Color(0xFFFFFFFF),
    violet = Color(0xFFB79BFF),
    surface = Color(0xFF08080C),
    surfaceLowest = Color(0xFF000000),
    surfaceLow = Color(0xFF0D0D13),
    surfaceContainer = Color(0xFF14131C),
    surfaceHigh = Color(0xFF1C1B26),
    surfaceHighest = Color(0xFF262533),
    surfaceBright = Color(0xFF33313F),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFD8D6EA),
    outline = Color(0xFFB9B7D0),
    outlineVariant = Color(0xFF8D8BA6),
    inverseSurface = Color(0xFFFFFFFF),
    inverseOnSurface = Color(0xFF000000),
    error = Color(0xFFFFD2CF),
    errorContainer = Color(0xFF6B0F1C),
    onErrorContainer = Color(0xFFFFFFFF),
    warning = Color(0xFFFFD66E),
    warningContainer = Color(0xFF4D3A00),
    onWarningContainer = Color(0xFFFFFFFF),
    success = Color(0xFFB9F5C2),
    successContainer = Color(0xFF133A22),
    axisX = Color(0xFFFF8080),
    axisY = Color(0xFF8DF07F),
    axisZ = Color(0xFF86B0FF),
    changed = Color(0xFFFFC98A),
    pick = Color(0xFFFFC98A),
    cut = Color(0xFFFF8A8A),
    constructing = Color(0xFFFFD66E),
    syntaxGround = Color(0xFF000000),
    syntaxLine = Color(0xFF1C1B26),
    syntaxText = Color(0xFFFFFFFF),
    syntaxKeyword = Color(0xFFD9B8F0),
    syntaxDeclaration = Color(0xFFFFFFFF),
    syntaxFunction = Color(0xFFDCC8F5),
    syntaxStatic = Color(0xFFECE2FF),
    syntaxField = Color(0xFFEFE6FF),
    syntaxLocal = Color(0xFFE2D7FB),
    syntaxParameter = Color(0xFFFFFFFF),
    syntaxAnnotation = Color(0xFFCFC8FF),
    syntaxType = Color(0xFF9ED8F2),
    syntaxString = Color(0xFFCBBFF0),
    syntaxNumber = Color(0xFFD8C9F5),
    syntaxComment = Color(0xFFBAB7EA),
    syntaxAdded = Color(0xFF0D2A0D),
    syntaxModified = Color(0xFF0C2A3D),
    stateHover = Color(0x24FFFFFF),
    statePressed = Color(0x38FFFFFF),
    glass = Color(0xFF14131C),
    dialog = Color(0xFF14131C),
    card = Color(0xFF14131C),
    line = Color(0xFFB9B7D0),
    lineTool = Color(0xFFFFFFFF),
    well = Color(0xFF000000),
    raised = Color(0xFF262533),
    accentText = Color(0xFFFFFFFF),
    edge = Color(0xFF8D8BA6),
    scrim = Color(0xBF000000),
    glow = Color(0x00000000),
)

/** What is picked in a sketch, in every scheme: its curves, points, regions and signs. */
public val DittoColors.sketchPicked: Color get() = Color(0xFFFFB86B)

/** X, Y and Z of the handles on a model and of the view cube, the same in every scheme as they lie on the model: dittoCAD's own. */
internal val HandleAxes = listOf(Color(0xFFE5534B), Color(0xFF57AB5A), Color(0xFF539BF5))

/** What a node's title stands on: [of] the kind of work it does, deeper and greyer than any socket so the two are never read as each other. */
internal fun nodeGround(of: Color): Color = lerp(Color(0xFF15151D), of, 0.62f)
internal val NodeGrounds = listOf(0xFF1F8A70, 0xFF8A8433, 0xFF5F6885, 0xFFA8681E, 0xFFB0486B, 0xFF9E3FA8, 0xFF2E8B57).map(::Color)
