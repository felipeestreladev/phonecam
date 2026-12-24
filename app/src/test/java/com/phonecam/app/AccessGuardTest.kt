package com.phonecam.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessGuardTest {
    private var now = 0L
    private val guard = AccessGuard("123456") { now }

    @Test
    fun rightCodeEnters() {
        assertEquals(AccessGuard.Result.OK, guard.check("a", "123456"))
    }

    @Test
    fun blocksAfterRepeatedErrorsEvenWithRightCode() {
        repeat(AccessGuard.MAX_FAILURES - 1) {
            assertEquals(AccessGuard.Result.WRONG, guard.check("a", "000000"))
        }
        assertEquals(AccessGuard.Result.BLOCKED, guard.check("a", "000000"))
        assertEquals(AccessGuard.Result.BLOCKED, guard.check("a", "123456"))
        // Outro aparelho não paga pelo erro do primeiro.
        assertEquals(AccessGuard.Result.OK, guard.check("b", "123456"))
    }

    @Test
    fun unblocksAfterTheWait() {
        repeat(AccessGuard.MAX_FAILURES) { guard.check("a", "000000") }
        now += AccessGuard.BLOCK_MS
        assertEquals(AccessGuard.Result.OK, guard.check("a", "123456"))
    }

    @Test
    fun newCodeHasSixDigits() {
        repeat(50) { assertTrue(AccessGuard.newCode().matches(Regex("\\d{6}"))) }
    }
}
