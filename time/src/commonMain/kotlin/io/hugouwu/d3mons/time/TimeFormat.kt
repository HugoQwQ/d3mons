package io.hugouwu.d3mons.time

import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Month and day names, AM/PM markers: everything a date pattern needs that is not arithmetic. */
public data class TimeLocale(
    val months: List<String>,
    val shortMonths: List<String>,
    val days: List<String>,
    val shortDays: List<String>,
    val am: String = "AM",
    val pm: String = "PM",
) {
    public companion object {
        public val English: TimeLocale =
            TimeLocale(
                months =
                    listOf(
                        "January",
                        "February",
                        "March",
                        "April",
                        "May",
                        "June",
                        "July",
                        "August",
                        "September",
                        "October",
                        "November",
                        "December",
                    ),
                shortMonths =
                    listOf(
                        "Jan",
                        "Feb",
                        "Mar",
                        "Apr",
                        "May",
                        "Jun",
                        "Jul",
                        "Aug",
                        "Sep",
                        "Oct",
                        "Nov",
                        "Dec",
                    ),
                days =
                    listOf(
                        "Sunday",
                        "Monday",
                        "Tuesday",
                        "Wednesday",
                        "Thursday",
                        "Friday",
                        "Saturday",
                    ),
                shortDays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"),
            )
    }
}

/**
 * Formats instants in UTC with a d3-style pattern (`%Y-%m-%d`, `%b %e, %Y`, …).
 *
 * The supported directives are `%a %A %b %B %d %e %H %I %j %L %m %M %p %Q %s %S %u %w %y %Y %%`
 * plus the `-`, `_` and `0` padding modifiers. Locale-dependent `%c`, `%x` and `%X` are not
 * implemented and throw rather than guess.
 */
public class TimeFormat
internal constructor(
    public val pattern: String,
    public val locale: TimeLocale = TimeLocale.English,
) : (Instant) -> String {
    override fun invoke(instant: Instant): String {
        val dateTime = instant.toLocalDateTime(TimeZone.UTC)
        val output = StringBuilder()
        var index = 0
        while (index < pattern.length) {
            val character = pattern[index]
            if (character != '%') {
                output.append(character)
                index++
                continue
            }
            index++
            if (index >= pattern.length) {
                output.append('%')
                break
            }
            var padding: Char? = null
            if (pattern[index] == '-' || pattern[index] == '_' || pattern[index] == '0') {
                padding = pattern[index]
                index++
            }
            if (index >= pattern.length) break
            output.append(formatDirective(pattern[index], padding, dateTime, instant, locale))
            index++
        }
        return output.toString()
    }

    override fun toString(): String = pattern

    public companion object {
        public fun of(
            pattern: String,
            locale: TimeLocale = TimeLocale.English,
        ): TimeFormat = TimeFormat(pattern, locale)
    }
}

private fun formatDirective(
    directive: Char,
    padding: Char?,
    dateTime: LocalDateTime,
    instant: Instant,
    locale: TimeLocale,
): String {
    return when (directive) {
        '%' -> "%"
        'Y' -> pad(dateTime.year.toLong(), 4, padding ?: '0')
        'y' -> pad(dateTime.year.toLong() % 100, 2, padding ?: '0')
        'm' -> pad(dateTime.month.ordinal + 1L, 2, padding ?: '0')
        'd' -> pad(dateTime.day.toLong(), 2, padding ?: '0')
        'e' -> pad(dateTime.day.toLong(), 2, padding ?: ' ')
        'H' -> pad(dateTime.hour.toLong(), 2, padding ?: '0')
        'I' -> pad(((dateTime.hour + 11) % 12 + 1).toLong(), 2, padding ?: '0')
        'M' -> pad(dateTime.minute.toLong(), 2, padding ?: '0')
        'S' -> pad(dateTime.second.toLong(), 2, padding ?: '0')
        'L' -> pad(dateTime.nanosecond / 1_000_000L, 3, padding ?: '0')
        'j' -> pad(dateTime.date.dayOfYear.toLong(), 3, padding ?: '0')
        'p' -> if (dateTime.hour < 12) locale.am else locale.pm
        'b' -> locale.shortMonths[dateTime.month.ordinal]
        'B' -> locale.months[dateTime.month.ordinal]
        'a' -> locale.shortDays[dateTime.isoWeekday() % 7]
        'A' -> locale.days[dateTime.isoWeekday() % 7]
        'w' -> (dateTime.isoWeekday() % 7).toString()
        'u' -> dateTime.isoWeekday().toString()
        'Q' -> instant.toEpochMilliseconds().toString()
        's' -> (instant.toEpochMilliseconds() / 1_000).toString()
        else -> throw IllegalArgumentException("unsupported time directive: %$directive")
    }
}

private fun pad(
    value: Long,
    width: Int,
    fill: Char,
): String {
    if (fill == '-') return value.toString()
    val text = value.toString()
    return if (text.length >= width) text else fill.toString().repeat(width - text.length) + text
}
