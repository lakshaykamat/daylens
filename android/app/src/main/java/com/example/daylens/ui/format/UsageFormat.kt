package com.example.daylens.ui.format

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun durationText(ms: Long): String {
    val minutes = (ms.coerceAtLeast(0) / 60_000)
    return when {
        minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
        minutes > 0 -> "${minutes}m"
        ms > 0 -> "<1m"
        else -> "0m"
    }
}
private val clockFormat = DateTimeFormatter.ofPattern("HH:mm")

fun clockText(time: Long): String = clockFormat
    .format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()))

fun peakTimeText(hour: Int): String {
    require(hour in 0..23)
    return "${hourLabel(hour).substringBefore(':')}–${hourLabel((hour + 1) % 24).substringBefore(':')}"
}

fun hourLabel(hour: Int): String = LocalTime.of(hour, 0).format(clockFormat)
