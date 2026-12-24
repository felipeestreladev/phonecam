package com.phonecam.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class CompatTest {
    // 4x2: oito bytes de brilho e dois pares de cor.
    private val image = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 10, 11, 20, 21)

    @Test
    fun rotatesNv21KeepingColourPairsTogether() {
        val quarter = Nv21.rotate(image, 4, 2, 90)
        assertEquals(2 to 4, quarter.width to quarter.height)
        assertArrayEquals(byteArrayOf(5, 1, 6, 2, 7, 3, 8, 4, 10, 11, 20, 21), quarter.data)
        assertArrayEquals(byteArrayOf(8, 7, 6, 5, 4, 3, 2, 1, 20, 21, 10, 11), Nv21.rotate(image, 4, 2, 180).data)
        assertArrayEquals(byteArrayOf(4, 8, 3, 7, 2, 6, 1, 5, 20, 21, 10, 11), Nv21.rotate(image, 4, 2, 270).data)
    }

    @Test
    fun turnsAnyInputInto16kMono() {
        // 48 kHz estéreo: 6 quadros viram 2 amostras com a média de cada trecho.
        val samples = shortArrayOf(10, 30, 10, 30, 10, 30, -4, -8, -4, -8, -4, -8)
        val data = ByteArray(samples.size * 2)
        samples.forEachIndexed { i, v ->
            data[i * 2] = v.toInt().toByte()
            data[i * 2 + 1] = (v.toInt() shr 8).toByte()
        }
        assertArrayEquals(byteArrayOf(20, 0, -6, -1), Pcm.convert(data, 48_000, 2, 16_000))
    }

    @Test
    fun countsOnlyViewersStillAsking() {
        var now = 10_000L
        val hub = FrameHub { now }
        hub.touch("a")
        hub.touch("b")
        assertEquals(2, hub.viewers)
        now += 5_000
        hub.touch("b")
        assertEquals(1, hub.viewers)
    }
}
