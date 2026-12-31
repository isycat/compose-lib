package com.isycat.compose.ditto

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One of a [SelectField]'s options. [group] heads those that share it, in the order they come. */
@Stable
public class Option<T>(
    public val value: T,
    public val name: String,
    public val icon: ImageVector? = null,
    public val detail: String = "",
    public val group: String = "",
    /** What it looks like, where that says more than an icon: a line's style, a swatch. */
    public val picture: (@Composable () -> Unit)? = null,
    /** Its name in its own face, for a font. */
    public val font: FontFamily? = null,
    public val enabled: Boolean = true,
    /** A line stands over it in the list: where a group without a name begins. */
    public val line: Boolean = false,
    /** A colour the icon has of its own, as a kind of file's. */
    public val iconColor: Color = Color.Unspecified,
    /** Stands at its row's end in the list, as a cloud beside a font that is not on this computer yet, and [endTip] says what it means. */
    public val end: ImageVector? = null,
    public val endTip: String = "",
    /** Heard as its row comes into view, so that a long list reads only what is seen of it: a font, for its name in its own face. */
    public val onShown: (() -> Unit)? = null,
    /** How many there are of it, straight after its name in the list. */
    public val count: Int? = null,
    /** Why it can't be chosen now, in its row's tooltip while it is not [enabled]. */
    public val why: String = "",
) {
    /** What it is for, said as the pointer rests on its row. */
    public var tip: String = ""

    /** What the search finds it by besides its name, after those found by theirs: what it lies within, as the bones a bone hangs from. */
    public var within: String = ""

    /** Quieter words straight after its name in the list, as “in Arm” for a bone. What is to stand in line at the rows' ends, as a size, is [detail]. */
    public var beside: String = ""

    @Deprecated("Kept for programs built against 1.0.16", level = DeprecationLevel.HIDDEN)
    public constructor(
        value: T, name: String, icon: ImageVector? = null, detail: String = "", group: String = "", picture: (@Composable () -> Unit)? = null, font: FontFamily? = null, enabled: Boolean = true, line: Boolean = false,
        iconColor: Color = Color.Unspecified, end: ImageVector? = null, endTip: String = "", onShown: (() -> Unit)? = null, count: Int? = null,
    ) : this(value, name, icon, detail, group, picture, font, enabled, line, iconColor, end, endTip, onShown, count, "")

    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public constructor(
        value: T, name: String, icon: ImageVector? = null, detail: String = "", group: String = "", picture: (@Composable () -> Unit)? = null, font: FontFamily? = null, enabled: Boolean = true, line: Boolean = false,
        iconColor: Color = Color.Unspecified, end: ImageVector? = null, endTip: String = "", onShown: (() -> Unit)? = null,
    ) : this(value, name, icon, detail, group, picture, font, enabled, line, iconColor, end, endTip, onShown, null)

    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public constructor(
        value: T, name: String, icon: ImageVector? = null, detail: String = "", group: String = "", picture: (@Composable () -> Unit)? = null, font: FontFamily? = null, enabled: Boolean = true, line: Boolean = false,
        iconColor: Color,
    ) : this(value, name, icon, detail, group, picture, font, enabled, line, iconColor, null)

    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public constructor(
        value: T, name: String, icon: ImageVector? = null, detail: String = "", group: String = "", picture: (@Composable () -> Unit)? = null, font: FontFamily? = null, enabled: Boolean = true, line: Boolean,
    ) : this(value, name, icon, detail, group, picture, font, enabled, line, Color.Unspecified, null)

    @Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
    public constructor(
        value: T, name: String, icon: ImageVector? = null, detail: String = "", group: String = "", picture: (@Composable () -> Unit)? = null, font: FontFamily? = null, enabled: Boolean = true,
    ) : this(value, name, icon, detail, group, picture, font, enabled, false, Color.Unspecified, null)
}

