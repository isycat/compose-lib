package com.isycat.compose.ditto

/** Whether this is a Mac, which writes its keys with signs. */
internal expect val onMac: Boolean

/** Whether text may come from a keyboard on the screen, or one the browser stands before, whose Enter is an action and no key. */
internal expect val typesOnScreen: Boolean
