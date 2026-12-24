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
    public open val fold: String get() = "Fold"
    public open val open: String get() = "Open"
    public open val dockLeft: String get() = "Dock left"
    public open val dockRight: String get() = "Dock right"
    public open val float: String get() = "Float"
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
    public open val expandView: String get() = "Make this the main view"
    public open val move: String get() = "Move"
    public open val retry: String get() = "Try again"
    public open val stop: String get() = "Stop"
    public open val working: String get() = "Working"
    public open val earlier: String get() = "Earlier"
    public open val nothingRunning: String get() = "Nothing is running"
    public open val searchEverything: String get() = "Search commands and files"
    public open val chooses: String get() = "choose"
    public open val runs: String get() = "runs"
    public open val closes: String get() = "closes"
    public open val ok: String get() = "OK"
    public open val today: String get() = "Today"
    public open val notADate: String get() = "This is no date"
    public open val previousMonth: String get() = "The month before"
    public open val nextMonth: String get() = "The month after"
    public open val previousYear: String get() = "The year before"
    public open val nextYear: String get() = "The year after"
    /** The months, cut short, from January. */
    public open val months: List<String> get() = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    /** The days of a week by their first letters, from Monday. */
    public open val weekdays: List<String> get() = listOf("M", "T", "W", "T", "F", "S", "S")
    public open val feedback: String get() = "Give feedback"
    public open val feedbackKind: String get() = "Type"
    /** A bug, a feature request, a question, anything else. */
    public open val feedbackKinds: List<String> get() = listOf("Bug", "Feature request", "Question", "General")
    /** What the words' field asks for, for each of [feedbackKinds]. */
    public open val feedbackAsks: List<String>
        get() = listOf("What went wrong, and what did you expect?", "What would you like to do?", "What would you like to know?", "What would you like to say?")
    public open val vibe: String get() = "Vibe"
    /** The faces from very unhappy to very happy, then confused. */
    public open val vibes: List<String> get() = listOf("Very unhappy", "Unhappy", "Neutral", "Happy", "Very happy", "Confused")
    public open val anotherEmoji: String get() = "Another emoji"
    public open val attachFiles: String get() = "Attach files"
    public open val tooBigToSend: String get() = "Too big to send"
    public open val attachDocument: String get() = "Attach the document"
    public open val saveFeedback: String get() = "Save feedback"
    public open val submitFeedback: String get() = "Submit feedback"
    public open val goTo: String get() = "Go to"
    public open val fileOrder: String get() = "In its own order"
    public open val allColumns: String get() = "All columns"
    public open fun jobs(count: Int): String = "$count jobs"
    public open fun inApp(app: String): String = "in $app"
    public open fun remove(what: String): String = "Remove $what"
    public open fun fold(what: String): String = "Fold $what"
    public open fun unfold(what: String): String = "Unfold $what"
    public open fun show(what: String): String = "Show $what"
    public open fun hide(what: String): String = "Hide $what"
    public open fun moreWays(what: String): String = "More ways to ${what.replaceFirstChar { it.lowercase() }}"
}
