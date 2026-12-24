package com.isycat.compose.fields

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** What a unit measures. One of a kind reads any other of that kind: `1in` in a field of millimetres. */
public enum class Kind { Length, Angle, Time, Frequency, Mass, Share, Sound, Pixels, Other }

/**
 * A unit a number stands in: its [symbol] as it is shown, and how many of its [kind]'s own unit (metre, radian, second,
 * hertz, kilogram) one of it is. Two units of [Kind.Other] are alike where their symbols are.
 */
public class Measure(public val symbol: String, public val kind: Kind, public val size: Double = 1.0, private val also: List<String> = emptyList()) {
    /** Whether [written] is this unit's name. */
    public fun named(written: String): Boolean = written == symbol || written in also

    /** Whether a number in this unit can be said in [other]. */
    public fun fits(other: Measure): Boolean = kind == other.kind && (kind != Kind.Other || symbol == other.symbol)

    override fun toString(): String = symbol

    public companion object {
        public val Millimetres: Measure = Measure("mm", Kind.Length, 0.001)
        public val Centimetres: Measure = Measure("cm", Kind.Length, 0.01)
        public val Metres: Measure = Measure("m", Kind.Length)
        public val Kilometres: Measure = Measure("km", Kind.Length, 1000.0)
        public val Micrometres: Measure = Measure("µm", Kind.Length, 1e-6, listOf("um", "μm"))
        public val Inches: Measure = Measure("in", Kind.Length, 0.0254, listOf("\"", "″"))
        public val Feet: Measure = Measure("ft", Kind.Length, 0.3048, listOf("'", "′"))
        public val Points: Measure = Measure("pt", Kind.Length, 0.0254 / 72)
        public val Degrees: Measure = Measure("°", Kind.Angle, PI / 180, listOf("deg"))
        public val Radians: Measure = Measure("rad", Kind.Angle)
        public val Seconds: Measure = Measure("s", Kind.Time)
        public val Milliseconds: Measure = Measure("ms", Kind.Time, 0.001)
        public val Hertz: Measure = Measure("Hz", Kind.Frequency)
        public val Kilohertz: Measure = Measure("kHz", Kind.Frequency, 1000.0)
        public val Kilograms: Measure = Measure("kg", Kind.Mass)
        public val Grams: Measure = Measure("g", Kind.Mass, 0.001)
        public val Percent: Measure = Measure("%", Kind.Share, 0.01)
        public val Times: Measure = Measure("×", Kind.Share)
        public val Decibels: Measure = Measure("dB", Kind.Sound)
        public val Pixels: Measure = Measure("px", Kind.Pixels)

        /** Every unit a sum may be written in, wherever its field's own unit is of the same kind. */
        public val all: List<Measure> = listOf(
            Millimetres, Centimetres, Metres, Kilometres, Micrometres, Inches, Feet, Points, Degrees, Radians, Seconds, Milliseconds,
            Hertz, Kilohertz, Kilograms, Grams, Percent, Decibels, Pixels,
        )
    }
}

/** What a sum comes to. */
public sealed interface Worked {
    /** [value] in the field's own unit; [plain] where it was a number and no sum, so there is nothing to keep but itself. */
    public class Value(public val value: Double, public val plain: Boolean) : Worked

    /** It cannot be worked out, and [why]. [unfinished] where more typing could put it right, so nothing is red yet. */
    public class Wrong(public val why: String, public val unfinished: Boolean) : Worked
}

/** Works out what is typed in a number field. An app with maths of its own (dittoCAD's exact ones) gives its own. */
public fun interface Maths {
    /** What [text] comes to in [unit], or as a plain number where the field has none. */
    public fun work(text: String, unit: Measure?): Worked
}

