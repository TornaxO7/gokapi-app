package dev.tornax.gokapi.ui

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Formatting that follows the system language (e.g. „24.11.2026, 14:00“ vs. „Nov 24, 2026, 2:00 PM“). */
object Format {

    fun dateTime(
        epochSeconds: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): String = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale)
        .format(Instant.ofEpochSecond(epochSeconds).atZone(zone))

    /** „2.4 MB“ / „2,4 MB“ depending on the locale. */
    fun bytes(size: Long, locale: Locale = Locale.getDefault()): String {
        if (size < 1024) return "$size B"
        val units = listOf("kB", "MB", "GB", "TB")
        var value = size.toDouble() / 1024
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return DecimalFormat("0.#", DecimalFormatSymbols.getInstance(locale)).format(value) + " " + units[unit]
    }
}
