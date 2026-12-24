package com.phonecam.app

import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Lê uma resposta sem fim (o áudio) direto no soquete. No Android 4, o `HttpURLConnection`
 * tenta ler "até o fim" antes de fechar e nunca volta.
 */
class LiveStream(address: String, path: String) : InputStream() {
    private val socket = Socket()
    private val input: InputStream
    private var left = 0

    init {
        try {
            val host = address.substringBeforeLast(':')
            val port = address.substringAfterLast(':').toIntOrNull() ?: throw IOException("Endereço sem porta")
            socket.connect(InetSocketAddress(host, port), 4_000)
            socket.soTimeout = 6_000
            socket.getOutputStream().write("GET $path HTTP/1.1\r\nHost: $address\r\nConnection: close\r\n\r\n".toByteArray())
            input = BufferedInputStream(socket.getInputStream())
            val status = line()
            if (" 200 " !in status) throw IOException("Resposta: $status")
            while (line().isNotEmpty()) Unit
        } catch (e: IOException) {
            socket.close()
            throw e
        }
    }

    private fun line(): String {
        val text = StringBuilder()
        while (true) {
            val next = input.read()
            if (next < 0) throw IOException("Conexão encerrada")
            if (next == '\n'.code) return text.toString()
            if (next != '\r'.code) text.append(next.toChar())
        }
    }

    override fun read(): Int {
        val one = ByteArray(1)
        return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xFF
    }

    /** O corpo vem em pedaços: cada um começa com o próprio tamanho em hexadecimal. */
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (left == 0) {
            var size = line()
            if (size.isEmpty()) size = line() // quebra de linha do pedaço anterior
            left = size.trim().toIntOrNull(16) ?: throw IOException("Pedaço inválido")
            if (left == 0) return -1
        }
        val count = input.read(buffer, offset, minOf(length, left))
        if (count > 0) left -= count
        return count
    }

    override fun close() = socket.close()
}
