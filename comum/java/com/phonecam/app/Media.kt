package com.phonecam.app

import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.ByteArrayOutputStream
import kotlin.concurrent.thread

/** Imagem NV21 (o formato que as câmeras antigas entregam). */
object Nv21 {
    class Image(val data: ByteArray, val width: Int, val height: Int)

    /** Gira no sentido horário em passos de 90 graus. */
    fun rotate(src: ByteArray, width: Int, height: Int, degrees: Int): Image {
        val turn = ((degrees % 360) + 360) % 360
        if (turn == 0) return Image(src, width, height)
        val sideways = turn != 180
        val outWidth = if (sideways) height else width
        val outHeight = if (sideways) width else height
        val out = ByteArray(width * height * 3 / 2)

        // Brilho: um byte por ponto. Cor: um par de bytes a cada 2x2 pontos.
        fun plane(w: Int, h: Int, pixel: Int, from: Int) {
            val outRow = (if (sideways) h else w) * pixel
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val row: Int
                    val column: Int
                    when (turn) {
                        90 -> { row = x; column = h - 1 - y }
                        180 -> { row = h - 1 - y; column = w - 1 - x }
                        else -> { row = w - 1 - x; column = y }
                    }
                    val source = from + (y * w + x) * pixel
                    val target = from + row * outRow + column * pixel
                    for (i in 0 until pixel) out[target + i] = src[source + i]
                }
            }
        }
        plane(width, height, 1, 0)
        plane(width / 2, height / 2, 2, width * height)
        return Image(out, outWidth, outHeight)
    }

    fun jpeg(image: Image, quality: Int = 60): ByteArray {
        val out = ByteArrayOutputStream(32 * 1024)
        YuvImage(image.data, ImageFormat.NV21, image.width, image.height, null)
            .compressToJpeg(Rect(0, 0, image.width, image.height), quality, out)
        return out.toByteArray()
    }
}

/** PCM de 16 bits: deixa qualquer entrada em mono na taxa pedida. */
object Pcm {
    fun convert(data: ByteArray, rate: Int, channels: Int, outRate: Int): ByteArray {
        if (rate == outRate && channels == 1) return data
        val frames = data.size / (2 * channels)
        val outFrames = (frames.toLong() * outRate / rate).toInt()
        val out = ByteArray(outFrames * 2)
        for (i in 0 until outFrames) {
            // Média do trecho que vira uma amostra: evita chiado ao reduzir a taxa.
            val start = (i.toLong() * rate / outRate).toInt()
            val end = minOf(frames, maxOf(start + 1, ((i + 1L) * rate / outRate).toInt()))
            var sum = 0
            var count = 0
            for (frame in start until end) {
                for (channel in 0 until channels) {
                    val at = (frame * channels + channel) * 2
                    sum += (data[at + 1].toInt() shl 8) or (data[at].toInt() and 0xFF)
                    count++
                }
            }
            val value = if (count == 0) 0 else sum / count
            out[i * 2] = value.toByte()
            out[i * 2 + 1] = (value shr 8).toByte()
        }
        return out
    }
}

/** Microfone direto, sem WebRTC. */
class Mic(private val onSound: (data: ByteArray, rate: Int) -> Unit) {
    @Volatile
    private var running = false
    private var reader: Thread? = null

    @Synchronized
    fun start() {
        if (running) return
        val record = open() ?: return
        running = true
        reader = thread(name = "mic") {
            val buffer = ByteArray(record.sampleRate / 10) // 50 ms
            try {
                record.startRecording()
                while (running) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read <= 0) break
                    onSound(buffer.copyOf(read), record.sampleRate)
                }
            } catch (_: IllegalStateException) {
                // Outro app está com o microfone.
            } finally {
                record.release()
                running = false
            }
        }
    }

    @Synchronized
    fun stop() {
        running = false
        reader?.join(1000)
        reader = null
    }

    /** Aparelhos antigos nem sempre gravam a 16 kHz; 44,1 kHz todos gravam. */
    private fun open(): AudioRecord? {
        for (rate in intArrayOf(16_000, 44_100, 8_000)) {
            val minimum = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (minimum <= 0) continue
            val record = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, maxOf(minimum, rate / 2),
                )
            } catch (_: RuntimeException) {
                continue
            }
            if (record.state == AudioRecord.STATE_INITIALIZED) return record
            record.release()
        }
        return null
    }
}