/**
 * One choice from a list, for three or more that don't fit side by side. [chosen] is null where nothing is, or the things
 * chosen disagree, and [placeholder] shows. Up and Down change it without opening, letters jump to a match, and past
 * twelve options a search stands over them.
 *
 * [onPreview] hears the option lit while the list is open, to show it before it is chosen, and null as it closes
 * without a choice. [actions] (“New”, “Load from file…”) stand last, after a line.
 *
 * [filters] stand between the search and the list, to narrow it by more than its words: chips for the kinds of font, a
 * switch for those on this computer. The list has the options that [passes] lets through; the field knows them all.
 *
 * One that [warns] stands on amber with a warning's icon, as where something has to be chosen before the work can go on.
 */
@Composable
public fun <T> SelectField(
    options: List<Option<T>>,
    chosen: T?,
    onChoose: (T) -> Unit,
    name: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    error: String? = null,
    onPreview: ((T?) -> Unit)? = null,
    search: String = Ditto.words.search,
    actions: List<MenuItem> = emptyList(),
    /** Stands before what is chosen, whichever it is, to say what it is a choice of. */
    icon: ImageVector? = null,
    filters: (@Composable ColumnScope.() -> Unit)? = null,
    passes: (T) -> Boolean = { true },
    warns: Boolean = false,
    /** What the list says while it holds nothing at all: what would be in it, and why there is none. */
    empty: String = Ditto.words.noOptions,
    /** What is chosen though it is none of [options], as something that was deleted: its name stays in an amber line, with a warning sign whose tooltip is its [Option.why]. */
    gone: Option<T>? = null,
) {
    val listed = options.firstOrNull { it.value == chosen }
    val lost = gone.takeIf { listed == null }
    val now = listed ?: lost
    RowChoice(options.filter { it.enabled }.map { it.name to it.value }, listed?.name, enabled, onChoose)
    PressedField(
        name, now?.name.orEmpty(), modifier, enabled, error, if (warns) DittoIcons.Warning else icon ?: now?.icon,
        iconInk = if (warns) Ditto.colors.onWarningContainer else if (now == null) Ditto.colors.onSurfaceVariant else if (icon == null && now.iconColor != Color.Unspecified) now.iconColor else Ditto.colors.onSurface,
        picture = now?.picture, font = now?.font, placeholder = placeholder, list = true,
        warned = lost != null,
        trail = { if (lost != null) NotInList(lost.why.ifEmpty { Ditto.words.notInList(lost.name) }) },
        ground = if (warns) Ditto.colors.warningContainer else null, groundInk = Ditto.colors.onWarningContainer,
        onKey = { key, letter ->
            val at = options.indexOf(listed)
            val order = when {
                key == Key.DirectionDown -> (at + 1..options.lastIndex).toList()
                key == Key.DirectionUp -> (at - 1 downTo 0).toList()
                letter != null -> options.indices.map { (at + 1 + it).mod(options.size) }.filter { options[it].name.startsWith(letter, ignoreCase = true) }
                else -> return@PressedField false
            }
            val to = order.firstOrNull { options[it].enabled }
            to?.let { onChoose(options[it].value) }
            // A letter that no option begins with is the surroundings' to use, as for a tool.
            to != null || letter == null
        },
    ) { width, close ->
        Choices(options, chosen, onChoose, close, width, filters != null || options.size > MOST_UNSEARCHED, onPreview, search, actions, filters, passes, empty)
    }
}

/**
 * What a [SelectField] opens, for a choice with no field of its own, as a language from the foot of an editor: a list with a
 * search over it, opening on the option [chosen], where [place] says. A choice closes it.
 *
 * [foot] stands under a line below the list and doesn't scroll with it, as “Every .kt file” with its box; [onKey] hears each
 * key before the search does, for the foot's own.
 */
@Composable
public fun <T> SelectMenu(
    options: List<Option<T>>,
    chosen: T?,
    onChoose: (T) -> Unit,
    onClose: () -> Unit,
    place: PopupPositionProvider,
    search: String = Ditto.words.search,
    least: Dp = 200.dp,
    onPreview: ((T?) -> Unit)? = null,
    actions: List<MenuItem> = emptyList(),
    onKey: (KeyEvent) -> Boolean = { false },
    /** What the list says while it holds nothing at all: what would be in it, and why there is none. */
    empty: String = Ditto.words.noOptions,
    foot: (@Composable ColumnScope.() -> Unit)? = null,
): Unit = Layer(place, onClose, focusable = true) {
    Box(Modifier.onPreviewKeyEvent(onKey)) { Choices(options, chosen, onChoose, onClose, least, true, onPreview, search, actions, null, { true }, empty, foot) }
}

