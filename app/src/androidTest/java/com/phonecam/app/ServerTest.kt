package com.phonecam.app

import android.content.Intent
import android.graphics.BitmapFactory
import android.test.InstrumentationTestCase
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import org.json.JSONObject
import java.io.DataInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** O servidor do app principal atende os dois tipos de cliente: o atual (WebRTC) e o antigo. */
@Suppress("DEPRECATION")
class ServerTest : InstrumentationTestCase() {

    private val context get() = instrumentation.targetContext

    override fun tearDown() {
        ServerService.stop(context)
        waitFor("a vigia parar") { !ServerService.serving }
        super.tearDown()
    }

    fun testServesOldAndCurrentClients() {
        // No Android 14+ a câmera só liga com o app na tela.
        val home = instrumentation.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        ServerService.start(context)
        waitFor("a vigia ligar") { ServerService.state.value.running }
        val state = ServerService.state.value
        val port = WebServer.DEFAULT_PORT
        val base = "http://127.0.0.1:$port"

        // Cliente antigo.
        assertTrue(text("$base/antigo").contains("<title>PhoneCam</title>"))
        val token = JSONObject(text("$base/entrar?c=${state.code}")).getString("k")
        val picture = open("$base/foto.jpg?k=$token").inputStream.use { BitmapFactory.decodeStream(it) }
        assertTrue("foto com tamanho", picture != null && picture.width > 100)
        val sound = ByteArray(44 + 16_000)
        LiveStream("127.0.0.1:$port", "/som.wav?k=$token").use { DataInputStream(it).readFully(sound) }
        assertEquals("RIFF", String(sound, 0, 4))
        waitFor("o contador ver o cliente antigo") { ServerService.state.value.viewers == 1 }
        waitFor("o cliente antigo sair da contagem") { ServerService.state.value.viewers == 0 }

        // Cliente atual: o mesmo que o app abre em "Assistir".
        val viewer = instrumentation.startActivitySync(
            Intent(context, ViewerActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(ViewerActivity.EXTRA_URL, "$base/#${state.code}"),
        )
        val web = find(viewer.window.decorView) ?: throw AssertionError("sem WebView")
        waitFor("o vídeo ao vivo por WebRTC") {
            script(web, "var v = document.getElementById('video'); " +
                "document.getElementById('watch').dataset.state === 'live' && v.videoWidth > 0") == "true"
        }
        assertEquals(1, ServerService.state.value.viewers)
        instrumentation.runOnMainSync {
            viewer.finish()
            home.finish()
        }
    }

    private fun find(view: View): WebView? = when (view) {
        is WebView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
        else -> null
    }

    private fun script(web: WebView, code: String): String {
        val done = CountDownLatch(1)
        var result = ""
        instrumentation.runOnMainSync {
            web.evaluateJavascript(code) {
                result = it
                done.countDown()
            }
        }
        done.await(5, TimeUnit.SECONDS)
        return result
    }

    private fun waitFor(what: String, done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 30_000
        while (!done()) {
            if (System.currentTimeMillis() > deadline) fail("Esperei demais por $what")
            Thread.sleep(200)
        }
    }

    private fun open(address: String) = (URL(address).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5_000
        readTimeout = 10_000
    }

    private fun text(address: String) = open(address).inputStream.use { String(it.readBytes(), Charsets.UTF_8) }
}
