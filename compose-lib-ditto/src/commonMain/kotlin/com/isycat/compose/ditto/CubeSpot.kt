package com.isycat.compose.ditto

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Where a [ViewCube] stands over its view: a corner, or the middle of the top or bottom edge. */
public enum class CubePlace(public val alignment: Alignment) {
    TopLeft(AbsoluteAlignment.TopLeft),
    Top(Alignment.TopCenter),
    TopRight(AbsoluteAlignment.TopRight),
    BottomLeft(AbsoluteAlignment.BottomLeft),
    Bottom(Alignment.BottomCenter),
    BottomRight(AbsoluteAlignment.BottomRight),
    ;

    internal companion object {
        /** The place nearest [cube] in [view]: by thirds of the way it can go across, so that one in a narrow view still comes to each side, and by halves down. */
        fun nearest(cube: Rect, view: Rect): CubePlace {
            val across = (cube.left - view.left) / (view.width - cube.width).coerceAtLeast(1f)
            val column = if (across < 1f / 3) 0 else if (across > 2f / 3) 2 else 1
            return entries[column + if (cube.center.y < view.center.y) 0 else 3]
        }
    }
}

/**
 * Where a view's cube stands, at the top right until someone moves it, and where it is while it is carried. [onPlace] hears each place it is let go at, for the
 * program to keep. One for each view, remembered by the program.
 */
@Stable
public class CubeSpot(place: CubePlace = CubePlace.TopRight, private val onPlace: (CubePlace) -> Unit = {}) {
    public var place: CubePlace by mutableStateOf(place)

    /** Whether it is being carried now. */
    public val carried: Boolean get() = stood != null

    /** Where it stood in the window as the drag began. */
    private var stood by mutableStateOf<Rect?>(null)
    internal var shift by mutableStateOf(Offset.Zero)
    internal var view: LayoutCoordinates? = null

    internal fun begin(from: Rect) {
        stood = from
    }

    /** Where it would stand let go now; null while it isn't carried. */
    internal fun landing(): CubePlace? {
        val from = stood ?: return null
        val over = view?.takeIf { it.isAttached }?.boundsInWindow() ?: return place
        return CubePlace.nearest(from.translate(shift), over)
    }

    internal fun letGo() {
        val to = landing()
        stood = null
        shift = Offset.Zero
        if (to != null && to != place) {
            place = to
            onPlace(to)
        }
    }
}

/**
 * Shows where the cube of [spot] would stand let go now, while it is carried. It lies over the view and fills it, [margins]
 * from the edges to where the cube stands: this is also how the cube knows the view it is carried over.
 */
@Composable
public fun CubeLanding(spot: CubeSpot, modifier: Modifier = Modifier, margins: PaddingValues = PaddingValues(10.dp)): Unit = CubeLanding(spot, modifier) { margins }

/** [CubeLanding] where the cube stands another way from the edges at each place: clear of a bar at the top, or of what is at the foot. */
@Composable
public fun CubeLanding(spot: CubeSpot, modifier: Modifier = Modifier, margins: (CubePlace) -> PaddingValues) {
    Box(modifier.fillMaxSize().onPlaced { spot.view = it }) {
        spot.landing()?.let { Box(Modifier.align(it.alignment).padding(margins(it)).size(ViewCubeSize).landing(RoundedCornerShape(12.dp))) }
    }
}

/** How wide and high a [ViewCube] is, its axes and their letters included: for a program that stands other things clear of it. */
public val ViewCubeSize: Dp = 120.dp