@Deprecated("Kept for programs built against 1.0.41", level = DeprecationLevel.HIDDEN)
@Composable
public fun <T> SelectMenu(
    options: List<Option<T>>, chosen: T?, onChoose: (T) -> Unit, onClose: () -> Unit, place: PopupPositionProvider, search: String = Ditto.words.search, least: Dp = 200.dp, onPreview: ((T?) -> Unit)? = null,
    actions: List<MenuItem> = emptyList(), onKey: (KeyEvent) -> Boolean = { false }, foot: (@Composable ColumnScope.() -> Unit)? = null,
): Unit = SelectMenu(options, chosen, onChoose, onClose, place, search, least, onPreview, actions, onKey, Ditto.words.noOptions, foot)

/** A press in it leaves the keys with the search. */
private fun Modifier.leavesKeysTo(search: FocusRequester) = pointerInput(search) {
    awaitPointerEventScope { while (true) if (awaitPointerEvent(PointerEventPass.Final).type == PointerEventType.Release) search.requestFocus() }
}

/** The list a [SelectField], a [SelectMenu] or a [Field] that knows its names opens. */
@Composable
internal fun <T> Choices(
    options: List<Option<T>>, chosen: T?, onChoose: (T) -> Unit, close: () -> Unit, width: Dp, searched: Boolean, onPreview: ((T?) -> Unit)?, search: String, actions: List<MenuItem>,
    filters: (@Composable ColumnScope.() -> Unit)?, passes: (T) -> Boolean, empty: String, foot: (@Composable ColumnScope.() -> Unit)? = null,
    /** The keys of the field that keeps the keyboard, where there is no search. */
    field: FieldKeys? = null,
) {
    var query by remember { mutableStateOf("") }
    fun matching(): List<Option<T>> {
        val all = options.filter { passes(it.value) }
        if (query.isBlank()) return all
        val named = all.mapNotNull { option -> matchScore(option.name, query)?.let { option to it } }.sortedByDescending { it.second }.map { it.first }
        val words = query.trim()
        return named + (all - named.toSet()).filter { it.within.contains(words, ignoreCase = true) }
    }
    val asked = query
    val shown = matching()
    val entries = buildList<MenuEntry> {
        var group = ""
        shown.forEach { option ->
            if (option.line && query.isBlank()) add(MenuLine)
            if (option.group != group && query.isBlank()) {
                group = option.group
                if (group.isNotEmpty()) add(MenuHeading(group))
            }
            add(
                MenuItem(
                    option.name, option.icon, option.detail, checked = option.value == chosen, enabled = option.enabled, why = option.why, picture = option.picture, font = option.font, iconColor = option.iconColor, detail = listOfNotNull(option.count?.toString(), option.beside.ifEmpty { null }).joinToString("  "), about = option.tip,
                    onLit = onPreview?.let { show -> { show(option.value) } }, onClick = { onChoose(option.value) },
                ).apply {
                    end = option.end?.let { it to option.endTip }
                    onShown = option.onShown
                },
            )
        }
        if (shown.isEmpty()) add(MenuHeading(if (options.isEmpty()) empty else Ditto.words.nothingByThatName))
        if (actions.isNotEmpty()) {
            add(MenuLine)
            addAll(actions)
        }
    }
    val at = entries.indexOfFirst { it is MenuItem && it.checked }
    val keys = remember { FocusRequester() }
    val finder = remember { FocusRequester() }
    // As wide as all of them ask for, whatever is found among them.
    val all = remember { entries }
    val least = maxOf(width, if (all.size > ALL_DRAWN) widestOf(all) else 0.dp, if (filters != null) FILTERED else 0.dp)
    if (!searched && field == null) LaunchedEffect(Unit) { keys.requestFocus() }
    MenuBody(
        entries, close, Modifier.heightIn(max = LocalListRoom.current).focusRequester(keys), least = least, most = 12, lit = if (query.isBlank()) at else 0, field = field, asked = query, foot = foot?.let { drawn -> { Column(Modifier.fillMaxWidth().leavesKeysTo(finder), content = drawn) } },
        onLeave = {
            onPreview?.invoke(null)
            close()
        },
        head = if (!searched) null else { taken ->
            SearchField(query, { query = it }, search, Modifier.fillMaxWidth().padding(bottom = 4.dp).focusRequester(finder), focused = true, onKey = { event ->
                // Enter may come before what was typed is drawn: it takes what the words find now, not what the last frame listed.
                if (query != asked && event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
                    matching().firstOrNull()?.takeIf { it.enabled }?.let {
                        close()
                        onChoose(it.value)
                    }
                    true
                } else {
                    taken(event)
                }
            })
            if (filters != null) Column(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp).leavesKeysTo(finder),
                Arrangement.spacedBy(6.dp), content = filters,
            )
        },
    )
}

