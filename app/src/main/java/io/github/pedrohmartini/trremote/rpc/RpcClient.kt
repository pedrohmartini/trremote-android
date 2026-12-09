package io.github.pedrohmartini.trremote.rpc

import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.encoding.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.coroutines.executeAsync

private const val SESSION_HEADER = "X-Transmission-Session-Id"

/**
 * Cliente do protocolo RPC "legado" do Transmission (RPC 2.x a 4.x).
 *
 * Todas as funções são `suspend` (rodam sem travar a tela) e lançam [RpcException].
 */
class RpcClient(
    private val config: RpcConfig,
    baseHttpClient: OkHttpClient = OkHttpClient(),
) {
    private val http = baseHttpClient.newBuilder()
        .callTimeout(config.timeoutSeconds, TimeUnit.SECONDS)
        .connectTimeout(config.timeoutSeconds, TimeUnit.SECONDS)
        .readTimeout(config.timeoutSeconds, TimeUnit.SECONDS)
        .writeTimeout(config.timeoutSeconds, TimeUnit.SECONDS)
        // Um redirecionamento transformaria o POST em GET; melhor reportar o erro.
        .followRedirects(false)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val nextTag = AtomicInteger(1)

    /** Token anti-CSRF que o servidor entrega junto de um HTTP 409. */
    @Volatile
    private var sessionId: String? = null

    suspend fun sessionGet(): Session = decode(call("session-get"))

    suspend fun sessionStats(): SessionStats = decode(call("session-stats"))

    /** Todas as configurações do servidor, como vieram (para a tela de preferências). */
    suspend fun sessionSettings(): JsonObject = call("session-get")

    /** Muda só as configurações presentes em [changes]. */
    suspend fun sessionSet(changes: JsonObject) {
        if (changes.isNotEmpty()) call("session-set", changes)
    }

    /** Liga ou desliga o "modo tartaruga" (limites alternativos de velocidade). */
    suspend fun setAltSpeed(enabled: Boolean) =
        sessionSet(buildJsonObject { put("alt-speed-enabled", enabled) })

    /** O servidor consulta um serviço externo para saber se a porta de peers está aberta. */
    suspend fun portTest(): Boolean =
        decode<PortTest>(call("port-test")).isOpen

    /** Baixa de novo a lista de bloqueio e devolve quantas regras ela tem. */
    suspend fun blocklistUpdate(): Long =
        decode<BlocklistUpdate>(call("blocklist-update")).size

    /** [hashes] nulo pede todos os torrents. */
    suspend fun torrentGet(
        hashes: List<String>? = null,
        fields: List<String> = Torrent.LIST_FIELDS,
    ): List<Torrent> {
        if (hashes != null && hashes.isEmpty()) return emptyList()
        val arguments = buildJsonObject {
            putJsonArray("fields") { fields.forEach { add(it) } }
            if (hashes != null) putJsonArray("ids") { hashes.forEach { add(it) } }
        }
        return decode<TorrentList>(call("torrent-get", arguments)).torrents
    }

    // As ações identificam os torrents pelo hash: o id numérico muda quando o servidor reinicia.
    suspend fun torrentStart(hashes: List<String>) = action("torrent-start", hashes)

    /** Inicia ignorando a fila. */
    suspend fun torrentStartNow(hashes: List<String>) = action("torrent-start-now", hashes)

    suspend fun torrentStop(hashes: List<String>) = action("torrent-stop", hashes)

    suspend fun torrentVerify(hashes: List<String>) = action("torrent-verify", hashes)

    suspend fun torrentReannounce(hashes: List<String>) = action("torrent-reannounce", hashes)

    suspend fun torrentRemove(hashes: List<String>, deleteData: Boolean) =
        action("torrent-remove", hashes) { put("delete-local-data", deleteData) }

    /** [downloadDir] nulo usa a pasta padrão do servidor. */
    suspend fun torrentAdd(
        source: AddSource,
        downloadDir: String? = null,
        paused: Boolean = false,
    ): AddResult {
        val arguments = buildJsonObject {
            when (source) {
                is AddSource.Url -> put("filename", source.url)
                is AddSource.Metainfo -> put("metainfo", Base64.encode(source.bytes))
            }
            if (downloadDir != null) put("download-dir", downloadDir)
            put("paused", paused)
        }
        val response = call("torrent-add", arguments)
        val duplicate = "torrent-duplicate" in response
        val torrent = response[if (duplicate) "torrent-duplicate" else "torrent-added"]
            ?: throw RpcException.InvalidResponse(IllegalStateException("torrent ausente"))
        return AddResult(decode(torrent), duplicate)
    }

    private suspend fun action(
        method: String,
        hashes: List<String>,
        extra: JsonObjectBuilder.() -> Unit = {},
    ) {
        // Nunca enviar lista vazia: não há o que fazer, e "sem ids" significa TODOS.
        if (hashes.isEmpty()) return
        call(method, buildJsonObject {
            // O protocolo aceita hashes no mesmo campo dos ids.
            putJsonArray("ids") { hashes.forEach { add(it) } }
            extra()
        })
    }

    /** Faz a chamada e devolve o objeto `arguments` da resposta. */
    private suspend fun call(method: String, arguments: JsonObject? = null): JsonObject {
        val body = buildJsonObject {
            put("method", method)
            if (arguments != null) put("arguments", arguments)
            put("tag", nextTag.getAndIncrement())
        }.toString()

        return withContext(Dispatchers.IO) {
            val text = post(body)
            val response = try {
                json.decodeFromString<Response>(text)
            } catch (e: IllegalArgumentException) { // inclui SerializationException
                throw RpcException.InvalidResponse(e)
            }
            if (response.result != "success") throw RpcException.Server(response.result)
            response.arguments
        }
    }

    /** Envia o corpo, repetindo uma vez quando o servidor pede um novo token (409). */
    private suspend fun post(body: String): String {
        val url = try {
            config.url.toHttpUrl()
        } catch (e: IllegalArgumentException) {
            throw RpcException.InvalidAddress(config.url, e)
        }
        repeat(2) {
            val request = Request.Builder()
                .url(url)
                .post(body.toRequestBody("application/json".toMediaType()))
                .apply {
                    config.username?.let { user ->
                        val password = config.password.orEmpty()
                        header("Authorization", Credentials.basic(user, password, Charsets.UTF_8))
                    }
                    sessionId?.let { header(SESSION_HEADER, it) }
                }
                .build()
            try {
                http.newCall(request).executeAsync().use { response ->
                    when {
                        response.code == 409 -> sessionId = response.header(SESSION_HEADER)
                        response.code == 401 -> throw RpcException.Unauthorized()
                        !response.isSuccessful -> throw RpcException.HttpStatus(response.code)
                        else -> return response.body.string()
                    }
                }
            } catch (e: IOException) {
                throw RpcException.Network(e)
            }
        }
        throw RpcException.HttpStatus(409)
    }

    private inline fun <reified T> decode(element: JsonElement): T =
        try {
            json.decodeFromJsonElement<T>(element)
        } catch (e: IllegalArgumentException) {
            throw RpcException.InvalidResponse(e)
        }

    @Serializable
    private data class Response(
        val result: String,
        val arguments: JsonObject = JsonObject(emptyMap()),
    )

    @Serializable
    private data class PortTest(@SerialName("port-is-open") val isOpen: Boolean = false)

    @Serializable
    private data class BlocklistUpdate(@SerialName("blocklist-size") val size: Long = 0)

    @Serializable
    private data class TorrentList(val torrents: List<Torrent> = emptyList())
}
