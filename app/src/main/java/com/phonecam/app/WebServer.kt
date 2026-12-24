package com.phonecam.app

import android.content.res.AssetManager
import android.util.Log
import fi.iki.elonen.NanoWSD
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/** Entrega a página do cliente e faz a sinalização do WebRTC em /ws. */
class WebServer(
    port: Int,
    private val assets: AssetManager,
    private val guard: AccessGuard,
    private val listener: Listener,
    private val compat: Compat,
) : NanoWSD(port) {

    interface Listener {
        fun onViewerJoined(viewer: Viewer)
        fun onViewerMessage(viewer: Viewer, message: JSONObject)
        fun onViewerLeft(viewer: Viewer)
    }

    private val ids = AtomicInteger()

    override fun serveHttp(session: IHTTPSession): Response {
        compat.handle(session)?.let { return it }
        if (session.method != Method.GET || (session.uri != "/" && session.uri != "/index.html")) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "404")
        }
        val page = assets.open("web/index.html").use { it.readBytes() }
        return newFixedLengthResponse(
            Response.Status.OK,
            "text/html; charset=utf-8",
            page.inputStream(),
            page.size.toLong(),
        ).apply { addHeader("Cache-Control", "no-store") }
    }

    override fun openWebSocket(handshake: IHTTPSession): WebSocket = Viewer(handshake)

    inner class Viewer(handshake: IHTTPSession) : WebSocket(handshake) {
        val id = ids.incrementAndGet()
        private val ip = handshake.remoteIpAddress ?: "?"

        @Volatile
        var authorized = false
            private set

        fun send(message: JSONObject) {
            try {
                send(message.toString())
            } catch (e: IOException) {
                Log.w(TAG, "Falha ao enviar para o cliente $id", e)
            }
        }

        fun kick(reason: String) {
            runCatching { close(WebSocketFrame.CloseCode.NormalClosure, reason, false) }
        }

        override fun onOpen() = Unit

        override fun onMessage(frame: WebSocketFrame) {
            val message = runCatching { JSONObject(frame.textPayload) }.getOrNull() ?: return
            when {
                message.optString("type") == "ping" -> send(JSONObject().put("type", "pong"))
                authorized -> listener.onViewerMessage(this, message)
                message.optString("type") == "auth" -> authenticate(message.optString("code"))
            }
        }

        private fun authenticate(code: String) {
            when (guard.check(ip, code)) {
                AccessGuard.Result.OK -> {
                    authorized = true
                    listener.onViewerJoined(this)
                }
                AccessGuard.Result.WRONG -> refuse("Código errado.")
                AccessGuard.Result.BLOCKED -> refuse("Muitas tentativas. Espere 1 minuto.")
            }
        }

        private fun refuse(reason: String) {
            send(JSONObject().put("type", "denied").put("reason", reason))
            kick("denied")
        }

        override fun onClose(code: WebSocketFrame.CloseCode?, reason: String?, initiatedByRemote: Boolean) {
            if (authorized) listener.onViewerLeft(this)
        }

        override fun onPong(pong: WebSocketFrame?) = Unit

        override fun onException(exception: IOException) {
            // Conexões derrubadas sem close não chamam onClose.
            if (authorized) listener.onViewerLeft(this)
        }
    }

    companion object {
        private const val TAG = "WebServer"

        const val DEFAULT_PORT = 5159

        /** O cliente manda ping a cada 4 s; sem nada por esse tempo a conexão cai. */
        private const val READ_TIMEOUT_MS = 15_000

        /** Tenta as portas 5159..5168 e devolve o servidor já no ar. */
        fun start(assets: AssetManager, guard: AccessGuard, listener: Listener, compat: Compat): WebServer {
            var last: IOException? = null
            for (port in DEFAULT_PORT until DEFAULT_PORT + 10) {
                val server = WebServer(port, assets, guard, listener, compat)
                try {
                    server.start(READ_TIMEOUT_MS, false)
                    return server
                } catch (e: IOException) {
                    last = e
                }
            }
            throw last ?: IOException("Sem porta livre")
        }
    }
}
