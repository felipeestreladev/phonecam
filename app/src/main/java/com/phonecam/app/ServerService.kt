package com.phonecam.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.net.DatagramSocket

data class ServerState(
    val running: Boolean = false,
    val code: String = "",
    val urls: List<String> = emptyList(),
    val cameras: List<CameraInfo> = emptyList(),
    val camera: CameraInfo? = null,
    val viewers: Int = 0,
    val error: String? = null,
)

/** Mantém o servidor no ar mesmo com a tela apagada. */
class ServerService : Service() {

    private var streamer: Streamer? = null
    private var web: WebServer? = null
    private var discovery: DatagramSocket? = null
    private var guard: AccessGuard? = null
    private var compat: Compat? = null
    private val releases = mutableListOf<() -> Unit>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when {
            // O sistema matou o app e recriou o serviço: daqui não dá para abrir a câmera.
            intent == null -> {
                Reconnect.bringBack(this)
                stopSelf()
                return START_NOT_STICKY
            }
            intent.action == ACTION_STOP -> {
                Reconnect.setWanted(this, false)
                stopSelf()
                return START_NOT_STICKY
            }
            streamer == null -> startServer()
        }
        // Quem decide se volta é o Reconnect; a opção pode ser ligada com a vigia já no ar.
        return START_STICKY
    }

    private fun startServer() {
        try {
            goForeground()
            acquireLocks()
            val code = savedCode(this)
            val access = AccessGuard(code).also { guard = it }
            val old = Compat(access, FrameHub(), AudioHub()) {
                assets.open("web/antigo.html").use { it.readBytes() }
            }.also { compat = it }
            val stream = Streamer(
                applicationContext,
                old,
                onViewerCount = { count -> state.update { it.copy(viewers = count) } },
                onCameraChanged = { camera -> state.update { it.copy(camera = camera, error = null) } },
                onError = { message -> state.update { it.copy(error = message) } },
                onCameraBack = { state.update { it.copy(error = null) } },
            ).also { streamer = it }
            stream.start()
            val server = WebServer.start(assets, access, stream, old).also { web = it }
            discovery = runCatching { Net.startResponder(Build.MODEL, server.listeningPort) }
                .onFailure { Log.w(TAG, "Busca automática indisponível", it) }
                .getOrNull()
            state.value = ServerState(
                running = true,
                code = code,
                urls = urls(server.listeningPort),
                cameras = stream.cameras,
                camera = stream.current,
            )
            Reconnect.setWanted(this, true)
        } catch (e: Exception) {
            Log.e(TAG, "Não foi possível iniciar", e)
            state.value = ServerState(error = e.message ?: "Não foi possível iniciar o servidor")
            stopSelf()
        }
    }

    private fun urls(port: Int) = Net.localAddresses().map { "http://$it:$port" }

    fun refreshAddresses() {
        val port = web?.listeningPort ?: return
        state.update { it.copy(urls = urls(port)) }
    }

    fun preview() = streamer

    fun selectCamera(camera: CameraInfo) {
        streamer?.selectCamera(camera)
    }

    /** Gira 90° o que a câmera transmite. */
    fun rotate() {
        streamer?.rotate()
    }

    /** Troca o código e derruba quem estava conectado com o antigo. */
    fun renewCode() {
        val code = AccessGuard.newCode()
        prefs(this).edit().putString(KEY_CODE, code).apply()
        guard?.code = code
        streamer?.disconnectAll()
        compat?.revoke()
        state.update { it.copy(code = code) }
    }

    private fun goForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Servidor", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, ServerService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setColor(getColor(R.color.blue_600))
            .setContentTitle("PhoneCam está vigiando")
            .setContentText("Câmera e microfone disponíveis na rede local")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Parar", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                1,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(1, notification)
        }
    }

    @Suppress("DEPRECATION", "WakelockTimeout")
    private fun acquireLocks() {
        val power = getSystemService(PowerManager::class.java)
        val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "phonecam:server").let {
            it.acquire()
            releases += it::release
        }
        wifi.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "phonecam:wifi").let {
            it.acquire()
            releases += it::release
        }
        wifi.createMulticastLock("phonecam:discovery").let {
            it.acquire()
            releases += it::release
        }
    }

    override fun onDestroy() {
        discovery?.close()
        streamer?.disconnectAll()
        compat?.revoke()
        web?.stop()
        streamer?.stop()
        releases.forEach { runCatching(it) }
        releases.clear()
        instance = null
        streamer = null
        state.update { ServerState(error = it.error) }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ServerService"
        private const val CHANNEL = "server"
        private const val KEY_CODE = "code"
        const val ACTION_STOP = "com.phonecam.app.STOP"

        val state = MutableStateFlow(ServerState())

        /** O serviço vive no mesmo processo da tela. */
        var instance: ServerService? = null
            private set

        val serving: Boolean
            get() = instance?.streamer != null

        private fun prefs(context: Context) = context.getSharedPreferences("server", Context.MODE_PRIVATE)

        private fun savedCode(context: Context): String =
            prefs(context).getString(KEY_CODE, null) ?: AccessGuard.newCode().also {
                prefs(context).edit().putString(KEY_CODE, it).apply()
            }

        fun start(context: Context) {
            context.startForegroundService(Intent(context, ServerService::class.java))
        }

        /** Desligar a pedido do usuário: não religa. */
        fun stop(context: Context) {
            Reconnect.setWanted(context, false)
            context.stopService(Intent(context, ServerService::class.java))
        }
    }
}
