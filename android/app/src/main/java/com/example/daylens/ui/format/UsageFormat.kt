package com.example.daylens.ui.format

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun hourlyScale(values: LongArray): Long {
    val step = 15 * 60_000L
    return maxOf(step, ((values.maxOrNull() ?: 0L) + step - 1) / step * step)
}

fun durationText(ms: Long): String {
    val minutes = (ms.coerceAtLeast(0) / 60_000)
    return when {
        minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
        minutes > 0 -> "${minutes}m"
        ms > 0 -> "<1m"
        else -> "0m"
    }
}
fun clockText(time: Long): String = DateTimeFormatter.ofPattern("h:mm a")
    .format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()))

fun hourLabel(hour: Int): String = "${if (hour % 12 == 0) 12 else hour % 12}${if (hour < 12) "a" else "p"}"