/** What sums say when they are wrong. */
public open class SumWords {
    public open fun missingAfter(what: String): String = "Something is missing after $what"
    public open val empty: String get() = "Something is missing"
    public open val bracketOpen: String get() = "A bracket is open"
    public open fun unexpected(what: String): String = "$what doesn’t belong here"
    public open fun unknown(name: String): String = "$name is not known here"
    public open fun otherKind(unit: String): String = "$unit measures something else"
    public open val byNought: String get() = "This divides by nought"
    public open val noNumber: String get() = "This doesn’t come to a number"
    public open fun arguments(function: String, count: Int): String = if (count == 1) "$function takes one number" else "$function takes $count numbers or more"
}

/**
 * The maths every ditto number field reads: `+ − × ÷`, also `* /`, `^`, brackets, a comma or a point for decimals, units,
 * `pi` and the functions below. Trigonometry takes an angle, or a plain number as radians. [names] gives a parameter's
 * value in the field's unit, or null where there is none by that name.
 *
 * A plain number beside a measured one takes the field's unit: in a field of millimetres, `1in + 2` is 27.4.
 */
public class Sums(private val words: SumWords = SumWords(), private val names: (name: String, unit: Measure?) -> Double? = { _, _ -> null }) : Maths {
    override fun work(text: String, unit: Measure?): Worked = try {
        val reader = Reader(text, unit)
        val value = reader.whole()
        if (value.power !in 0..1) throw Refused(words.noNumber, false)
        // An angle in a field of lengths, and the like: only what the field measures, or a plain number, stands there.
        if (value.power == 1 && value.of != null && (unit == null || !value.of.fits(unit))) throw Refused(words.otherKind(value.of.symbol), false)
        if (value.number.isNaN() || value.number.isInfinite()) throw Refused(words.noNumber, false)
        Worked.Value(value.number, reader.plain)
    } catch (refused: Refused) {
        Worked.Wrong(refused.why, refused.unfinished)
    }

    private class Refused(val why: String, val unfinished: Boolean) : RuntimeException(why)

    /** A [number], to the [power] of a unit like [of]: in the field's own unit where that is of its kind, else in its kind's own. */
    private class Amount(val number: Double, val of: Measure? = null, val power: Int = if (of == null) 0 else 1)

