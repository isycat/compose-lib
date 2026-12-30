package com.isycat.compose.ditto

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.scrollToIndex
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.verticalScrollAxisRange
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupPositionProvider
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * One way to finish what is typed: its [text], a kind's [icon] and a [detail] at the right. In code a kind has a [mark]
 * in place of an icon, a letter on a tile of the icon's colour. A [picture] stands in the icon's place and size, in its own
 * colours, for what is told by its looks: a list draws its rows and composes none, so it is a painter.
 */
@Stable
public class Suggestion(
    public val text: String,
    public val detail: String = "",
    public val icon: ImageVector? = null,
    public val iconColor: Color = Color.Unspecified,
    public val mark: String = "",
    public val picture: Painter? = null,
) {
    @Deprecated("Kept for programs built against 1.0.17", level = DeprecationLevel.HIDDEN)
    public constructor(text: String, detail: String = "", icon: ImageVector? = null, iconColor: Color = Color.Unspecified, mark: String = "") : this(text, detail, icon, iconColor, mark, null)
}

/**
 * What is offered while something is typed, which never takes the keyboard: the field hands its keys to [keyed]. In a
 * plain field nothing is lit until Down, so Enter still keeps what was typed; with [firstLit], as in tags and code, the
 * first is. Tab takes the lit one or the first, Escape closes them.
 */
@Stable
public class Suggestions(private val firstLit: Boolean = false, internal val onTake: (Suggestion) -> Unit) {
    public var shown: List<Suggestion> by mutableStateOf(emptyList())
        private set
    internal var typed by mutableStateOf("")
        private set
    internal var lit by mutableIntStateOf(-1)

    /** Offers [these] for [typed]; none where the only one is what is typed already. */
    public fun offer(typed: String, these: List<Suggestion>) {
        if (typed == this.typed && these.map { it.text to it.picture } == shown.map { it.text to it.picture }) return
        this.typed = typed
        shown = if (these.singleOrNull()?.text == typed) emptyList() else these
        lit = if (firstLit && shown.isNotEmpty()) 0 else -1
    }

    public fun close() {
        shown = emptyList()
        lit = -1
    }

    internal fun take(suggestion: Suggestion) {
        close()
        onTake(suggestion)
    }

    /** Takes a key pressed in the field, or leaves it to the field: then false. */
    public fun keyed(event: KeyEvent): Boolean {
        if (shown.isEmpty()) return false
        when (event.key) {
            Key.DirectionDown -> lit = (lit + 1).mod(shown.size)
            Key.DirectionUp -> if (lit < 0) return false else lit = (lit - 1).mod(shown.size)
            Key.Enter, Key.NumPadEnter -> take(shown.getOrNull(lit) ?: return false)
            Key.Tab -> take(shown.getOrNull(lit) ?: shown.first())
            Key.Escape -> close()
            else -> return false
        }
        return true
    }
}

/** Shows [suggestions] under what they stand in, or where [place] says, as under a caret. */
@Composable
public fun SuggestionPopup(suggestions: Suggestions, width: Dp = 280.dp, most: Int = 8, place: PopupPositionProvider? = null) {
    if (suggestions.shown.isEmpty()) return
    val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
    Layer(place ?: remember(gap) { Beside(Side.Below, Along.Start, gap) }) {
        SuggestionBody(suggestions, width, most)
    }
}

@Composable
internal fun SuggestionBody(suggestions: Suggestions, width: Dp, most: Int) {
    val shown = suggestions.shown
    SuggestionList(shown, suggestions.lit, { suggestions.take(shown[it]) }, width = width, most = most, typed = suggestions.typed)
}

/**
 * What a [SuggestionPopup] shows, for a program that keeps the offers, the one [lit] (-1 for none) and the keys itself, and
 * has a popup of its own for it, as a code editor. The lit one is kept in sight; a press takes one, and never the
 * keyboard. Only the offers in sight are read, so thousands cost what a few do. A letter typed composes and lays out no
 * row again, only draws them: hand it the same [offers] while they stay the same.
 */
