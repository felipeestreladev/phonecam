package com.phonecam.app

import java.security.MessageDigest
import java.security.SecureRandom

/** Confere o código de acesso e freia tentativas de adivinhação. */
class AccessGuard(
    @Volatile var code: String,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    enum class Result { OK, WRONG, BLOCKED }

    private class Attempts(var failures: Int = 0, var blockedUntil: Long = 0)

    private val byIp = HashMap<String, Attempts>()

    @Synchronized
    fun check(ip: String, attempt: String): Result {
        val attempts = byIp.getOrPut(ip) { Attempts() }
        if (clock() < attempts.blockedUntil) return Result.BLOCKED
        if (MessageDigest.isEqual(attempt.toByteArray(), code.toByteArray())) {
            byIp.remove(ip)
            return Result.OK
        }
        attempts.failures++
        if (attempts.failures >= MAX_FAILURES) {
            attempts.failures = 0
            attempts.blockedUntil = clock() + BLOCK_MS
            return Result.BLOCKED
        }
        return Result.WRONG
    }

    companion object {
        const val MAX_FAILURES = 5
        const val BLOCK_MS = 60_000L

        fun newCode(): String = "%06d".format(SecureRandom().nextInt(1_000_000))
    }
}
