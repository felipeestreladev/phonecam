package com.phonecam.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReconnectTest {
    @Test
    fun stopsInsistingAfterTooManyAttemptsAndTriesAgainLater() {
        var attempts = emptyList<Long>()
        repeat(Reconnect.MAX_ATTEMPTS) { attempts = Reconnect.nextAttempts(attempts, 1_000L + it)!! }
        assertNull(Reconnect.nextAttempts(attempts, 2_000L))

        val later = 2_000L + Reconnect.ATTEMPT_WINDOW_MS
        assertEquals(listOf(later), Reconnect.nextAttempts(attempts, later))
    }
}