@Composable
public fun SuggestionList(
    offers: List<Suggestion>,
    lit: Int,
    onTake: (Int) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 280.dp,
    most: Int = 8,
    /** What is typed so far, whose letters are marked in each offer. */
    typed: String = "",
    /** Whether the offers are code, in its font. */
    code: Boolean = false,
    /** A line under the list, as which of how many is lit. */
    foot: String = "",
    /** The keys that [foot] names, “Enter” in “Enter to complete”, which are on keycaps there. */
    footKeys: List<String> = emptyList(),
) {
    val rows = remember { OfferRows() }
    rows.show(offers, lit, typed, with(LocalDensity.current) { Ditto.sizes.menuRow.roundToPx() }, most, with(LocalDensity.current) { FADE.roundToPx() })
    rows.onTake = onTake
    rows.foot = foot
    rows.footKeys = footKeys
    OfferBox(rows, modifier, width, code)
}

@Deprecated("Kept for programs built against 1.0.55", level = DeprecationLevel.HIDDEN)
@Composable
public fun SuggestionList(
    offers: List<Suggestion>, lit: Int, onTake: (Int) -> Unit, modifier: Modifier = Modifier, width: Dp = 280.dp, most: Int = 8,
    typed: String = "", code: Boolean = false, foot: String = "",
): Unit = SuggestionList(offers, lit, onTake, modifier, width, most, typed, code, foot, emptyList())

@Composable
private fun OfferBox(rows: OfferRows, modifier: Modifier, width: Dp, code: Boolean) = FloatingContent {
    Column(modifier.floating(Floating.Menu).width(width).padding(4.dp).focusProperties { canFocus = false }) {
        ScrollHints(rows, Modifier.weight(1f, fill = false)) {
            val ink = offerInk(code)
            val icons = offerIcons(rows)
            val graphics = LocalGraphicsContext.current
            val drawn = remember(graphics) { DrawnOffers(graphics) }
            val scope = rememberCoroutineScope()
            Layout(
                content = { repeat(rows.slots) { OfferRow(rows, it) } },
                Modifier.clipToBounds().scrollable(rows, Orientation.Vertical, reverseDirection = true).pointerHoverIcon(PointerIcon.Hand).pointerInput(rows) { rows.follow(this) }
                    .semantics {
                        // The rows out of sight are not made: a screen reader hears here how many there are, and scrolls to them.
                        collectionInfo = CollectionInfo(rows.rows, 1)
                        verticalScrollAxisRange = ScrollAxisRange({ rows.offset }, { rows.content - rows.viewport })
                        scrollBy { _, y -> scope.launch { rows.to(rows.offset + y) }; true }
                        scrollToIndex { at -> scope.launch { rows.to(at.toFloat() * rows.row) }; at in 0..<rows.rows }
                    }
                    .drawBehind { drawn.draw(this, rows, ink, icons) },
            ) { slots, constraints ->
                val high = constraints.constrainHeight(rows.natural)
                rows.seen(high)
                val made = slots.map { it.measure(Constraints.fixed(constraints.maxWidth, rows.row)) }
                layout(constraints.maxWidth, high) {
                    made.forEachIndexed { at, slot -> if (at < rows.filled) slot.place(0, at * rows.row - rows.cut) }
                }
            }
        }
        OfferFoot(rows)
    }
}

/**
 * [text] in its digits, one by one, and what stands between them, to be drawn from left to right.
 * None where that order may not hold or a sign may belong to the digit before it, as in Arabic, Hebrew and emoji: such a text is laid out whole.
 */
internal fun byDigits(text: String): List<String> = buildList {
    if (!text.all { it < '\u0300' || it in '\u2010'..'\u2027' || it in '\u2190'..'\u2BFF' }) return@buildList
    var from = 0
    for (at in 1..text.length) if (at == text.length || text[at] in '0'..'9' || text[from] in '0'..'9') {
        add(text.substring(from, at))
        from = at
    }
}

private fun SignFont?.on(text: String): AnnotatedString = AnnotatedString(text).let { this?.drawn(it) ?: it }

