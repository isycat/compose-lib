package com.isycat.compose.ditto

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Where what is dragged in a list is let go: beside the row [at], or into it. */
public data class Drop<K>(val at: K, val where: Where) {
    public enum class Where { Before, Into, After }
}

/** What is carried: [keys] taken hold of by [by], drawn as [face] from where it [stood]. */
private class Lifted<K>(
    val keys: List<K>, val by: K, val stood: Rect, val at: Offset, val pointer: Offset, val drop: Drop<K>?, val refused: String?,
    /** Over another part of the window that takes it. */
    val away: Boolean = false,
)

/**
 * [rows], put in another order by dragging, and only so: there is no handle, and no moving up or down. The whole row carries
 * once it has gone 8, by touch once it was held 280 ms, all the [chosen] ones with it; Escape puts it back. A line shows where
 * it will land, moved in as deep as [indent] says of the row there. [onMove] hears it once, as it is let go: one step to undo.
 *
 * [intoRows] lets the middle third of a row take it in. [refuses] says why it cannot go somewhere, or null where it can, and
 * empty where there is nothing to say: a row that says nothing against going into it but refuses both sides of it so takes it in all
 * over, and one that so refuses to take it in has no middle. [onRest] is told of a row it rests over, for a folded one to open.
 *
 * With [lazy], the list scrolls itself, for long ones; otherwise it lies in what scrolls, as a panel does.
 */
@Composable
public fun <K : Any> ReorderList(
    rows: List<K>,
    /** Null where the order is fixed. */
    onMove: ((moved: List<K>, to: Drop<K>) -> Unit)?,
    modifier: Modifier = Modifier,
    chosen: Set<K> = emptySet(),
    gap: Dp = 1.dp,
    indent: (K) -> Dp = { 0.dp },
    intoRows: Boolean = false,
    refuses: (moved: List<K>, to: Drop<K>) -> String? = { _, _ -> null },
    onRest: (K) -> Unit = {},
    lazy: LazyListState? = null,
    /** What it does with things dragged to it from elsewhere in the window, as from another list. */
    takes: Takes<K>? = null,
    /**
     * Hears of what is dragged here, as it goes on: the keys, and where they would go let go now; null where they would stay as
     * they are, as over a place that [refuses] them or beside the list. Null once more as it ends, after [onMove].
     */
    onOver: (List<K>, Drop<K>?) -> Unit = { _, _ -> },
    row: @Composable (K) -> Unit,
) {
    OrderedRows(rows, onMove, modifier, chosen, gap, indent, intoRows, refuses, onRest, lazy, takes = takes, onOver = onOver) { _, key -> row(key) }
}

