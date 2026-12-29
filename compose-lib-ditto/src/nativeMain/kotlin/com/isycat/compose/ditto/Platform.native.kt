package com.isycat.compose.ditto

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipboardManager
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.OsFamily
import kotlin.native.Platform

@OptIn(ExperimentalNativeApi::class)
internal actual val onMac: Boolean = Platform.osFamily == OsFamily.MACOSX

internal actual val typesOnScreen: Boolean = false

internal actual val wheelNotch: Float = 1f

@Suppress("DEPRECATION")
internal actual fun ClipboardManager.mayHoldText(): Boolean = hasText()

@Suppress("DEPRECATION")
internal actual suspend fun ClipboardManager.heldText(): String? = getText()?.text

internal actual val menuKey: Key = Key.Menu