/** The line under the list, which tells which is lit: another at each arrow, laid out once each. */
@Composable
private fun OfferFoot(rows: OfferRows) {
    val shown by remember(rows) { derivedStateOf { rows.foot.isNotEmpty() } }
    if (!shown) return
    if (rows.footKeys.isNotEmpty()) {
        KeyedText(rows.foot, Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 4.dp), Ditto.type.caption, Ditto.colors.onSurfaceVariant, lines = 1, keys = rows.footKeys)
        return
    }
    val lines = LocalLines.current ?: rememberLines()
    val signs = LocalSigns.current
    val style = Ditto.type.caption
    val color = Ditto.colors.onSurfaceVariant
    Spacer(
        Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 4.dp).fillMaxWidth().height(with(LocalDensity.current) { style.lineHeight.toDp() })
            .semantics { this[SemanticsProperties.Text] = listOf(AnnotatedString(rows.foot)) }
            // By itself, so that the box and its shadow are not drawn again with it.
            .graphicsLayer()
            .drawBehind {
                val rtl = layoutDirection == LayoutDirection.Rtl
                // By its digits and what stands between them: an arrow changes a number, and nothing is laid out again for it.
                val parts = if (rtl) emptyList() else byDigits(rows.foot).map { lines.of(if (it[0] in '0'..'9') AnnotatedString(it) else signs.on(it), style, this, direction = layoutDirection) }
                val ends = parts.runningFold(0f) { at, part -> at + part.getHorizontalPosition(part.layoutInput.text.length, true) }
                if (parts.isNotEmpty() && ends.last() <= size.width) parts.forEachIndexed { at, part -> drawText(part, color, Offset(ends[at], 0f)) }
                else lines.within(size.width.toInt(), signs.on(rows.foot), style, this, layoutDirection).let { drawText(it, color, Offset(if (rtl) size.width - it.size.width else 0f, 0f)) }
            },
    )
}

/**
 * The offers a list shows, where it is scrolled and what the pointer is on. The places its rows stand in are composed once
 * and take their offers from here as they are drawn: a letter typed changes every row, and no composition or layout.
 */
@Stable
private class OfferRows private constructor(private val scroll: Scroll) : ScrollableState by scroll.state, ScrolledRows {
    constructor() : this(Scroll())

    private class Scroll {
        var at by mutableFloatStateOf(0f)
        var end by mutableIntStateOf(0)
        val state = ScrollableState { by ->
            val from = at
            at = (from + by).coerceIn(0f, end.toFloat())
            at - from
        }
    }

    private var offers by mutableStateOf<List<Suggestion>>(emptyList(), referentialEqualityPolicy())
    val shown: List<Suggestion> get() = offers
    private var lit by mutableIntStateOf(-1)
    var typed by mutableStateOf("")
        private set
    var count by mutableIntStateOf(0)
        private set

    /** One row's height, in pixels. */
    var row by mutableIntStateOf(1)
        private set
    private var most by mutableIntStateOf(1)
    private var fade = 0
    private var view by mutableIntStateOf(0)

    /** How many places for rows there are, never fewer than there were: one more than show at once, as two may show in part. */
    var slots by mutableIntStateOf(0)
        private set

    /** How far down the list the pointer is, and whether it is pressed there; not a number where it is not over it. */
    private var pointer by mutableFloatStateOf(Float.NaN)
    private var pressed by mutableStateOf(false)

    var onTake: (Int) -> Unit = {}
    var foot by mutableStateOf("")
    var footKeys by mutableStateOf(emptyList<String>())

    /** As high as the list is where it has the room. */
    val natural: Int get() = minOf(count, most) * row
    val scrolled: Int get() = scroll.at.roundToInt()
    val first: Int get() = scrolled / row

    /** How much of the first row in sight is scrolled away, and how many places have an offer: neither changes as a list scrolls by whole rows. */
    val cut: Int by derivedStateOf { scrolled % row }
    val filled: Int by derivedStateOf { minOf(slots, count - first) }

    override val rows: Int get() = count
    override val offset: Float get() = scroll.at
    override val viewport: Float get() = view.toFloat()
    override val content: Float get() = count.toFloat() * row
    override suspend fun to(offset: Float) {
        scroll.state.scrollBy(offset - scroll.at)
    }

    override val canScrollForward: Boolean by derivedStateOf { scroll.at < scroll.end }
    override val canScrollBackward: Boolean by derivedStateOf { scroll.at > 0f }

    fun show(offers: List<Suggestion>, lit: Int, typed: String, row: Int, most: Int, fade: Int) {
        val moved = offers !== this.offers || lit != this.lit || row != this.row || most != this.most
        if (offers.size != count || row != this.row || most != this.most) view = minOf(offers.size, most) * row
        this.offers = offers
        this.lit = lit
        this.typed = typed
        this.row = row
        this.most = most
        this.fade = fade
        count = offers.size
        slots = maxOf(slots, minOf(count, most) + 1)
        if (moved) reveal()
    }

