package com.isycat.compose.fields

/** A day of the calendar. */
public data class Day(val year: Int, val month: Int, val day: Int) : Comparable<Day> {
    init {
        require(month in 1..12 && day in 1..lengthOf(year, month)) { "No such day: $year-$month-$day" }
    }

    /** Days since 1 January 1970. */
    public val number: Long
        get() {
            // Years counted from March, so that a leap day is a year's last.
            val y = if (month <= 2) year - 1L else year.toLong()
            val era = y.floorDiv(400)
            val ofEra = y - era * 400
            val ofYear = (153 * (month + (if (month > 2) -3 else 9)) + 2) / 5 + day - 1
            return era * 146097 + ofEra * 365 + ofEra / 4 - ofEra / 100 + ofYear - 719468
        }

    /** 0 on a Monday, 6 on a Sunday. */
    public val weekday: Int get() = (number + 3).mod(7)

    public operator fun plus(days: Int): Day = of(number + days)

    /** The same day [months] later, or that month's last where it has no such day. */
    public fun plusMonths(months: Int): Day {
        val at = year * 12L + month - 1 + months
        val y = at.floorDiv(12).toInt()
        val m = at.mod(12) + 1
        return Day(y, m, day.coerceAtMost(lengthOf(y, m)))
    }

    override fun compareTo(other: Day): Int = number.compareTo(other.number)

    /** As ISO 8601 writes it: 2026-12-24. */
    override fun toString(): String = "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"

    public companion object {
        /** The day [number] days after 1 January 1970. */
        public fun of(number: Long): Day {
            val z = number + 719468
            val era = z.floorDiv(146097)
            val ofEra = z - era * 146097
            val y = (ofEra - ofEra / 1460 + ofEra / 36524 - ofEra / 146096) / 365
            val ofYear = ofEra - (365 * y + y / 4 - y / 100)
            val m = (5 * ofYear + 2) / 153
            val month = (if (m < 10) m + 3 else m - 9).toInt()
            return Day((y + era * 400 + if (month <= 2) 1 else 0).toInt(), month, (ofYear - (153 * m + 2) / 5 + 1).toInt())
        }

        /** The day [text] writes as year, month and day, or null. */
        public fun read(text: String): Day? {
            val (y, m, d) = Regex("""\s*(\d{4})[-/. ](\d{1,2})[-/. ](\d{1,2})\s*""").matchEntire(text)?.groupValues?.drop(1)?.map { it.toInt() } ?: return null
            return if (m in 1..12 && d in 1..lengthOf(y, m)) Day(y, m, d) else null
        }

        /** How many days the [month] of [year] has. */
        public fun lengthOf(year: Int, month: Int): Int = when (month) {
            2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
    }
}
