package com.phonecam.lite

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputFilter
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ViewFlipper
import com.phonecam.app.CameraLink
import com.phonecam.app.Found
import com.phonecam.app.Net
import com.phonecam.app.SavedCamera
import com.phonecam.app.SavedCameras
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var screens: ViewFlipper
    private var watcher: Watcher? = null
    /** A câmera que está sendo assistida, a última foto dela e de qual lente veio. */
    private var picture: Bitmap? = null
    private var watched: SavedCamera? = null
    private var lens = ""
    private var since = 0L
    private var shownPicture: ByteArray? = null
    private var found = emptyList<Found>()
    // Para cada endereço salvo, onde a câmera respondeu agora ("" se não respondeu).
    private val where = HashMap<String, String>()
    private var checking = false
    private var checkedAt = 0L
    // Câmera salva que trocou de código: o endereço que ela tinha e o que foi para o formulário.
    private var changedFrom = ""
    private var changedTo = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main)
        screens = view(R.id.screens)
        limitName(view(R.id.name_input))

        click(R.id.use_camera) {
            LiteService.start(this)
            show(SERVER)
        }
        click(R.id.use_viewer) {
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
        click(R.id.turn) {
            val camera = watched ?: return@click
            // Antes da primeira foto ainda não se sabe qual é a lente.
            if (picture == null) return@click
            val degrees = ((camera.turn(lens) ?: 0) + 90) % 360
            watched = camera.withTurn(lens, degrees)
            SavedCameras.save(this, SavedCameras.setTurn(SavedCameras.load(this), camera.address, lens, degrees))
            showPicture()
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
        if (screen == CLIENT) {
            showSaved()
            checkedAt = 0
        }
    }

    private fun limitName(field: EditText) {
        field.filters = arrayOf<InputFilter>(InputFilter.LengthFilter(SavedCameras.NAME_MAX))
    }

    private fun showSaved() {
        val list = view<LinearLayout>(R.id.saved)
        val cameras = SavedCameras.load(this)
        view<View>(R.id.saved_card).visibility = if (cameras.isEmpty()) View.GONE else View.VISIBLE
        list.removeAllViews()
        cameras.forEach { camera ->
            val row = LayoutInflater.from(this).inflate(R.layout.saved, list, false)
            val current = where[camera.address]
            row.findViewById<Button>(R.id.open).apply {
                text = label(camera.name, current)
                setOnClickListener {
                    val target = current?.takeIf { it.isNotEmpty() } ?: camera.address
                    open(target, camera.code, camera.address, camera)
                }
            }
            row.findViewById<Button>(R.id.edit).setOnClickListener { edit(camera) }
            list.addView(row)
        }
    }

    /** Nome na primeira linha; embaixo, a bolinha verde quando está no ar. */
    private fun label(name: String, current: String?): CharSequence {
        val online = !current.isNullOrEmpty()
        val state = getString(
            if (current == null) R.string.checking else if (online) R.string.online else R.string.offline,
        )
        return SpannableString("$name\n●  $state").apply {
            val color = if (online) 0xFF10B981.toInt() else 0xFF8A97B5.toInt()
            setSpan(ForegroundColorSpan(color), name.length + 1, name.length + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun edit(camera: SavedCamera) {
        val name = EditText(this).apply {
            setSingleLine()
            limitName(this)
            setText(camera.name)
        }
        fun change(list: List<SavedCamera>) {
            SavedCameras.save(this, list)
            showSaved()
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.edit_title)
            .setMessage(camera.address)
            .setView(name)
            .setPositiveButton(R.string.save) { _, _ ->
                change(SavedCameras.rename(SavedCameras.load(this), camera.address, name.text.toString()))
            }
            .setNegativeButton(R.string.remove) { _, _ ->
                change(SavedCameras.remove(SavedCameras.load(this), camera.address))
            }
            .setNeutralButton(R.string.cancel, null)
            .show()
    }

    /** Com a tela aberta, confere a cada 5 s quais câmeras salvas estão no ar. */
    private fun checkSaved() {
        if (checking || System.currentTimeMillis() - checkedAt < 5_000) return
        val cameras = SavedCameras.load(this)
        if (cameras.isEmpty()) return
        checking = true
        thread {
            val nearby = lazy { Net.discover() }
            val now = cameras.map { it.address to SavedCameras.locate(it, cameras, { nearby.value }).orEmpty() }
            handler.post {
                checking = false
                checkedAt = System.currentTimeMillis()
                val changed = now.any { (address, current) -> where[address] != current }
                now.forEach { (address, current) -> where[address] = current }
                if (changed && screens.displayedChild == CLIENT) showSaved()
            }
        }
    }

    private fun showRestart() {
        view<Button>(R.id.restart).setText(if (Prefs.restart(this)) R.string.restart_on else R.string.restart_off)
    }

    /** Atualiza a tela da vigia e o contador enquanto o app está aberto. */
    private fun refresh() {
        if (screens.displayedChild == CLIENT) checkSaved()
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
                this.found = found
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
        val address = CameraLink.normalize(view<EditText>(R.id.address).text.toString())
        val code = view<EditText>(R.id.code_input).text.toString().filter { it.isDigit() }
        if (address.isEmpty() || code.length != 6) {
            view<TextView>(R.id.connect_error).setText(R.string.fill_fields)
            return
        }
        val name = view<EditText>(R.id.name_input).text.toString()
        open(address, code, if (address == changedTo) changedFrom else address, null, name)
    }

    /** Confere o código antes de assistir, e só então guarda a câmera. */
    private fun open(address: String, code: String, previous: String, known: SavedCamera?, name: String = "") {
        val button = view<Button>(R.id.connect)
        if (!button.isEnabled) return
        val error = view<TextView>(R.id.connect_error)
        error.text = ""
        button.isEnabled = false
        button.setText(R.string.connecting)
        thread {
            val result = CameraLink.check(address, code)
            handler.post {
                button.isEnabled = true
                button.setText(R.string.connect)
                // Se a pessoa já saiu da tela, não abre nada por cima.
                if (screens.displayedChild != CLIENT) return@post
                when (result) {
                    CameraLink.Check.OK -> {
                        val device = found.firstOrNull { "${it.host}:${it.port}" == address }?.name
                            ?: known?.device.orEmpty()
                        val camera = SavedCamera(name, address, code, device)
                        SavedCameras.save(this, SavedCameras.remember(SavedCameras.load(this), camera, previous))
                        view<EditText>(R.id.name_input).setText("")
                        view<EditText>(R.id.code_input).setText("")
                        changedTo = ""
                        watch(address, code)
                    }
                    CameraLink.Check.WRONG -> if (known != null) {
                        changedFrom = known.address
                        changedTo = address
                        view<EditText>(R.id.name_input).setText(known.name)
                        view<EditText>(R.id.address).setText(address)
                        view<EditText>(R.id.code_input).apply {
                            setText("")
                            requestFocus()
                        }
                        error.text = getString(R.string.code_changed, known.name)
                    } else {
                        error.setText(R.string.wrong_code)
                    }
                    CameraLink.Check.BLOCKED -> error.setText(R.string.blocked)
                    CameraLink.Check.UNREACHABLE -> error.setText(R.string.unreachable)
                }
            }
        }
    }

    private fun watch(address: String, code: String) {
        val error = view<TextView>(R.id.connect_error)
        view<ImageView>(R.id.video).setImageDrawable(null)
        picture = null
        watched = SavedCameras.load(this).firstOrNull { it.address == address }
        view<Button>(R.id.mute).setText(R.string.mute)
        since = System.currentTimeMillis()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        show(WATCH)
        watcher = Watcher(
            address,
            code,
            onPicture = { bitmap, from ->
                picture = bitmap
                lens = from
                showPicture()
            },
            onState = { connected ->
                view<TextView>(R.id.link_state).setText(if (connected) R.string.empty else R.string.reconnecting)
            },
            onRefused = {
                show(CLIENT)
                error.text = it
            },
        )
    }

    private fun showPicture() {
        val original = picture ?: return
        val turn = watched?.turn(lens) ?: 0
        val turned = if (turn == 0) {
            original
        } else {
            val matrix = Matrix().apply { postRotate(turn.toFloat()) }
            Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, false)
        }
        view<ImageView>(R.id.video).setImageBitmap(turned)
    }

    private companion object {
        const val HOME = 0
        const val SERVER = 1
        const val CLIENT = 2
        const val WATCH = 3
    }
}