    /** The list is laid out [high]: less than it asked for in a small window. */
    fun seen(high: Int) = Snapshot.withoutReadObservation {
        if (view == high) return@withoutReadObservation
        view = high
        reveal()
    }

    /** Scrolls as little as shows the lit row, the first where none is, clear of the fades at both ends. */
    private fun reveal() {
        val at = lit.coerceAtLeast(0)
        val end = (count * row - view).coerceAtLeast(0)
        scroll.end = end
        scroll.at = scroll.at.coerceAtLeast(((at + 1) * row + fade - view).toFloat()).coerceAtMost((at * row - fade).toFloat()).coerceIn(0f, end.toFloat())
    }

    /** The offer in the [slot]th place from the top; null where there is none. */
    fun offerIn(slot: Int): Suggestion? = offers.getOrNull(first + slot)

    fun icons(): Set<ImageVector> = buildSet { for (slot in 0..<slots) offerIn(slot)?.let { if (it.mark.isEmpty() && it.icon != null) add(it.icon) } }

    fun litIn(slot: Int): Boolean = first + slot == lit

    /** The step of tone the pointer lays over the row in the [slot]th place. */
    fun stateIn(slot: Int, colors: DittoColors): Color = if (first + slot != under(pointer)) Color.Transparent else if (pressed) colors.statePressed else colors.stateHover

    fun takeIn(slot: Int) = onTake(first + slot)

    /** The offer under [y] in the list, -1 for none: another as the list scrolls, though the pointer rests. */
    private fun under(y: Float): Int = if (y.isNaN()) -1 else ((y + scrolled) / row).toInt().takeIf { it in 0..<count } ?: -1

    /** What the pointer is on, and the offer it is pressed and let go on: rows show new offers as one types, and a press takes only the one it began on. */
    suspend fun follow(input: PointerInputScope) = input.awaitPointerEventScope {
        var begun: Pair<Int, Suggestion>? = null
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.first()
            val at = if (event.type == PointerEventType.Exit || change.isOutOfBounds(size, extendedTouchPadding)) -1 else under(change.position.y)
            // The list's own scrolling hears a movement after this: a finger that scrolls has come for no offer.
            if (begun != null && event.type == PointerEventType.Move) awaitPointerEvent(PointerEventPass.Final)
            when {
                change.changedToDown() -> if (at >= 0 && (change.type != PointerType.Mouse || event.buttons.isPrimaryPressed)) {
                    begun = at to offers[at]
                    change.consume()
                }
                change.changedToUp() -> {
                    val was = begun
                    begun = null
                    if (was != null) {
                        change.consume()
                        if (at == was.first && offers.getOrNull(at)?.text == was.second.text) onTake(at)
                    }
                }
                // Dragged off it, or taken by the list's scrolling.
                begun != null && (at != begun.first || change.isConsumed) -> begun = null
            }
            pointer = if (at >= 0 && (change.type == PointerType.Mouse || begun != null)) change.position.y else Float.NaN
            pressed = begun != null
        }
    }
}

/** What the rows are drawn with. */
private class OfferInk(val colors: DittoColors, val name: TextStyle, val detail: TextStyle, val mark: TextStyle, val icon: Dp, val lines: Lines) {
    val found: TextStyle = name.copy(fontWeight = FontWeight.Bold)

    // How wide each letter of the names is, bold ones too, and for which density; 0 where they are not all as wide.
    private var even = 0f
    private var evenAt: Density? = null

    /**
     * How wide each letter of [text] is, so that any part of it can be drawn by itself; 0 where its font's letters are not
     * all as wide, bold ones too, or some may be set as one sign.
     */
    fun each(text: String, density: Density): Float {
        for (at in text.indices) {
            val letter = text[at]
            if (letter !in '!'..'~') return 0f
            if (at > 0 && !letter.isLetterOrDigit() && !text[at - 1].isLetterOrDigit()) return 0f
        }
        if (evenAt?.density != density.density || evenAt?.fontScale != density.fontScale) {
            fun wide(text: String, style: TextStyle) = lines.of(AnnotatedString(text), style, density).getHorizontalPosition(text.length, true)
            val ten = wide("WWWWWWWWWW", name)
            even = if (wide("iiiiiiiiii", name) == ten && wide("WWWWWWWWWW", found) == ten && wide("iiiiiiiiii", found) == ten) ten / 10 else 0f
            evenAt = Density(density.density, density.fontScale)
        }
        return even
    }
}

