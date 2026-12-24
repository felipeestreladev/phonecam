package com.phonecam.lite

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.test.InstrumentationTestCase
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ImageView
import com.phonecam.app.LiveStream
import com.phonecam.app.SavedCameras
import org.json.JSONObject
import java.io.DataInputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Roda dentro do aparelho antigo, com câmera e microfone de verdade:
 * liga a vigia, assiste pelo protocolo e assiste pelo próprio app.
 */
@Suppress("DEPRECATION")
class Android4Test : InstrumentationTestCase() {

    private lateinit var context: Context
    private lateinit var activity: MainActivity

    override fun setUp() {
        super.setUp()
        context = instrumentation.targetContext
        LiteService.stop(context)
        SavedCameras.save(context, emptyList())
        waitFor("a vigia anterior parar") { LiteService.instance == null }
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as MainActivity
        instrumentation.waitForIdleSync()
    }

    override fun tearDown() {
        ui { activity.finish() }
        LiteService.stop(context)
        waitFor("a vigia parar") { LiteService.instance == null }
        super.tearDown()
    }

    fun testServesVideoAndSoundOnlyToWhoHasTheCode() {
        picture("home")
        click(R.id.use_camera)
        val server = startedServer()
        val base = "http://127.0.0.1:${server.port}"

        assertTrue("a raiz é a página nova, no modo simples", text("$base/").contains("data-transport=\"simples\""))
        assertTrue("a antiga continua", text("$base/antigo").contains("<title>PhoneCam</title>"))
        assertEquals(403, status("$base/foto.jpg?k=nada"))
        val wrong = if (server.code == "000000") "111111" else "000000"
        assertEquals("Código errado.", JSONObject(text("$base/entrar?c=$wrong")).getString("erro"))
        val token = JSONObject(text("$base/entrar?c=${server.code}")).getString("k")

        val first = photo("$base/foto.jpg?k=$token")
        assertNotNull("diz qual é a câmera", open("$base/foto.jpg?k=$token").getHeaderField("X-Camera"))
        assertTrue("foto com tamanho", first.width > 100 && first.height > 100)
        assertEquals(1, server.frames.viewers)

        val bytes = ByteArray(44 + 16_000) // cabeçalho + meio segundo
        LiveStream("127.0.0.1:${server.port}", "/som.wav?k=$token").use { DataInputStream(it).readFully(bytes) }
        assertEquals("RIFF", String(bytes, 0, 4))
        waitFor("o servidor soltar o áudio") { !server.listening }

        picture("server", 1_500)

        click(R.id.rotate)
        Thread.sleep(600)
        val turned = photo("$base/foto.jpg?k=$token")
        assertEquals("girou 90 graus", first.width to first.height, turned.height to turned.width)

        if (server.camera!!.count > 1) {
            click(R.id.switch_camera)
            Thread.sleep(2_000)
            assertTrue("a outra câmera também entrega", photo("$base/foto.jpg?k=$token").width > 100)
        }

        ui { server.renewCode() }
        assertEquals("código novo derruba quem estava", 403, status("$base/foto.jpg?k=$token"))
    }

    fun testWatchesACameraWithTheAppItself() {
        click(R.id.use_camera)
        val server = startedServer()
        val address = "127.0.0.1:${server.port}"
        val code = server.code

        ui { activity.onBackPressed() }
        click(R.id.use_viewer)
        Thread.sleep(2_500)
        picture("search")
        ui {
            activity.findViewById<EditText>(R.id.name_input).setText("Portão da garagem lá dos fundos")
            activity.findViewById<EditText>(R.id.address).setText(address)
            activity.findViewById<EditText>(R.id.code_input).setText(code)
        }
        click(R.id.connect)
        val video = activity.findViewById<ImageView>(R.id.video)
        waitFor("a imagem aparecer") { (video.drawable as? BitmapDrawable)?.bitmap != null }
        picture("watch", 1_500)
        assertEquals(1, server.frames.viewers)

        // Girar só na tela de quem assiste: a foto deita e o ajuste fica na câmera salva.
        fun wide() = (video.drawable as BitmapDrawable).bitmap.let { it.width > it.height }
        var before = false
        ui { before = wide() }
        click(R.id.turn)
        waitFor("a imagem girar") { wide() != before }
        assertTrue("giro salvo", SavedCameras.load(context)[0].turns.endsWith("=90"))
        click(R.id.leave)
        // Saiu: o som tem que parar de ser enviado, para o microfone desligar.
        waitFor("o servidor soltar o áudio") { !server.listening }

        // A câmera ficou salva e abre com um toque, sem digitar nada.
        val saved = SavedCameras.load(context)
        assertEquals(listOf(address to code), saved.map { it.address to it.code })
        assertEquals("o nome digitado, cortado no limite", "Portão da garagem lá dos", saved[0].name)
        ui { activity.findViewById<EditText>(R.id.code_input).setText("") }
        val list = activity.findViewById<LinearLayout>(R.id.saved)
        waitFor("a câmera salva aparecer no ar") {
            list.getChildAt(0)?.findViewById<Button>(R.id.open)?.text?.contains("No ar") == true
        }
        picture("saved", 800)
        ui { video.setImageDrawable(null) }
        ui { list.getChildAt(0).findViewById<Button>(R.id.open).performClick() }
        waitFor("a imagem voltar") { (video.drawable as? BitmapDrawable)?.bitmap != null }
        assertEquals("voltou girada", !before, wide())
        click(R.id.leave)
        waitFor("o servidor soltar o áudio") { !server.listening }
    }

    private fun startedServer(): LiteService {
        waitFor("a vigia ligar") { LiteService.instance != null }
        return LiteService.instance!!
    }

    private fun ui(block: () -> Unit) {
        instrumentation.runOnMainSync { block() }
        instrumentation.waitForIdleSync()
    }

    private fun click(id: Int) = ui { activity.findViewById<android.view.View>(id).performClick() }

    private fun waitFor(what: String, done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 20_000
        while (!done()) {
            if (System.currentTimeMillis() > deadline) fail("Esperei demais por $what")
            Thread.sleep(100)
        }
    }

    private fun open(address: String) = (URL(address).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5_000
        readTimeout = 10_000
    }

    private fun status(address: String) = open(address).responseCode

    private fun text(address: String) = open(address).inputStream.use { String(it.readBytes(), Charsets.UTF_8) }

    private fun photo(address: String): Bitmap =
        open(address).inputStream.use { BitmapFactory.decodeStream(it) } ?: throw AssertionError("foto inválida")

    /** Guarda como a tela ficou, para conferir depois. */
    private fun picture(name: String, waitMs: Long = 800) {
        Thread.sleep(waitMs)
        var shot: Bitmap? = null
        ui {
            val view = activity.window.decorView
            shot = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                .also { view.draw(Canvas(it)) }
        }
        context.openFileOutput("$name.png", Context.MODE_WORLD_READABLE).use {
            shot!!.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
