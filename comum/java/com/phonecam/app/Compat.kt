package com.phonecam.app

import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Response
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.TimeUnit

/** A foto mais recente da câmera e quem está pedindo. */
class FrameHub(private val clock: () -> Long = System::currentTimeMillis) {
    private val lock = Object()
    private var jpeg: ByteArray? = null
    private var takenAt = 0L
    private val askedAt = HashMap<String, Long>()

    /** A tela do próprio aparelho está mostrando a imagem. */
    @Volatile
    var preview = false

    /** Só vale a pena gerar foto se alguém vai ver. */
    val wanted: Boolean
        get() = preview || viewers > 0

    val viewers: Int
        get() = synchronized(lock) {
            val limit = clock() - VIEWER_TIMEOUT_MS
            askedAt.values.count { it > limit }
        }

    fun publish(picture: ByteArray) = synchronized(lock) {
        jpeg = picture
        takenAt = clock()
        lock.notifyAll()
    }

    fun touch(viewer: String) = synchronized(lock) { askedAt[viewer] = clock() }

    /** Espera até [waitMs] por uma foto recente; null se a câmera parou. */
    fun latest(waitMs: Long = 3_000): ByteArray? = synchronized(lock) {
        val deadline = System.currentTimeMillis() + waitMs
        while (jpeg == null || clock() - takenAt > STALE_MS) {
            val left = deadline - System.currentTimeMillis()
            if (left <= 0) return@synchronized null
            lock.wait(left)
        }
        jpeg
    }

    fun clear() = synchronized(lock) {
        jpeg = null
        askedAt.clear()
    }

    private companion object {
        const val STALE_MS = 2_000L
        const val VIEWER_TIMEOUT_MS = 4_000L
    }
}

/** Distribui o som, sempre em 16 kHz mono, para quem estiver ouvindo. */
class AudioHub {
    private class Listener : InputStream() {
        val queue = LinkedBlockingDeque<ByteArray>(40)

        @Volatile
        var closed = false
        var onClose: () -> Unit = {}
        private var current = header()
        private var position = 0

        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xFF
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (position >= current.size) {
                if (closed) return -1
                // Sem som por 1 s: manda um silêncio curto, que também revela conexão caída.
                current = queue.poll(1, TimeUnit.SECONDS) ?: ByteArray(RATE / 50)
                position = 0
            }
            val count = minOf(length, current.size - position)
            System.arraycopy(current, position, buffer, offset, count)
            position += count
            return count
        }

        override fun close() {
            closed = true
            onClose()
        }
    }

    private val listeners = CopyOnWriteArrayList<Listener>()

    val listening: Boolean
        get() = listeners.isNotEmpty()

    fun publish(data: ByteArray, rate: Int, channels: Int = 1) {
        if (listeners.isEmpty()) return
        val sound = Pcm.convert(data, rate, channels, RATE)
        listeners.forEach {
            // Quem não acompanha perde o som velho, em vez de acumular atraso.
            while (!it.queue.offerLast(sound)) it.queue.pollFirst()
        }
    }

    /** Um WAV sem fim. */
    fun open(): InputStream {
        val listener = Listener()
        listener.onClose = { listeners.remove(listener) }
        listeners.add(listener)
        return listener
    }

    fun closeAll() {
        listeners.forEach { it.close() }
    }

    companion object {
        const val RATE = 16_000

        fun header(): ByteArray {
            val out = ByteArray(44)
            fun text(at: Int, value: String) = value.forEachIndexed { i, c -> out[at + i] = c.code.toByte() }
            fun number(at: Int, value: Int, bytes: Int) {
                for (i in 0 until bytes) out[at + i] = (value shr (8 * i)).toByte()
            }
            text(0, "RIFF")
            number(4, Int.MAX_VALUE, 4)
            text(8, "WAVE")
            text(12, "fmt ")
            number(16, 16, 4)
            number(20, 1, 2) // PCM
            number(22, 1, 2) // mono
            number(24, RATE, 4)
            number(28, RATE * 2, 4)
            number(32, 2, 2)
            number(34, 16, 2)
            text(36, "data")
            number(40, Int.MAX_VALUE - 36, 4)
            return out
        }
    }
}

/**
 * Protocolo para aparelhos antigos, sem WebRTC: entra com o código, pede uma foto atrás da outra
 * e ouve um WAV contínuo.
 */
class Compat(
    private val guard: AccessGuard,
    val frames: FrameHub,
    val audio: AudioHub,
    private val page: () -> ByteArray,
) {
    private val tokens = LinkedHashSet<String>()

    /** Qual câmera está filmando, para a tela de quem assiste. */
    var camera: () -> String? = { null }

    /** Desconecta todo mundo (código novo ou vigia desligada). */
    fun revoke() {
        synchronized(tokens) { tokens.clear() }
        audio.closeAll()
        frames.clear()
    }

    /** Null quando o endereço não é deste protocolo. */
    fun handle(session: IHTTPSession): Response? {
        if (session.method != NanoHTTPD.Method.GET) return null
        return when (session.uri) {
            "/antigo" -> bytes("text/html; charset=utf-8", page())
            "/entrar" -> enter(session)
            "/foto.jpg" -> withToken(session) { token ->
                frames.touch(token)
                val picture = frames.latest()
                if (picture == null) {
                    text(Response.Status.INTERNAL_ERROR, "sem imagem")
                } else {
                    bytes("image/jpeg", picture).apply { camera()?.let { addHeader("X-Camera", it) } }
                }
            }
            "/som.wav" -> withToken(session) {
                NanoHTTPD.newChunkedResponse(Response.Status.OK, "audio/wav", audio.open()).noCache()
            }
            else -> null
        }
    }

    private fun enter(session: IHTTPSession): Response {
        val result = guard.check(session.remoteIpAddress ?: "?", session.param("c"))
        val answer = JSONObject()
        when (result) {
            AccessGuard.Result.OK -> answer.put("k", newToken())
            AccessGuard.Result.WRONG -> answer.put("erro", "Código errado.")
            AccessGuard.Result.BLOCKED -> answer.put("erro", "Muitas tentativas. Espere 1 minuto.")
        }
        return bytes("application/json; charset=utf-8", answer.toString().toByteArray())
    }

    private fun newToken(): String {
        val random = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val token = random.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        synchronized(tokens) {
            tokens.add(token)
            if (tokens.size > MAX_TOKENS) tokens.remove(tokens.first())
        }
        return token
    }

    private fun withToken(session: IHTTPSession, block: (String) -> Response): Response {
        val token = session.param("k")
        val known = synchronized(tokens) { token in tokens }
        return if (known) block(token) else text(Response.Status.FORBIDDEN, "entre com o código")
    }

    private fun IHTTPSession.param(name: String) = parameters[name]?.firstOrNull().orEmpty()

    private fun Response.noCache() = apply { addHeader("Cache-Control", "no-store") }

    private fun bytes(type: String, body: ByteArray) = NanoHTTPD.newFixedLengthResponse(
        Response.Status.OK, type, ByteArrayInputStream(body), body.size.toLong(),
    ).noCache()

    private fun text(status: Response.Status, body: String) =
        NanoHTTPD.newFixedLengthResponse(status, NanoHTTPD.MIME_PLAINTEXT, body).noCache()

    private companion object {
        const val MAX_TOKENS = 32
    }
}
