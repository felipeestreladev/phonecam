package com.phonecam.lite

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import com.phonecam.app.LiveStream
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Modo cliente, todo nativo: não depende do navegador antigo do aparelho. */
class Watcher(
    private val address: String,
    private val code: String,
    private val onPicture: (picture: Bitmap, camera: String) -> Unit,
    private val onState: (connected: Boolean) -> Unit,
    private val onRefused: (String) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var running = true

    @Volatile
    private var token = ""

    @Volatile
    var muted = false

    init {
        thread(name = "watch") { video() }
        thread(name = "listen") { sound() }
    }

    fun stop() {
        running = false
        main.removeCallbacksAndMessages(null)
    }

    private fun post(block: () -> Unit) {
        main.post { if (running) block() }
    }

    private fun open(path: String): HttpURLConnection {
        val connection = URL("http://$address$path").openConnection() as HttpURLConnection
        connection.connectTimeout = 4_000
        connection.readTimeout = 6_000
        return connection
    }

    private fun video() {
        while (running) {
            try {
                if (token.isEmpty() && !enter()) return
                val connection = open("/foto.jpg?k=$token")
                if (connection.responseCode == 403) {
                    // O servidor reiniciou ou trocou o código: entra de novo.
                    token = ""
                    continue
                }
                val picture = connection.inputStream.use { BitmapFactory.decodeStream(it) }
                    ?: throw IOException("Foto inválida")
                val camera = connection.getHeaderField("X-Camera").orEmpty()
                post {
                    onState(true)
                    onPicture(picture, camera)
                }
                Thread.sleep(60)
            } catch (_: IOException) {
                post { onState(false) }
                Thread.sleep(1_000)
            }
        }
    }

    /** False quando o código foi recusado: não adianta insistir. */
    private fun enter(): Boolean {
        val answer = open("/entrar?c=$code").inputStream.use { JSONObject(String(it.readBytes(), Charsets.UTF_8)) }
        token = answer.optString("k")
        if (token.isNotEmpty()) return true
        post { onRefused(answer.optString("erro", "Não foi possível entrar.")) }
        return false
    }

    @Suppress("DEPRECATION")
    private fun sound() {
        val rate = 16_000
        val minimum = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack(
            AudioManager.STREAM_MUSIC, rate, AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(minimum, rate / 2), AudioTrack.MODE_STREAM,
        )
        val buffer = ByteArray(1_600)
        try {
            track.play()
            while (running) {
                if (token.isEmpty()) {
                    Thread.sleep(300)
                    continue
                }
                try {
                    LiveStream(address, "/som.wav?k=$token").use { input ->
                        var skip = 44
                        var pending = 0
                        while (running) {
                            val read = input.read(buffer, pending, buffer.size - pending)
                            if (read < 0) break
                            var length = pending + read
                            if (skip > 0) {
                                val cut = minOf(skip, length)
                                System.arraycopy(buffer, cut, buffer, 0, length - cut)
                                length -= cut
                                skip -= cut
                            }
                            // Amostras têm 2 bytes: o que sobrar fica para a próxima leitura.
                            val whole = length and 1.inv()
                            if (!muted && whole > 0) track.write(buffer, 0, whole)
                            pending = length - whole
                            if (pending > 0) buffer[0] = buffer[whole]
                        }
                    }
                } catch (_: IOException) {
                    Thread.sleep(1_000)
                }
            }
        } finally {
            track.release()
        }
    }
}
