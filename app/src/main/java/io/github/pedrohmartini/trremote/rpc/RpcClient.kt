package io.github.pedrohmartini.trremote.rpc

import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.encoding.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

    /** [ids] nulo pede todos os torrents. */
    suspend fun torrentGet(
        ids: List<Int>? = null,
        fields: List<String> = Torrent.LIST_FIELDS,
    ): List<Torrent> {
        if (ids != null && ids.isEmpty()) return emptyList()
        val arguments = buildJsonObject {
            putJsonArray("fields") { fields.forEach { add(it) } }
            if (ids != null) putIds(ids)
        }
        return decode<TorrentList>(call("torrent-get", arguments)).torrents
    }

    suspend fun torrentStart(ids: List<Int>) = action("torrent-start", ids)

    /** Inicia ignorando a fila. */
    suspend fun torrentStartNow(ids: List<Int>) = action("torrent-start-now", ids)

    suspend fun torrentStop(ids: List<Int>) = action("torrent-stop", ids)

    suspend fun torrentVerify(ids: List<Int>) = action("torrent-verify", ids)

    suspend fun torrentReannounce(ids: List<Int>) = action("torrent-reannounce", ids)

    suspend fun torrentRemove(ids: List<Int>, deleteData: Boolean) =
        action("torrent-remove", ids) { put("delete-local-data", deleteData) }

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
        ids: List<Int>,
        extra: JsonObjectBuilder.() -> Unit = {},
    ) {
        // Nunca enviar lista vazia: não há o que fazer, e "sem ids" significa TODOS.
        if (ids.isEmpty()) return
        call(method, buildJsonObject {
            putIds(ids)
            extra()
        })
    }

    private fun JsonObjectBuilder.putIds(ids: List<Int>) {
        putJsonArray("ids") { ids.forEach { add(it) } }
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
    private data class TorrentList(val torrents: List<Torrent> = emptyList())
}
