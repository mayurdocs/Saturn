package com.music.saturn.components

import java.util.Locale

/** Formats seconds as m:ss (e.g. 222 -> "3:42"). Used for durations and player time labels. */
fun formatDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", safe / 60, safe % 60)
}

fun formatRemaining(totalSeconds: Int): String = "-${formatDuration(totalSeconds)}"

/** Compact collection length, e.g. "48 min" or "1 hr 14 min". */
fun formatTotalDuration(totalSeconds: Int): String {
    val minutes = (totalSeconds.coerceAtLeast(0) + 30) / 60
    val hours = minutes / 60
    val remainingMinutes = minutes % 60
    return when {
        hours <= 0 -> "$minutes min"
        remainingMinutes == 0 -> "$hours hr"
        else -> "$hours hr $remainingMinutes min"
    }
}
