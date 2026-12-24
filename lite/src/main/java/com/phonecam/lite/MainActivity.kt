package com.phonecam.lite

import android.app.Activity
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ViewFlipper
import com.phonecam.app.Net
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var screens: ViewFlipper
    private var watcher: Watcher? = null
    private var since = 0L
    private var shownPicture: ByteArray? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main)
        screens = view(R.id.screens)

        click(R.id.use_camera) {
            LiteService.start(this)
            show(SERVER)
        }
        click(R.id.use_viewer) {
            view<EditText>(R.id.address).setText(Prefs.address(this))
            show(CLIENT)
            search()
        }
        click(R.id.switch_camera) { LiteService.instance?.nextCamera() }
        click(R.id.rotate) { LiteService.instance?.rotate() }
        click(R.id.new_code) { LiteService.instance?.renewCode() }
        click(R.id.restart) {
            Prefs.setRestart(this, !Prefs.restart(this))
            showRestart()
        }
        click(R.id.stop_server) {
            LiteService.stop(this)
            show(HOME)
        }
        click(R.id.search) { search() }
        click(R.id.connect) { connect() }
        click(R.id.mute) {
            val current = watcher ?: return@click
            current.muted = !current.muted
            view<Button>(R.id.mute).setText(if (current.muted) R.string.unmute else R.string.mute)
        }
        click(R.id.leave) { show(CLIENT) }

        showRestart()
        if (LiteService.instance != null) show(SERVER)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacksAndMessages(null)
        LiteService.instance?.frames?.preview = false
    }

    override fun onDestroy() {
        watcher?.stop()
        super.onDestroy()
    }

    @Deprecated("A tela é uma só; voltar troca de parte")
    override fun onBackPressed() {
        when (screens.displayedChild) {
            HOME -> @Suppress("DEPRECATION") super.onBackPressed()
            WATCH -> show(CLIENT)
            else -> show(HOME)
        }
    }

    private fun <T : View> view(id: Int): T = findViewById(id)

    private fun click(id: Int, action: () -> Unit) = view<View>(id).setOnClickListener { action() }

    private fun show(screen: Int) {
        if (screen != WATCH) {
            watcher?.stop()
            watcher = null
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        screens.displayedChild = screen
    }

    private fun showRestart() {
        view<Button>(R.id.restart).setText(if (Prefs.restart(this)) R.string.restart_on else R.string.restart_off)
    }

    /** Atualiza a tela da vigia e o contador enquanto o app está aberto. */
    private fun refresh() {
        val server = LiteService.instance
        server?.frames?.preview = screens.displayedChild == SERVER
        if (screens.displayedChild == SERVER && server != null) {
            view<TextView>(R.id.code).text = server.code.chunked(3).joinToString(" ")
            val urls = Net.localAddresses().joinToString("\n") { "$it:${server.port}" }
            view<TextView>(R.id.url).text = urls.ifEmpty { getString(R.string.no_wifi) }
            val viewers = server.frames.viewers
            view<TextView>(R.id.viewers).text =
                server.error ?: if (viewers == 0) getString(R.string.waiting) else getString(R.string.watching, viewers)
            thread {
                // A espera pela primeira foto não pode travar a tela.
                val picture = server.frames.latest(0) ?: return@thread
                if (picture === shownPicture) return@thread
                shownPicture = picture
                val bitmap = BitmapFactory.decodeByteArray(picture, 0, picture.size)
                handler.post { view<ImageView>(R.id.preview).setImageBitmap(bitmap) }
            }
        }
        if (screens.displayedChild == WATCH) {
            val total = (System.currentTimeMillis() - since) / 1000
            val days = total / 86_400
            val hours = total / 3_600 % 24
            val rest = "%02d:%02d".format(total / 60 % 60, total % 60)
            view<TextView>(R.id.clock).text = when {
                days > 0 -> "●  ${days}d %02d:$rest".format(hours)
                hours > 0 -> "●  $hours:$rest"
                else -> "●  $rest"
            }
        }
        handler.postDelayed(::refresh, 150)
    }

    private fun search() {
        val list = view<LinearLayout>(R.id.found)
        val status = view<TextView>(R.id.search_status)
        list.removeAllViews()
        status.setText(R.string.searching)
        status.visibility = View.VISIBLE
        thread {
            val found = Net.discover()
            handler.post {
                list.removeAllViews()
                if (found.isEmpty()) status.setText(R.string.nothing_found) else status.visibility = View.GONE
                found.forEach { server ->
                    val button = LayoutInflater.from(this).inflate(R.layout.found, list, false) as Button
                    val target = "${server.host}:${server.port}"
                    button.text = "${server.name}\n$target"
                    button.setOnClickListener { view<EditText>(R.id.address).setText(target) }
                    list.addView(button)
                }
                // Uma câmera só: já preenche o endereço.
                if (found.size == 1) view<EditText>(R.id.address).setText("${found[0].host}:${found[0].port}")
            }
        }
    }

    private fun connect() {
        var address = view<EditText>(R.id.address).text.toString().trim()
            .removePrefix("http://").substringBefore('/')
        val code = view<EditText>(R.id.code_input).text.toString().filter { it.isDigit() }
        val error = view<TextView>(R.id.connect_error)
        if (address.isEmpty() || code.length != 6) {
            error.setText(R.string.fill_fields)
            return
        }
        if (':' !in address) address += ":5159"
        error.text = ""
        Prefs.setAddress(this, address)
        view<ImageView>(R.id.video).setImageDrawable(null)
        view<Button>(R.id.mute).setText(R.string.mute)
        since = System.currentTimeMillis()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        show(WATCH)
        watcher = Watcher(
            address,
            code,
            onPicture = { view<ImageView>(R.id.video).setImageBitmap(it) },
            onState = { connected ->
                view<TextView>(R.id.link_state).setText(if (connected) R.string.empty else R.string.reconnecting)
            },
            onRefused = {
                show(CLIENT)
                error.text = it
            },
        )
    }

    private companion object {
        const val HOME = 0
        const val SERVER = 1
        const val CLIENT = 2
        const val WATCH = 3
    }
}
