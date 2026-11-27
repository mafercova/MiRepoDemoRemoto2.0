package com.example.fakewhatsapp

import android.content.Context
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object PresenceFormatter {
    private const val ONLINE_WINDOW_SECONDS = 90L
    private const val CLOCK_SKEW_SECONDS = 60L

    fun label(context: Context, lastAccess: String?): String {
        val timestamp = lastAccess?.let { value ->
            runCatching { Instant.parse(value) }.getOrNull()
        } ?: return context.getString(R.string.last_seen_unknown)

        val ageSeconds = Duration.between(timestamp, Instant.now()).seconds
        if (ageSeconds in -CLOCK_SKEW_SECONDS..ONLINE_WINDOW_SECONDS) {
            return context.getString(R.string.online)
        }

        val formatted = DateTimeFormatter.ofPattern("dd MMM, HH:mm", Locale.getDefault())
            .withZone(ZoneId.systemDefault())
            .format(timestamp)
        return context.getString(R.string.last_seen, formatted)
    }
}
