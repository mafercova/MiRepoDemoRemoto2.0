package com.example.fakewhatsapp

import android.content.Context
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock

class PresenceFormatterTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = mock(Context::class.java) { invocation ->
            val args = invocation.arguments
            when (args[0]) {
                R.string.online -> "ONLINE"
                R.string.last_seen_unknown -> "UNKNOWN"
                R.string.last_seen -> "LAST_SEEN ${args[1]}"
                else -> null
            }
        }
    }

    private fun secondsAgo(seconds: Long): String =
        Instant.now().minusSeconds(seconds).toString()

    @Test
    fun nullTimestamp_isUnknown() {
        assertEquals("UNKNOWN", PresenceFormatter.label(context, null))
    }

    @Test
    fun invalidTimestamp_isUnknown() {
        assertEquals("UNKNOWN", PresenceFormatter.label(context, "no-es-una-fecha"))
        assertEquals("UNKNOWN", PresenceFormatter.label(context, ""))
    }

    @Test
    fun justNow_isOnline() {
        assertEquals("ONLINE", PresenceFormatter.label(context, secondsAgo(0)))
    }

    @Test
    fun withinOnlineWindow_isOnline() {
        assertEquals("ONLINE", PresenceFormatter.label(context, secondsAgo(60)))
    }

    @Test
    fun slightlyInFuture_withinClockSkew_isOnline() {
        assertEquals("ONLINE", PresenceFormatter.label(context, secondsAgo(-30)))
    }

    @Test
    fun beyondOnlineWindow_showsLastSeen() {
        val ts = Instant.now().minusSeconds(300)
        val expected = DateTimeFormatter.ofPattern("dd MMM, HH:mm", Locale.getDefault())
            .withZone(ZoneId.systemDefault())
            .format(ts)
        assertEquals("LAST_SEEN $expected", PresenceFormatter.label(context, ts.toString()))
    }

    @Test
    fun farInFuture_beyondClockSkew_showsLastSeen() {
        val result = PresenceFormatter.label(context, secondsAgo(-3600))
        assertEquals(true, result.startsWith("LAST_SEEN "))
    }
}
