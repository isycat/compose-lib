package com.isycat.compose.ditto

import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.platform.ClipboardManager
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.OsFamily
import kotlin.native.Platform

// Compose names no such pointer on the native desktops.
internal actual val across: PointerIcon get() = PointerIcon.Hand
internal actual val upDown: PointerIcon get() = PointerIcon.Hand

@OptIn(ExperimentalNativeApi::class)
internal actual val onMac: Boolean = Platform.osFamily == OsFamily.MACOSX

internal actual val typesOnScreen: Boolean = false

@Suppress("DEPRECATION")
internal actual fun ClipboardManager.mayHoldText(): Boolean = hasText()

@Suppress("DEPRECATION")
internal actual suspend fun ClipboardManager.heldText(): String? = getText()?.text