@Deprecated("Kept for programs built against 1.0.64", level = DeprecationLevel.HIDDEN)
@Composable
public fun <T> SelectField(
    options: List<Option<T>>, chosen: T?, onChoose: (T) -> Unit, name: String, modifier: Modifier = Modifier, placeholder: String = "", enabled: Boolean = true, error: String? = null,
    onPreview: ((T?) -> Unit)? = null, search: String = Ditto.words.search, actions: List<MenuItem> = emptyList(), icon: ImageVector? = null, filters: (@Composable ColumnScope.() -> Unit)? = null,
    passes: (T) -> Boolean = { true }, warns: Boolean = false, empty: String = Ditto.words.noOptions,
): Unit = SelectField(options, chosen, onChoose, name, modifier, placeholder, enabled, error, onPreview, search, actions, icon, filters, passes, warns, empty, null)

@Deprecated("Kept for programs built against 1.0.41", level = DeprecationLevel.HIDDEN)
@Composable
public fun <T> SelectField(
    options: List<Option<T>>, chosen: T?, onChoose: (T) -> Unit, name: String, modifier: Modifier = Modifier, placeholder: String = "", enabled: Boolean = true, error: String? = null,
    onPreview: ((T?) -> Unit)? = null, search: String = Ditto.words.search, actions: List<MenuItem> = emptyList(), icon: ImageVector? = null, filters: (@Composable ColumnScope.() -> Unit)? = null,
    passes: (T) -> Boolean = { true }, warns: Boolean = false,
): Unit = SelectField(options, chosen, onChoose, name, modifier, placeholder, enabled, error, onPreview, search, actions, icon, filters, passes, warns, Ditto.words.noOptions, null)

/** As it was in 1.0.8, for programs compiled against that. */
@Deprecated("Has filters and passes", level = DeprecationLevel.HIDDEN)
@Composable
public fun <T> SelectField(
    options: List<Option<T>>, chosen: T?, onChoose: (T) -> Unit, name: String, modifier: Modifier = Modifier, placeholder: String = "", enabled: Boolean = true, error: String? = null,
    onPreview: ((T?) -> Unit)? = null, search: String = Ditto.words.search, actions: List<MenuItem> = emptyList(), icon: ImageVector? = null,
): Unit = SelectField(options, chosen, onChoose, name, modifier, placeholder, enabled, error, onPreview, search, actions, icon, null, { true })

@Deprecated("Kept for programs built against 1.0.10", level = DeprecationLevel.HIDDEN)
@Composable
public fun <T> SelectField(
    options: List<Option<T>>, chosen: T?, onChoose: (T) -> Unit, name: String, modifier: Modifier = Modifier, placeholder: String = "", enabled: Boolean = true, error: String? = null,
    onPreview: ((T?) -> Unit)? = null, search: String = Ditto.words.search, actions: List<MenuItem> = emptyList(), icon: ImageVector? = null, filters: (@Composable ColumnScope.() -> Unit)? = null,
    passes: (T) -> Boolean = { true },
): Unit = SelectField(options, chosen, onChoose, name, modifier, placeholder, enabled, error, onPreview, search, actions, icon, filters, passes, false)

internal const val MOST_UNSEARCHED = 12

/** How wide a list with filters is at least, so that chips stand several to a line. */
private val FILTERED = 344.dp

