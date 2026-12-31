package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.PointerEvent

// A desktop's window is told of no touchpad's pinch apart from the wheel.
public actual fun takePinches(): Unit = Unit

public actual fun PointerEvent.touchpadZoom(): Float = 1f