@Composable
private fun offerInk(code: Boolean): OfferInk {
    val colors = Ditto.colors
    val type = Ditto.type
    val icon = Ditto.sizes.smallIcon
    val lines = LocalLines.current ?: rememberLines()
    return remember(colors, type, icon, lines, code) {
        OfferInk(
            colors, if (code) type.code.copy(fontSize = 12.sp) else type.body, type.small,
            type.caption.copy(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold), icon, lines,
        )
    }
}

/** The [slot]th place from the top, for a screen reader; the list draws them all at once. */
@Composable
private fun OfferRow(rows: OfferRows, slot: Int) = Spacer(
    remember(rows) {
        Modifier.semantics {
            val offer = rows.offerIn(slot) ?: return@semantics
            this[SemanticsProperties.Text] = if (offer.detail.isEmpty()) listOf(AnnotatedString(offer.text)) else listOf(AnnotatedString(offer.text), AnnotatedString(offer.detail))
            role = Role.Button
            onClick {
                rows.takeIn(slot)
                true
            }
        }
    },
)

/** The icons of the offers in sight, each made ready once; none in code, whose offers have a mark. */
@Composable
private fun offerIcons(rows: OfferRows): Map<ImageVector, VectorPainter> {
    val shown by remember(rows) { derivedStateOf { rows.icons() } }
    return shown.associateWith { key(it) { rememberVectorPainter(it) } }
}

/**
 * The rows as they were drawn last, each in a layer of its own: an arrow, or a list that scrolls, draws anew only the rows
 * that change, and puts the others where they are now.
 */
private class DrawnOffers(private val context: GraphicsContext) : RememberObserver {
    private data class Drawn(val offer: Suggestion, val typed: String, val lit: Boolean, val state: Color, val size: Size, val density: Float, val fontScale: Float, val towards: LayoutDirection, val ink: OfferInk, val icon: VectorPainter?)

    private class Row(val layer: GraphicsLayer, var drawn: Drawn?, var used: Boolean = false)

    private val rows = mutableListOf<Row>()

    private var last: Pair<List<Suggestion>, String>? = null

    fun draw(on: DrawScope, offers: OfferRows, ink: OfferInk, icons: Map<ImageVector, VectorPainter>) = with(on) {
        val size = Size(size.width, offers.row.toFloat())
        // The density itself: what a layer is recorded with may not be the scope that records it.
        val real = Density(density, fontScale)
        rows.forEach { it.used = false }
        val shown = ArrayList<Drawn>(offers.filled)
        for (slot in 0..<offers.filled) {
            if (slot * offers.row - offers.cut >= this.size.height) break
            val offer = offers.offerIn(slot) ?: break
            shown += Drawn(offer, offers.typed, offers.litIn(slot), offers.stateIn(slot, ink.colors), size, density, fontScale, layoutDirection, ink, icons[offer.icon])
        }
        // A letter typed changes them all, and a layer for each would only cost: they are kept from the next drawing on.
        val same = last?.let { (these, typed) -> these === offers.shown && typed == offers.typed } == true
        last = offers.shown to offers.typed
        if (!same) {
            shown.forEachIndexed { slot, drawn -> translate(top = (slot * offers.row - offers.cut).toFloat()) { draw(drawn.offer, size, drawn.typed, drawn.lit, drawn.state, ink, drawn.icon) } }
            return@with
        }
        // Those that stand as they were first, so that none of them is given to another.
        val found = shown.map { drawn -> rows.firstOrNull { !it.used && it.drawn == drawn }?.also { it.used = true } }
        shown.forEachIndexed { slot, drawn ->
            val row = found[slot] ?: (rows.firstOrNull { !it.used } ?: Row(context.createGraphicsLayer(), null).also { rows += it }).also {
                it.used = true
                it.drawn = drawn
                it.layer.record(real, layoutDirection, IntSize(size.width.toInt(), offers.row)) { draw(drawn.offer, size, drawn.typed, drawn.lit, drawn.state, ink, drawn.icon) }
            }
            translate(top = (slot * offers.row - offers.cut).toFloat()) { drawLayer(row.layer) }
        }
    }

