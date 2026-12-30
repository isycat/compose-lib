@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.MacosCursor
import androidx.compose.ui.input.pointer.PointerIcon
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.interpretObjCPointerOrNull
import kotlinx.cinterop.invoke
import kotlinx.cinterop.objcPtr
import kotlinx.cinterop.reinterpret
import platform.AppKit.NSCursor
import platform.Foundation.NSSelectorFromString
import platform.objc.class_getClassMethod
import platform.objc.method_getImplementation
import platform.objc.objc_getClass

internal actual fun resizePointer(way: Resizes): PointerIcon = MacosCursor(
    when (way) {
        Resizes.Across -> NSCursor.resizeLeftRightCursor
        Resizes.UpDown -> NSCursor.resizeUpDownCursor
        Resizes.Falling -> falling ?: NSCursor.resizeLeftRightCursor
        Resizes.Rising -> rising ?: NSCursor.resizeLeftRightCursor
    },
)

private val falling by lazy { slanted("_windowResizeNorthWestSouthEastCursor") }
private val rising by lazy { slanted("_windowResizeNorthEastSouthWestCursor") }

/** The slanted arrows of the system's own windows, which AppKit has by [name] but doesn't promise: null where it has none. */
private fun slanted(name: String): NSCursor? {
    val cursors = objc_getClass("NSCursor") as? kotlinx.cinterop.ObjCClass ?: return null
    val selector = NSSelectorFromString(name)
    val made = method_getImplementation(class_getClassMethod(cursors, selector) ?: return null) ?: return null
    val call: CPointer<CFunction<(COpaquePointer?, COpaquePointer?) -> COpaquePointer?>> = made.reinterpret()
    return call(interpretCPointer(cursors.objcPtr()), selector)?.let { interpretObjCPointerOrNull<NSCursor>(it.rawValue) }
}