/** A field that is pressed rather than typed in, with what it opens under it: it has the arrow, and the ring while that is open. */
@Composable
internal fun PressedField(
    name: String,
    value: String,
    modifier: Modifier,
    enabled: Boolean,
    error: String?,
    icon: ImageVector? = null,
    /** The [icon]'s, where it is of the value chosen: then as small as the arrow. */
    iconInk: Color? = null,
    picture: (@Composable () -> Unit)? = null,
    font: FontFamily? = null,
    placeholder: String = "",
    /** Says that [value] stands for nothing chosen, as a colour's “None”: as quiet as the [placeholder]. */
    unset: Boolean = false,
    /** Has a line in the colour of a warning round it, until it has the focus. */
    warned: Boolean = false,
    arrow: Boolean = true,
    onKey: (Key, String?) -> Boolean = { _, _ -> false },
    trail: @Composable RowScope.() -> Unit = {},
    /** Fills the whole field, its text then black or white on it, whichever reads. */
    ground: Color? = null,
    /** What is written on [ground], in place of black or white. */
    groundInk: Color? = null,
    side: Side = Side.Below,
    gap: Int = 4,
    /** What it opens is a list of options under it. */
    list: Boolean = false,
    /** Hears a press in place of opening something. */
    onPress: (() -> Unit)? = null,
    opened: @Composable (width: Dp, close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    var width by remember { mutableIntStateOf(0) }
    val around = remember { PanelAround() }
    val source = remember { MutableInteractionSource() }
    val pointed by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val byKeys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val density = LocalDensity.current
    val ink = ground?.let { groundInk ?: if (it.luminance() > 0.35f) Color.Black else Color.White }
    WithReason(error, room = false, modifier) {
        Box {
            FieldFrame(
                ringOf(error != null, open || focused && byKeys, pointed, warned = warned),
                Modifier.fillMaxWidth().onSizeChanged { width = it.width }.then(if (list) Modifier.tellsWhere(around) else Modifier).then(if (onPress == null) Modifier.opensMenu() else Modifier.leavesKeyboard(keeps = true)).semantics {
                    contentDescription = name
                    stateDescription = value
                }.onKeyEvent {
                    if (it.type != KeyEventType.KeyDown || open) return@onKeyEvent false
                    onKey(it.key, it.utf16CodePoint.takeIf { code -> !it.isCtrlPressed && !it.isMetaPressed && !it.isAltPressed && code > ' '.code && code < 0xE000 }?.toChar()?.toString())
                }.then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier).clickable(source, null, enabled, role = if (onPress == null) Role.DropdownList else Role.Button) { if (onPress != null) onPress() else open = !open }
                    .then(PressElement(source, enabled) { open = !open }),
                enabled,
                ground = ground ?: Ditto.colors.well,
                lead = {
                    if (picture != null) picture()
                    if (icon != null) Icon(icon, null, size = if (iconInk == null) Ditto.controlIcon else Ditto.fieldIcon, tint = iconInk ?: Ditto.colors.onSurfaceVariant)
                },
                trail = {
                    trail()
                    if (arrow) Icon(DittoIcons.KeyboardArrowDown, null, size = Ditto.fieldIcon, tint = ink ?: Ditto.colors.onSurfaceVariant)
                },
            ) {
                Text(
                    value.ifEmpty { placeholder.ifEmpty { Ditto.words.mixed } }, Modifier.weight(1f), if (font == null) Ditto.fieldText else Ditto.fieldText.copy(fontFamily = font),
                    ink ?: if (value.isEmpty() || unset) Ditto.colors.onSurfaceVariant else Ditto.colors.onSurface,
                )
            }
            if (open) {
                val away = with(density) { gap.dp.roundToPx() }
                val panel = LocalPanelAround.current.takeIf { side == Side.Left }
                if (list) FieldList(around, { open = false }) { opened(with(density) { width.toDp() }) { open = false } }
                else Layer(remember(side, away, panel) { Beside(side, Along.Start, away, clear = panel) }, { open = false }, focusable = true) {
                    opened(with(density) { width.toDp() }) { open = false }
                }
            }
        }
    }
}