    private inner class Reader(private val text: String, private val unit: Measure?) {
        private var at = 0
        private var depth = 0

        /** Whether it was a number alone, perhaps with its sign and its unit. */
        var plain = true
            private set

        fun whole(): Amount {
            blank()
            if (at == text.length) throw Refused(words.empty, true)
            return sum().also { if (at < text.length) throw Refused(words.unexpected(text.substring(at).trim().take(12)), false) }
        }

        private fun blank() {
            while (at < text.length && text[at].isWhitespace()) at++
        }

        /** The next of [signs], taken, or null. */
        private fun sign(signs: String): Char? {
            blank()
            return text.getOrNull(at)?.takeIf { it in signs }?.also { at++ }
        }

        private fun after(sign: Char, part: () -> Amount): Amount {
            blank()
            if (at == text.length) throw Refused(words.missingAfter(sign.toString()), true)
            return part()
        }

        private fun sum(): Amount {
            var left = product()
            while (true) {
                val sign = sign("+-−") ?: return left
                plain = false
                val right = after(sign, ::product)
                left = alike(left, right) { a, b -> if (sign == '+') a + b else a - b }
            }
        }

        private fun product(): Amount {
            var left = signed()
            while (true) {
                val sign = sign("*×·/÷") ?: return left
                plain = false
                val right = after(sign, ::signed)
                val times = sign in "*×·"
                if (!times && right.number == 0.0) throw Refused(words.byNought, false)
                val of = left.of ?: right.of
                if (left.of != null && right.of != null && !left.of.fits(right.of)) throw Refused(words.otherKind(right.of.symbol), false)
                val power = if (times) left.power + right.power else left.power - right.power
                left = Amount(if (times) left.number * right.number else left.number / right.number, of.takeIf { power != 0 }, power)
            }
        }

        private fun signed(): Amount {
            val sign = sign("+-−") ?: return raised()
            return after(sign, ::signed).let { if (sign == '+') it else Amount(-it.number, it.of, it.power) }
        }

        private fun raised(): Amount {
            val base = single()
            val sign = sign("^") ?: return base
            plain = false
            return power(base, after(sign, ::signed))
        }

        private fun power(base: Amount, exponent: Amount): Amount {
            if (exponent.power != 0) throw Refused(words.otherKind(exponent.of?.symbol.orEmpty()), false)
            val whole = base.power * exponent.number
            if (whole != round(whole)) throw Refused(words.noNumber, false)
            return Amount(base.number.pow(exponent.number), base.of.takeIf { whole != 0.0 }, whole.toInt())
        }

        private fun single(): Amount {
            blank()
            val here = text.getOrNull(at) ?: throw Refused(words.empty, true)
            if (here == '(') {
                at++
                plain = false
                return after(here, ::sum).also { close() }
            }
            if (here.isDigit() || here == '.' || here == ',') return number()
            if (here == 'π') {
                at++
                plain = false
                return Amount(PI)
            }
            if (here.isLetter() || here == '_') return named()
            throw Refused(words.unexpected(here.toString()), false)
        }

        private fun close() {
            if (sign(")") == null) throw if (at == text.length) Refused(words.bracketOpen, true) else Refused(words.unexpected(text[at].toString()), false)
        }

        private fun number(): Amount {
            val from = at
            fun digits() {
                while (at < text.length && text[at].isDigit()) at++
            }
            digits()
            // Within a function's brackets a comma parts its numbers, unless a digit stands against it on both sides.
            if (at < text.length && (text[at] == '.' || text[at] == ',' && (depth == 0 || text.getOrNull(at + 1)?.isDigit() == true && at > from && !spacedAfter()))) {
                at++
                digits()
            }
            // 1e-3, but not the start of a unit or a name.
            if (at < text.length && text[at] in "eE" && Regex("[eE][+-]?\\d").matchesAt(text, at)) {
                at += 2
                digits()
            }
            val written = text.substring(from, at).replace(',', '.')
            val value = written.toDoubleOrNull() ?: throw Refused(words.unexpected(written), written == ".")
            return measured(value)
        }

        /** Whether another argument follows further on, `max(1, 2)`: then the commas here part arguments. */
        private fun spacedAfter(): Boolean {
            val end = text.indexOf(')', at).let { if (it < 0) text.length else it }
            return ';' !in text.substring(at, end) && Regex(",\\s*\\d").findAll(text.substring(0, end), text.lastIndexOf('(', at).coerceAtLeast(0)).count() == 1
        }

        /** [value] with the unit written after it, if one is. */
        private fun measured(value: Double): Amount {
            val before = at
            blank()
            val from = at
            if (at < text.length && !text[at].isLetter() && text[at] in "°%\"″'′×") {
                // 2 × 3 is a product; a × at the very end is the unit of a scale.
                if (text[at] != '×' || unit === Measure.Times && text.substring(at + 1).isBlank()) at++
            } else while (at < text.length && (text[at].isLetter() || text[at] == '_' || at > from && text[at].isDigit())) at++
            val written = text.substring(from, at)
            if (written.isEmpty()) {
                at = before
                return Amount(value)
            }
            val found = unit?.takeIf { it.named(written) } ?: Measure.all.firstOrNull { it.named(written) } ?: throw Refused(words.unknown(written), at == text.length)
            // A share is a plain number everywhere but in a field of shares.
            if (found.kind == Kind.Share && unit?.kind != Kind.Share) return Amount(value * found.size)
            return Amount(value * found.size / (unit?.takeIf { it.fits(found) }?.size ?: 1.0), found)
        }

        private fun named(): Amount {
            val from = at
            while (at < text.length && (text[at].isLetterOrDigit() || text[at] == '_')) at++
            val name = text.substring(from, at)
            plain = false
            val function = FUNCTIONS[name.lowercase()]
            if (function != null && sign("(") != null) {
                depth++
                val given = mutableListOf(after('(', ::sum))
                while (true) {
                    val comma = sign(",;") ?: break
                    given += after(comma, ::sum)
                }
                close()
                depth--
                if (given.size < function.least || function.least == 1 && given.size > 1) throw Refused(words.arguments(name, function.least), false)
                return function.work(this, given)
            }
            names(name, unit)?.let { return Amount(it, unit) }
            if (name.lowercase() == "pi") return Amount(PI)
            if (function != null) throw Refused(words.missingAfter(name), at == text.length)
            throw Refused(words.unknown(name), at == text.length)
        }

        fun alike(left: Amount, right: Amount, work: (Double, Double) -> Double): Amount {
            if (left.of != null && right.of != null && (left.power != right.power || !left.of.fits(right.of))) throw Refused(words.otherKind(right.of.symbol), false)
            val measured = if (left.power != 0) left else right
            if (measured.power !in 0..1) if (left.power != right.power) throw Refused(words.noNumber, false)
            return Amount(work(left.number, right.number), measured.of, measured.power)
        }

        /** The radians of an angle, or of a plain number. */
        fun angle(given: Amount): Double {
            val of = given.of ?: return given.number
            if (of.kind != Kind.Angle || given.power != 1) throw Refused(words.otherKind(of.symbol), false)
            return given.number * (unit?.takeIf { it.fits(of) }?.size ?: 1.0)
        }

        /** An angle of [radians], in the field's unit where it is one of angles. */
        fun turned(radians: Double): Amount = Amount(radians / (unit?.takeIf { it.kind == Kind.Angle }?.size ?: 1.0), Measure.Radians)

        fun root(given: Amount): Amount {
            if (given.power % 2 != 0) throw Refused(words.noNumber, false)
            return Amount(sqrt(given.number), given.of, given.power / 2)
        }

        fun number(given: Amount): Double {
            if (given.power != 0) throw Refused(words.otherKind(given.of?.symbol.orEmpty()), false)
            return given.number
        }
    }

