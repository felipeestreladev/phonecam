package com.phonecam.lite

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import com.phonecam.app.AccessGuard
import com.phonecam.app.AudioHub
import com.phonecam.app.Compat
import com.phonecam.app.FrameHub
import com.phonecam.app.Mic
import com.phonecam.app.Net
import fi.iki.elonen.NanoHTTPD
import java.io.IOException
import java.net.DatagramSocket

/** A vigia: câmera, microfone e servidor, mesmo com a tela apagada. */
class LiteService : Service() {

    private class Web(port: Int, private val compat: Compat, private val page: () -> ByteArray) : NanoHTTPD(port) {
        override fun serve(session: IHTTPSession): Response {
            // A mesma página do PhoneCam; navegador antigo é mandado por ela para /antigo.
            if (session.uri == "/" || session.uri == "/index.html") {
                val body = page()
                return newFixedLengthResponse(
                    Response.Status.OK, "text/html; charset=utf-8", body.inputStream(), body.size.toLong(),
                ).apply { addHeader("Cache-Control", "no-store") }
            }
            return compat.handle(session)
                ?: newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "404")
        }
    }

    val frames = FrameHub()
    private val audio = AudioHub()

    /** Alguém está ouvindo agora. */
    val listening: Boolean
        get() = audio.listening
    private val mic = Mic { data, rate -> audio.publish(data, rate) }
    private val ticker = Handler(Looper.getMainLooper())
    private val releases = mutableListOf<() -> Unit>()
    private var compat: Compat? = null
    private var web: Web? = null
    private var discovery: DatagramSocket? = null
    private var guard: AccessGuard? = null
    var camera: Cam? = null
        private set

    var port = 0
        private set
    var code = ""
        private set

    @Volatile
    var error: String? = null
        private set

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // intent nulo: o sistema recriou o serviço depois de matar o app.
        if (intent == null && !(Prefs.restart(this) && Prefs.wanted(this))) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (instance == null) startServer()
        return START_STICKY
    }

    private fun startServer() {
        foreground()
        acquireLocks()
        code = Prefs.code(this)
        val access = AccessGuard(code).also { guard = it }
        val old = Compat(access, frames, audio) { assets.open("web/antigo.html").use { it.readBytes() } }
        old.camera = { camera?.label }
        compat = old
        web = listen(old)
        if (web == null) {
            error = "Sem porta livre"
            stopSelf()
            return
        }
        discovery = runCatching { Net.startResponder(Build.MODEL, port) }.getOrNull()
        camera = Cam(frames) { error = it }.also {
            it.turn = Prefs.turn(this)
            it.start(Prefs.camera(this).coerceIn(0, maxOf(0, it.count - 1)))
        }
        instance = this
        Prefs.setWanted(this, true)
        watchListeners()
    }

    /** O microfone só grava enquanto alguém ouve. */
    private fun watchListeners() {
        if (audio.listening) mic.start() else mic.stop()
        ticker.postDelayed(::watchListeners, 500)
    }

    private fun listen(compat: Compat): Web? {
        for (candidate in 5159..5168) {
            val server = Web(candidate, compat, ::page)
            try {
                server.start(15_000, false)
                port = candidate
                return server
            } catch (e: IOException) {
                Log.w("LiteService", "Porta $candidate ocupada", e)
            }
        }
        return null
    }

    /** A página avisa a si mesma que aqui não há WebRTC. */
    private fun page(): ByteArray = assets.open("web/index.html").use { String(it.readBytes(), Charsets.UTF_8) }
        .replaceFirst("<html ", "<html data-transport=\"simples\" ")
        .toByteArray(Charsets.UTF_8)

    fun nextCamera() {
        val cam = camera ?: return
        cam.next()
        Prefs.setCamera(this, (cam.id + 1) % maxOf(1, cam.count))
    }

    fun rotate() {
        val cam = camera ?: return
        cam.turn = (cam.turn + 90) % 360
        Prefs.setTurn(this, cam.turn)
    }

    fun renewCode() {
        code = AccessGuard.newCode()
        Prefs.setCode(this, code)
        guard?.code = code
        compat?.revoke()
    }

    @Suppress("DEPRECATION")
    private fun foreground() {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), 0)
        val builder = Notification.Builder(this)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("PhoneCam está vigiando")
            .setContentText("Câmera e microfone disponíveis na rede local")
            .setContentIntent(open)
            .setOngoing(true)
        startForeground(1, builder.build())
    }

    @Suppress("DEPRECATION", "WakelockTimeout")
    private fun acquireLocks() {
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "phonecam:server").let {
            it.acquire()
            releases += { it.release() }
        }
        wifi.createWifiLock(WifiManager.WIFI_MODE_FULL, "phonecam:wifi").let {
            it.acquire()
            releases += { it.release() }
        }
        wifi.createMulticastLock("phonecam:discovery").let {
            it.acquire()
            releases += { it.release() }
        }
    }

    override fun onDestroy() {
        instance = null
        ticker.removeCallbacksAndMessages(null)
        discovery?.close()
        compat?.revoke()
        web?.stop()
        mic.stop()
        camera?.stop()
        releases.forEach { runCatching(it) }
        releases.clear()
        super.onDestroy()
    }

    companion object {
        /** O serviço vive no mesmo processo da tela. */
        var instance: LiteService? = null
            private set

        fun start(context: Context) {
            context.startService(Intent(context, LiteService::class.java))
        }

        /** Desligar a pedido do usuário: não religa. */
        fun stop(context: Context) {
            Prefs.setWanted(context, false)
            context.stopService(Intent(context, LiteService::class.java))
        }
    }
}

/** Religa depois de reiniciar o aparelho ou atualizar o app. */
class BootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Prefs.restart(context) && Prefs.wanted(context)) LiteService.start(context)
    }
}
