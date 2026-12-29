package com.isycat.compose.ditto

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.OsFamily
import kotlin.native.Platform

@OptIn(ExperimentalNativeApi::class)
internal actual val onMac: Boolean = Platform.osFamily == OsFamily.MACOSX

internal actual val typesOnScreen: Boolean = false
