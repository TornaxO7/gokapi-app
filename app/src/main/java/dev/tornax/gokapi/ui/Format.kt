package dev.tornax.gokapi.ui

import java.text.DecimalFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Format {
    private val dateTime = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm", Locale.GERMANY)

    fun dateTime(epochSeconds: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        dateTime.format(Instant.ofEpochSecond(epochSeconds).atZone(zone))

    /** „2.4 MB“ – same style as Gokapi's own `Size` field. */
    fun bytes(size: Long): String {
        if (size < 1024) return "$size B"
        val units = listOf("kB", "MB", "GB", "TB")
        var value = size.toDouble() / 1024
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return DecimalFormat("0.#").format(value).replace(',', '.') + " " + units[unit]
    }
}
