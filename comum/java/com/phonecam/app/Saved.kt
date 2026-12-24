package com.phonecam.app

import android.content.Context
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

/**
 * Uma câmera que já foi acessada. [device] é o nome que o aparelho anuncia na rede e [turns] o giro
 * escolhido para assistir cada lente, como "Traseira=90;Frontal=270".
 */
data class SavedCamera(
    val name: String,
    val address: String,
    val code: String,
    val device: String = "",
    val turns: String = "",
) {
    /** Graus do giro salvo para a lente, ou null se nunca foi escolhido. */
    fun turn(lens: String): Int? = turnMap()[lens]

    fun withTurn(lens: String, degrees: Int): SavedCamera {
        val all = turnMap() + (lens.replace(';', ' ').replace('=', ' ') to degrees)
        return copy(turns = all.entries.joinToString(";") { "${it.key}=${it.value}" })
    }

    private fun turnMap(): Map<String, Int> = turns.split(';').mapNotNull {
        val degrees = it.substringAfter('=', "").toIntOrNull() ?: return@mapNotNull null
        it.substringBefore('=') to degrees
    }.toMap()
}

/** A lista de câmeras salvas neste aparelho. */
object SavedCameras {
    /** Cabe numa linha da lista. */
    const val NAME_MAX = 24

    private fun fit(name: String) = name.trim().take(NAME_MAX).trim()

    private val breaks = Regex("[\t\r\n]")

    fun load(context: Context): List<SavedCamera> =
        decode(context.getSharedPreferences("cameras", Context.MODE_PRIVATE).getString("list", "").orEmpty())

    fun save(context: Context, list: List<SavedCamera>) =
        context.getSharedPreferences("cameras", Context.MODE_PRIVATE).edit().putString("list", encode(list)).apply()

    fun encode(list: List<SavedCamera>): String = list.joinToString("\n") { camera ->
        listOf(camera.name, camera.address, camera.code, camera.device, camera.turns)
            .joinToString("\t") { it.replace(breaks, " ") }
    }

    fun decode(text: String): List<SavedCamera> = text.split('\n').mapNotNull {
        val field = it.split('\t')
        // Listas salvas antes do giro têm um campo a menos.
        if (field.size < 4 || field[1].isEmpty()) return@mapNotNull null
        SavedCamera(field[0], field[1], field[2], field[3], field.getOrElse(4) { "" })
    }

    /**
     * Guarda uma câmera que aceitou o código. Se ela já estava na lista, atualiza e mantém o nome.
     * [previous] é o endereço que ela tinha, quando o roteador mudou.
     */
    fun remember(list: List<SavedCamera>, camera: SavedCamera, previous: String = camera.address): List<SavedCamera> {
        val old = list.firstOrNull { it.address == previous }
            ?: list.firstOrNull { it.address == camera.address }
            ?: list.firstOrNull { camera.device.isNotEmpty() && it.device == camera.device && it.code == camera.code }
        if (old == null) {
            val base = fit(camera.name).ifEmpty { fit(camera.device) }.ifEmpty { "Câmera" }
            val name = generateSequence(1) { it + 1 }
                // O número do repetido também tem que caber no limite.
                .map { if (it == 1) base else "${base.take(NAME_MAX - 3).trim()} $it" }
                .first { candidate -> list.none { it.name == candidate } }
            return list + camera.copy(name = name)
        }
        // Nome em branco mantém o que ela já tinha.
        val updated = old.copy(
            name = fit(camera.name).ifEmpty { old.name },
            address = camera.address,
            code = camera.code,
            device = camera.device.ifBlank { old.device },
        )
        return list.mapNotNull {
            when {
                it === old -> updated
                it.address == camera.address -> null
                else -> it
            }
        }
    }

    fun rename(list: List<SavedCamera>, address: String, name: String): List<SavedCamera> =
        list.map { if (it.address == address && name.isNotBlank()) it.copy(name = fit(name)) else it }

    fun turn(list: List<SavedCamera>, address: String, lens: String): Int? =
        list.firstOrNull { it.address == address }?.turn(lens)

    fun setTurn(list: List<SavedCamera>, address: String, lens: String, degrees: Int): List<SavedCamera> =
        list.map { if (it.address == address) it.withTurn(lens, degrees) else it }

    fun remove(list: List<SavedCamera>, address: String): List<SavedCamera> = list.filterNot { it.address == address }

    /**
     * Onde a câmera está agora: no endereço salvo ou, se o roteador mudou o número, no único que
     * anuncia o mesmo aparelho. Null se não deu para achar. Bloqueia; chamar fora da UI thread.
     */
    fun locate(
        camera: SavedCamera,
        all: List<SavedCamera>,
        found: () -> List<Found>,
        reachable: (String) -> Boolean = CameraLink::reachable,
    ): String? {
        if (reachable(camera.address)) return camera.address
        if (camera.device.isEmpty()) return null
        val taken = all.map { it.address }
        val moved = found().filter { it.name == camera.device && "${it.host}:${it.port}" !in taken }.singleOrNull()
        return moved?.let { "${it.host}:${it.port}" }
    }
}

/** Conversa rápida com uma câmera antes de abrir a imagem. Tudo aqui bloqueia. */
object CameraLink {
    enum class Check { OK, WRONG, BLOCKED, UNREACHABLE }

    private const val DEFAULT_PORT = 5159

    /** Aceita o que se digita: com "http://", barra no fim ou sem a porta. */
    fun normalize(address: String): String {
        val host = address.trim().removePrefix("http://").substringBefore('/')
        return if (host.isEmpty() || ':' in host) host else "$host:$DEFAULT_PORT"
    }

    fun reachable(address: String): Boolean {
        val port = address.substringAfter(':', "").toIntOrNull() ?: return false
        // Sem `use`: até o Android 4.3 o Socket não é Closeable.
        val socket = Socket()
        return try {
            socket.connect(InetSocketAddress(address.substringBefore(':'), port), 1_500)
            true
        } catch (_: IOException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        } finally {
            runCatching { socket.close() }
        }
    }

    fun check(address: String, code: String): Check = runCatching {
        val connection = URL("http://$address/entrar?c=$code").openConnection() as HttpURLConnection
        connection.connectTimeout = 4_000
        connection.readTimeout = 6_000
        val answer = connection.inputStream.use { JSONObject(String(it.readBytes(), Charsets.UTF_8)) }
        when {
            answer.optString("k").isNotEmpty() -> Check.OK
            answer.optString("erro").startsWith("Código") -> Check.WRONG
            answer.has("erro") -> Check.BLOCKED
            else -> Check.UNREACHABLE
        }
    }.getOrDefault(Check.UNREACHABLE)
}