    override fun onRemembered() = Unit
    override fun onAbandoned() = onForgotten()
    override fun onForgotten() {
        rows.forEach { context.releaseGraphicsLayer(it.layer) }
        rows.clear()
    }
}

private fun DrawScope.draw(offer: Suggestion, size: Size, typed: String, lit: Boolean, state: Color, ink: OfferInk, icon: VectorPainter?) {
    val colors = ink.colors
    val main = if (lit) colors.onPrimaryContainer else colors.onSurface
    val quiet = if (lit) main else colors.onSurfaceVariant
    val tint = if (offer.iconColor != Color.Unspecified) offer.iconColor else quiet
    val corner = CornerRadius(ROW_RADIUS.toPx())
    if (lit) drawRoundRect(colors.primaryContainer, size = size, cornerRadius = corner)
    if (state != Color.Transparent) drawRoundRect(state, size = size, cornerRadius = corner)
    val pad = 12.dp.toPx()
    val gap = 12.dp.toPx()
    val wide = size.width - pad * 2
    fun left(from: Float, wide: Float) = if (layoutDirection == LayoutDirection.Rtl) size.width - pad - from - wide else pad + from
    fun middle(high: Float) = ((size.height - high) / 2).roundToInt().toFloat()
    fun line(laid: TextLayoutResult, color: Color, from: Float) = drawText(laid, color, Offset(left(from, laid.size.width.toFloat()), middle(laid.size.height.toFloat())))
    var from = 0f
    if (offer.mark.isNotEmpty()) {
        val tile = 16.dp.toPx()
        drawRoundRect(tint.copy(alpha = 0.22f), Offset(left(0f, tile), middle(tile)), Size(tile, tile), CornerRadius(4.dp.toPx()))
        ink.lines.of(AnnotatedString(offer.mark), ink.mark, this).let { line(it, tint, ((tile - it.size.width) / 2).roundToInt().toFloat()) }
        from = tile + gap
    } else if (offer.picture != null) {
        val side = ink.icon.toPx()
        val own = offer.picture.intrinsicSize
        // As large as it fits in the icon's place, never stretched.
        val by = if (own.isSpecified && own.width > 0 && own.height > 0) side / maxOf(own.width, own.height) else 0f
        val shown = if (by > 0f) Size(own.width * by, own.height * by) else Size(side, side)
        translate(left(0f, side) + (side - shown.width) / 2, middle(shown.height)) { with(offer.picture) { draw(shown) } }
        from = side + gap
    } else if (icon != null) {
        val side = ink.icon.toPx()
        translate(left(0f, side), middle(side)) { with(icon) { draw(Size(side, side), colorFilter = ColorFilter.tint(tint)) } }
        from = side + gap
    }
    // The name has the room it asks for, and the detail what is left.
    val most = (wide - from).toInt()
    val hits = matched(offer.text, typed).orEmpty()
    val lit = if (lit) main else colors.primary
    val each = if (hits.isEmpty()) 0f else ink.each(offer.text, this)
    val plain = if (hits.isEmpty() || each > 0f) ink.lines.of(AnnotatedString(offer.text), ink.name, this, direction = layoutDirection).takeIf { it.size.width <= most } else null
    val named = plain ?: ink.lines.within(most, marked(offer.text, hits, lit), ink.name, this, layoutDirection)
    if (plain == null || hits.isEmpty()) line(named, main, from)
    else {
        // The letters found are drawn bold in place of the plain ones, so a letter typed lays out no name again.
        val start = left(from, plain.size.width.toFloat())
        val top = middle(plain.size.height.toFloat())
        val found = runs(hits)
        fun rest(at: Int) {
            if (at == found.size) return drawText(plain, main, Offset(start, top))
            clipRect(start + each * found[at].first, 0f, start + each * (found[at].last + 1), size.height, ClipOp.Difference) { rest(at + 1) }
        }
        rest(0)
        for (run in found) drawText(ink.lines.of(AnnotatedString(offer.text.substring(run)), ink.found, this), lit, Offset(start + each * run.first, top))
    }
    val room = (wide - from - named.size.width - gap).toInt()
    if (offer.detail.isNotEmpty() && room > 0) ink.lines.within(room, AnnotatedString(offer.detail), ink.detail, this, layoutDirection).let { line(it, quiet, wide - it.size.width) }
}

private val ROW_RADIUS = 12.dp