@Deprecated("Kept for programs built against 1.0.23", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ReorderList(
    rows: List<K>, onMove: ((moved: List<K>, to: Drop<K>) -> Unit)?, modifier: Modifier = Modifier, chosen: Set<K> = emptySet(), gap: Dp = 1.dp, indent: (K) -> Dp = { 0.dp }, intoRows: Boolean = false,
    refuses: (moved: List<K>, to: Drop<K>) -> String? = { _, _ -> null }, onRest: (K) -> Unit = {}, lazy: LazyListState? = null, takes: Takes<K>? = null, row: @Composable (K) -> Unit,
): Unit = ReorderList(rows, onMove, modifier, chosen, gap, indent, intoRows, refuses, onRest, lazy, takes, { _, _ -> }, row)

@Deprecated("Kept for programs built against 1.0.9", level = DeprecationLevel.HIDDEN)
@Composable
public fun <K : Any> ReorderList(
    rows: List<K>, onMove: ((moved: List<K>, to: Drop<K>) -> Unit)?, modifier: Modifier = Modifier, chosen: Set<K> = emptySet(), gap: Dp = 1.dp, indent: (K) -> Dp = { 0.dp }, intoRows: Boolean = false,
    refuses: (moved: List<K>, to: Drop<K>) -> String? = { _, _ -> null }, onRest: (K) -> Unit = {}, lazy: LazyListState? = null, row: @Composable (K) -> Unit,
): Unit = ReorderList(rows, onMove, modifier, chosen, gap, indent, intoRows, refuses, onRest, lazy, null, { _, _ -> }, row)

/** [ReorderList], whose [row] is told its place besides, so that a long list's need not be looked for. */
@Composable
internal fun <K : Any> OrderedRows(
    rows: List<K>,
    onMove: ((moved: List<K>, to: Drop<K>) -> Unit)?,
    modifier: Modifier,
    chosen: Set<K>,
    gap: Dp = 1.dp,
    indent: (K) -> Dp,
    intoRows: Boolean,
    refuses: (moved: List<K>, to: Drop<K>) -> String?,
    onRest: (K) -> Unit,
    lazy: LazyListState?,
    /** Whether something can go between two rows. Without, a row takes it in all over, and the room beside the rows takes nothing. */
    between: Boolean = true,
    takes: Takes<K>? = null,
    onOver: (List<K>, Drop<K>?) -> Unit = { _, _ -> },
    /** Where its rows are, kept here; a list that scrolls itself keeps none. The same one for as long as it stands. */
    placed: MutableMap<K, LayoutCoordinates> = remember { mutableMapOf() },
    row: @Composable (Int, K) -> Unit,
) {
    var list by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var lifted by remember { mutableStateOf<Lifted<K>?>(null) }
    // Read by the drag, which may be let go before its last move was drawn.
    var held by remember { mutableStateOf<Lifted<K>?>(null) }
    val now by rememberUpdatedState(rows)
    val picked by rememberUpdatedState(chosen)
    val may by rememberUpdatedState(refuses)
    val move by rememberUpdatedState(onMove)
    val deep by rememberUpdatedState(indent)
    val hears by rememberUpdatedState(onOver)
    // What the program was told last: each place once, however far the pointer moves on it.
    val told = remember { arrayOfNulls<Pair<List<K>, Drop<K>?>>(1) }
    fun tell(keys: List<K>, drop: Drop<K>?) {
        val now = keys to drop
        if (told[0] == now) return
        told[0] = now
        hears(keys, drop)
    }
    fun tellsEnd() {
        val last = told[0] ?: return
        told[0] = null
        if (last.second != null) hears(last.first, null)
    }
    DisposableEffect(Unit) { onDispose { tellsEnd() } }
    val escapes = LocalEscapes.current
    val scroll: ScrollableState? = lazy ?: LocalScroll.current
    val scope = rememberCoroutineScope()
    val settling = Ditto.motion.standard
    fun rectOf(key: K): Rect? {
        val from = list?.takeIf { it.isAttached } ?: return null
        // A list that scrolls itself knows where its rows are.
        if (lazy != null) return lazy.layoutInfo.visibleItemsInfo.firstOrNull { now.getOrNull(it.index) == key }?.let { Rect(0f, it.offset.toFloat(), from.size.width.toFloat(), (it.offset + it.size).toFloat()) }
        return placed[key]?.takeIf { it.isAttached }?.let { from.localBoundingBoxOf(it, clipBounds = false) }
    }
    fun dropAt(y: Float, moved: List<K>): Drop<K>? {
        val near = now.mapNotNull { key -> rectOf(key)?.let { key to it } }.minByOrNull { (_, at) -> if (y < at.top) at.top - y else if (y > at.bottom) y - at.bottom else 0f } ?: return null
        val (key, at) = near
        val share = (y - at.top) / at.height
        if (!between && share !in 0f..1f) return null
        // After a row with others in it is before the first of those, one level in.
        val after = now.getOrNull(now.indexOf(key) + 1).let { next -> if (next != null && deep(next) > deep(key)) Drop(next, Drop.Where.Before) else Drop(key, Drop.Where.After) }
        fun silent(to: Drop<K>) = moved.isNotEmpty() && may(moved, to) == ""
        val drop = when {
            !between -> Drop(key, Drop.Where.Into)
            // One that takes nothing in, refused without a word, has no middle: its halves reach each other.
            intoRows && share in 1 / 3f..2 / 3f && !silent(Drop(key, Drop.Where.Into)) -> Drop(key, Drop.Where.Into)
            // One that takes things in only, with nothing beside it, is all middle.
            intoRows && share in 0f..1f && silent(Drop(key, Drop.Where.Before)) && silent(after) && !silent(Drop(key, Drop.Where.Into)) -> Drop(key, Drop.Where.Into)
            share < 0.5f -> Drop(key, Drop.Where.Before)
            else -> after
        }
        // Where it already stands nothing would change.
        val stays = moved.size == 1 && (drop.at == moved[0] || drop.where == Drop.Where.After && now.getOrNull(now.indexOf(drop.at) + 1) == moved[0] && deep(drop.at) == deep(moved[0]))
        return if (stays) null else drop
    }
    val carries = LocalCarries.current
    val own = remember { arrayOfNulls<CarryPlace>(1) }
    // Where something from elsewhere would go.
    var coming by remember { mutableStateOf<Drop<K>?>(null) }
    if (takes != null) {
        val taking by rememberUpdatedState(takes)
        DisposableEffect(carries) {
            val place = object : CarryPlace {
                override val room get() = list
                private var drop: Drop<K>? = null
                private var at = Offset.Unspecified
                override var refused: String? = null
                override fun holds(inWindow: Offset) = list?.takeIf { it.isAttached }?.boundsInWindow()?.contains(inWindow) == true

                override fun over(thing: Any, inWindow: Offset): Boolean {
                    if (!taking.takes(thing)) return false
                    at = inWindow
                    drop = list?.takeIf { it.isAttached }?.let { dropAt(it.windowToLocal(inWindow).y, emptyList()) }
                    refused = drop?.let { taking.refusesAt(thing, it, inWindow) }
                    coming = drop?.takeIf { refused == null }
                    return true
                }

                override fun leave() {
                    coming = null
                    taking.leaves()
                }

                override fun drop(thing: Any): Boolean {
                    val to = coming ?: return false
                    taking.dropsAt(thing, to, at)
                    return true
                }
            }
            own[0] = place
            carries.add(place)
            onDispose {
                carries.remove(place)
                own[0] = null
            }
        }
    }
    val lifts = if (onMove == null) Modifier else Modifier.pointerInput(Unit) {
        var from: K? = null
        carries(escapes, within = true, { by, press ->
            if (from == null) from = now.firstOrNull { rectOf(it)?.contains(press) == true }
            val key = from ?: return@carries
            val stood = held?.stood ?: rectOf(key) ?: return@carries
            val keys = if (key in picked) now.filter { it in picked } else listOf(key)
            val from = list?.takeIf { it.isAttached }
            val within = from == null || (press + by).let { it.x >= 0 && it.y >= 0 && it.x <= from.size.width && it.y <= from.size.height }
            val away = if (within) false.also { carries.leave() } else carries.over(keys, from.localToWindow(press + by), own[0])
            val drop = if (away) null else dropAt(press.y + by.y, keys)
            val refused = if (away) carries.refused else drop?.let { may(keys, it) }
            // Cut short, a row held beyond its new end comes to the pointer.
            val over = if (stood.width <= CARRIED.toPx()) 0f else (press.x - stood.left - CARRIED.toPx() + 24.dp.toPx()).coerceAtLeast(0f)
            held = Lifted(keys, key, stood, stood.topLeft + by + Offset(over, 0f), press + by, drop, refused, away)
            lifted = held
            tell(keys, drop?.takeIf { refused == null })
        }, rests = true) { kept ->
            val end = held
            from = null
            held = null
            val drop = end?.drop
            if (end?.away == true) {
                lifted = null
                tellsEnd()
                if (kept) carries.drop(end.keys) else carries.leave()
            } else if (!kept || end == null || drop == null || end.refused != null) {
                lifted = null
                tellsEnd()
            }
            else scope.launch {
                // Settles where it goes, and only then is there.
                val target = rectOf(drop.at)?.let { Offset(end.stood.left, if (drop.where == Drop.Where.After) it.bottom else it.top) }
                if (target != null && settling > 0) {
                    val at = Animatable(end.at, Offset.VectorConverter)
                    at.animateTo(target, tween(settling)) { lifted = Lifted(end.keys, end.by, end.stood, value, end.pointer, drop, null) }
                }
                lifted = null
                move?.invoke(end.keys, drop)
                tellsEnd()
            }
        }
    }
    val resting = (coming ?: lifted?.drop?.takeIf { lifted?.refused == null })?.takeIf { it.where == Drop.Where.Into }?.at
    LaunchedEffect(resting) {
        if (resting == null) return@LaunchedEffect
        delay(REST)
        onRest(resting)
    }
    if (scroll != null && lifted != null) {
        ScrollsNearEdges(scroll) {
            val at = held
            val from = list?.takeIf { it.isAttached }
            // The part of the list that can be seen, in the window, where the pointer is.
            if (at == null || at.away || from == null) null else (from.parentLayoutCoordinates?.boundsInWindow() ?: from.boundsInWindow()) to from.localToWindow(at.pointer).y
        }
    }
    val line = Ditto.colors.primary
    val density = LocalDensity.current
    /** The line that says where it goes between two rows. */
    fun lineOf(drop: Drop<K>): Rect? = rectOf(drop.at)?.let { rect ->
        with(density) {
            val y = if (drop.where == Drop.Where.Before) rect.top - gap.toPx() / 2 else rect.bottom + gap.toPx() / 2
            Rect(rect.left + deep(drop.at).toPx(), y - 1.dp.toPx(), rect.right, y + 1.dp.toPx())
        }
    }
    // Not each of its moves, which no row that stays has to know of.
    val away by remember { derivedStateOf { lifted?.keys.orEmpty() } }
    val face: @Composable (Int, K) -> Unit = { at, key ->
        val stands = if (lazy != null) Modifier else {
            DisposableEffect(key) { onDispose { placed.remove(key) } }
            Modifier.onGloballyPositioned { placed[key] = it }
        }
        Box(stands.fillMaxWidth().then(if (key in away) Modifier.alpha(0.38f) else Modifier)) { row(at, key) }
    }
    val foot = rememberListFoot(rows.size)
    Box(
        modifier.then(foot.measured).onGloballyPositioned { list = it }.then(lifts).drawWithContent {
            drawContent()
            val drop = coming ?: lifted?.let { at -> at.drop?.takeIf { at.refused == null } } ?: return@drawWithContent
            if (drop.where != Drop.Where.Into) lineOf(drop)?.let { drawRoundRect(line, it.topLeft, it.size, CornerRadius(1.dp.toPx())) }
            else rectOf(drop.at)?.let { lights(it, line) }
        },
    ) {
        if (lazy != null) LazyColumn(Modifier.fillMaxWidth(), lazy, foot, verticalArrangement = Arrangement.spacedBy(gap)) { itemsIndexed(rows, { _, key -> key.toString() }) { at, key -> face(at, key) } }
        else Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap)) { rows.forEachIndexed { at, it -> key(it) { face(at, it) } } }
        // Above everything, so no panel cuts it.
        lifted?.let { up ->
            Popup(Alignment.TopStart, IntOffset(up.at.x.roundToInt(), up.at.y.roundToInt()), properties = PopupProperties(focusable = false, clippingEnabled = false)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // The row itself is still in the list, for a screen reader; why it cannot go there is said.
                    Box(Modifier.clearAndSetSemantics {}) {
                        val shape = RoundedCornerShape(8.dp)
                        Box(Modifier.width(with(density) { up.stood.width.toDp().coerceAtMost(CARRIED) }).outerShadow(Elevation.Popup, shape).clip(shape).background(Ditto.colors.surfaceHighest)) { row(rows.indexOf(up.by), up.by) }
                        if (up.keys.size > 1) CountBadge(up.keys.size, Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp), asks = false)
                    }
                    if (!up.refused.isNullOrEmpty()) Box(Modifier.padding(start = 12.dp)) { TooltipBody(up.refused, emptyList()) }
                }
            }
            // Again over what is carried, which would hide it, where the list itself can be seen.
            val at = up.drop?.takeIf { up.refused == null && it.where != Drop.Where.Into }?.let { lineOf(it) } ?: return@let
            val from = list?.takeIf { it.isAttached } ?: return@let
            val y = from.localToWindow(at.topLeft).y
            if (y < from.boundsInWindow().top - at.height || y > from.boundsInWindow().bottom + at.height) return@let
            Popup(Alignment.TopStart, IntOffset(at.left.roundToInt(), at.top.roundToInt()), properties = PopupProperties(focusable = false, clippingEnabled = false)) {
                Spacer(with(density) { Modifier.size(at.width.toDp(), at.height.toDp()) }.background(line, RoundedCornerShape(1.dp)))
            }
        }
    }
}

/** How wide a row is at most while it is carried, so that it does not cover the list. */
private val CARRIED = 480.dp

/** How long something rests over a folded row before that opens. */
private const val REST = 600L