    private class Function(val least: Int, val work: Reader.(List<Amount>) -> Amount)

    private companion object {
        fun one(work: Reader.(Amount) -> Amount) = Function(1) { work(it[0]) }
        fun each(work: (Double) -> Double) = one { Amount(work(it.number), it.of, it.power) }

        val FUNCTIONS: Map<String, Function> = mapOf(
            "sqrt" to one { root(it) },
            "sin" to one { Amount(sin(angle(it))) },
            "cos" to one { Amount(cos(angle(it))) },
            "tan" to one { Amount(tan(angle(it))) },
            "asin" to one { turned(asin(number(it))) },
            "acos" to one { turned(acos(number(it))) },
            "atan" to one { turned(atan(number(it))) },
            "min" to Function(2) { given -> given.reduce { a, b -> alike(a, b, ::minOf) } },
            "max" to Function(2) { given -> given.reduce { a, b -> alike(a, b, ::maxOf) } },
            "round" to each(::round),
            "floor" to each(::floor),
            "ceil" to each(::ceil),
            "abs" to each(::abs),
        )
    }
}

/** [value] in the fewest digits that say it, with at most [decimals] after the point, a half rounding away from nought. */
public fun writtenNumber(value: Double, decimals: Int = 4): String {
    val scale = 10.0.pow(decimals)
    val steps = floor(abs(value) * scale + 0.5)
    // Past what a double counts one by one there are no decimals to round.
    if (value.isNaN() || steps >= 9e15) return value.toString().removeSuffix(".0")
    val digits = steps.toLong().toString().padStart(decimals + 1, '0')
    val whole = digits.dropLast(decimals)
    val part = digits.takeLast(decimals).trimEnd('0')
    val sign = if (value < 0 && steps > 0) "-" else ""
    return if (part.isEmpty()) "$sign$whole" else "$sign$whole.$part"
}
