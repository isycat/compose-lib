package com.isycat.compose.theme

import androidx.compose.runtime.Immutable

/** What the parts themselves say. A program that is translated gives its own words to [DittoTheme]. */
@Immutable
public open class DittoWords {
    public open val add: String get() = "Add"
    public open val addTag: String get() = "Add a tag"
    public open val apply: String get() = "Apply"
    public open val back: String get() = "Back"
    public open val browse: String get() = "Choose…"
    public open val cancel: String get() = "Cancel"
    public open val clear: String get() = "Clear"
    public open val close: String get() = "Close"
    public open val done: String get() = "Done"
    public open val forward: String get() = "Forward"
    public open val menu: String get() = "Menu"
    public open val mixed: String get() = "Mixed"
    public open val more: String get() = "More"
    public open val none: String get() = "None"
    public open val remove: String get() = "Remove"
    public open val search: String get() = "Search"
    public open val view: String get() = "View"
    public open val loading: String get() = "Loading"
    public open val loadFromFile: String get() = "Load from file…"
    public open val backToDefault: String get() = "Back to the default"
    public open val nothingByThatName: String get() = "Nothing by that name"
    public open val min: String get() = "min"
    public open val max: String get() = "max"
    public open val range: String get() = "Range"
    public open val keepProportions: String get() = "Keep proportions"
    public open val proportionsKept: String get() = "Proportions kept"
    public open val colour: String get() = "Colour"
    public open val pickFromScreen: String get() = "Pick a colour from the screen"
    public open val brightness: String get() = "Strength and light"
    public open val hue: String get() = "Hue"
    public open val opacity: String get() = "Opacity"
    public open val notAColour: String get() = "This is no colour"
    public open val pressKeys: String get() = "Press the keys"
    /** The nine places of an anchor, row by row from the top left. */
    public open val anchors: List<String>
        get() = listOf("Top left", "Top", "Top right", "Left", "Centred", "Right", "Bottom left", "Bottom", "Bottom right")
    public open val picked: String get() = "Picked"
    public open val swapViews: String get() = "Swap with the main view"
    public open val goTo: String get() = "Go to"
    public open fun remove(what: String): String = "Remove $what"
    public open fun fold(what: String): String = "Fold $what"
    public open fun unfold(what: String): String = "Unfold $what"
    public open fun show(what: String): String = "Show $what"
    public open fun hide(what: String): String = "Hide $what"
    public open fun moreWays(what: String): String = "More ways to ${what.replaceFirstChar { it.lowercase() }}"
}
