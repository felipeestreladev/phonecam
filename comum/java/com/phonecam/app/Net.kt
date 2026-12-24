package com.phonecam.app

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import kotlin.concurrent.thread

/** Um servidor encontrado na rede local. */
data class Found(val name: String, val host: String, val port: Int)

object Net {
    const val DISCOVERY_PORT = 8988
    private const val QUESTION = "PHONECAM_DISCOVER_V1"
    private const val ANSWER = "PHONECAM_HERE_V1"

    private fun interfaces(): List<NetworkInterface> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            // Dados móveis e VPN não fazem parte da rede local.
            .filterNot { it.name.startsWith("rmnet") || it.name.startsWith("ccmni") || it.name.startsWith("tun") }
    }.getOrDefault(emptyList())

    /** IPv4 privados do aparelho, Wi-Fi primeiro. */
    fun localAddresses(): List<String> = interfaces()
        .sortedBy { if (it.name.startsWith("wlan")) 0 else 1 }
        .flatMap { it.inetAddresses.toList() }
        .filterIsInstance<Inet4Address>()
        .filter { it.isSiteLocalAddress }
        .mapNotNull { it.hostAddress }
        .distinct()

    /** Responde às buscas dos clientes. Fechar o socket encerra a thread. */
    fun startResponder(name: String, port: Int): DatagramSocket {
        val socket = DatagramSocket(null).apply {
            reuseAddress = true
            bind(InetSocketAddress(DISCOVERY_PORT))
        }
        thread(name = "discovery", isDaemon = true) {
            val buffer = ByteArray(256)
            val reply = "$ANSWER|$port|$name".toByteArray()
            while (!socket.isClosed) {
                runCatching {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    if (String(packet.data, 0, packet.length) == QUESTION) {
                        socket.send(DatagramPacket(reply, reply.size, packet.socketAddress))
                    }
                }
            }
        }
        return socket
    }

    /** Pergunta na rede quem está servindo. Bloqueia por ~[timeoutMs]; chamar fora da UI thread. */
    fun discover(timeoutMs: Int = 1500): List<Found> {
        val found = LinkedHashMap<String, Found>()
        runCatching {
            // Sem `use`: até o Android 4.3 o DatagramSocket não é Closeable.
            val socket = DatagramSocket()
            try {
                socket.broadcast = true
                socket.soTimeout = 300
                val question = QUESTION.toByteArray()
                val targets = interfaces()
                    .flatMap { it.interfaceAddresses }
                    .mapNotNull { it.broadcast }
                    .plus(InetAddress.getByName("255.255.255.255"))
                    .distinct()
                targets.forEach {
                    runCatching { socket.send(DatagramPacket(question, question.size, it, DISCOVERY_PORT)) }
                }
                val deadline = System.currentTimeMillis() + timeoutMs
                val buffer = ByteArray(256)
                while (System.currentTimeMillis() < deadline) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    }
                    val parts = String(packet.data, 0, packet.length).split('|', limit = 3)
                    val host = packet.address.hostAddress ?: continue
                    val port = parts.getOrNull(1)?.toIntOrNull() ?: continue
                    if (parts.size == 3 && parts[0] == ANSWER) found[host] = Found(parts[2], host, port)
                }
            } finally {
                socket.close()
            }
        }
        return found.values.toList()
    }
}
