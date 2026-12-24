package com.phonecam.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.DataInputStream
import java.net.ServerSocket
import kotlin.concurrent.thread

class LiveStreamTest {
    @Test
    fun joinsTheChunksAndSkipsTheHeaders() {
        ServerSocket(0).use { server ->
            thread {
                server.accept().use {
                    it.getInputStream().read(ByteArray(512))
                    it.getOutputStream().write(
                        "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n3\r\nabc\r\n2\r\nde\r\n0\r\n\r\n".toByteArray(),
                    )
                }
            }
            val bytes = ByteArray(5)
            LiveStream("127.0.0.1:${server.localPort}", "/som.wav").use {
                DataInputStream(it).readFully(bytes)
                assertEquals(-1, it.read())
            }
            assertEquals("abcde", String(bytes))
        }
    }
}
