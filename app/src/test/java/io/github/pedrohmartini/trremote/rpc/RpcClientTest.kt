package io.github.pedrohmartini.trremote.rpc

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers.Companion.headersOf
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** O MockWebServer é um servidor HTTP falso que roda dentro do próprio teste. */
class RpcClientTest {
    private val server = MockWebServer()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun client(
        username: String? = null,
        password: String? = null,
        timeoutSeconds: Long = 5,
    ) = RpcClient(
        RpcConfig(server.url("/transmission/rpc").toString(), username, password, timeoutSeconds),
    )

    /** Respostas gravadas de um Transmission 4.1.4 real (src/test/resources). */
    private fun fixture(name: String) =
        javaClass.getResource("/$name.json")!!.readText()

    private fun enqueue(body: String, code: Int = 200) =
        server.enqueue(MockResponse(code = code, body = body))

    private fun enqueueSuccess() = enqueue("""{"arguments":{},"result":"success"}""")

    private fun enqueueConflict(token: String) = server.enqueue(
        MockResponse(code = 409, headers = headersOf("X-Transmission-Session-Id", token)),
    )

    private fun takeBody(): JsonObject =
        Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject

    private fun JsonObject.arguments() = getValue("arguments").jsonObject

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    private fun JsonObject.ids() = getValue("ids").jsonArray.map { it.jsonPrimitive.content }

    private inline fun <reified T : Throwable> assertFails(crossinline block: suspend () -> Unit): T =
        assertThrows(T::class.java) { runBlocking { block() } }

    // ---- Protocolo ----

    @Test
    fun `repete a chamada com o token recebido no 409 e o guarda`() = runBlocking {
        enqueueConflict("abc")
        enqueue(fixture("session-get"))
        enqueue(fixture("session-get"))
        val client = client()

        client.sessionGet()
        client.sessionGet()

        assertNull(server.takeRequest().headers["X-Transmission-Session-Id"])
        assertEquals("abc", server.takeRequest().headers["X-Transmission-Session-Id"])
        assertEquals("abc", server.takeRequest().headers["X-Transmission-Session-Id"])
    }

    @Test
    fun `desiste se o 409 se repetir`() {
        enqueueConflict("a")
        enqueueConflict("b")

        val error = assertFails<RpcException.HttpStatus> { client().sessionGet() }

        assertEquals(409, error.code)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `envia metodo e tag no corpo`() = runBlocking {
        enqueue(fixture("session-get"))

        client().sessionGet()

        val body = takeBody()
        assertEquals("session-get", body.text("method"))
        assertEquals("1", body.text("tag"))
        assertFalse("arguments" in body)
    }

    @Test
    fun `usa Basic Auth em UTF-8`() = runBlocking {
        enqueue(fixture("session-get"))

        client("usuario", "señha").sessionGet()

        assertEquals("Basic dXN1YXJpbzpzZcOxaGE=", server.takeRequest().headers["Authorization"])
    }

    @Test
    fun `senha nao aparece no texto da configuracao`() {
        assertFalse("segredo" in RpcConfig("http://x/rpc", "u", "segredo").toString())
    }

    // ---- Erros ----

    @Test
    fun `401 vira erro de autenticacao`() {
        enqueue("", code = 401)
        assertFails<RpcException.Unauthorized> { client().sessionGet() }
    }

    @Test
    fun `outro status HTTP e informado`() {
        enqueue("", code = 500)
        assertEquals(500, assertFails<RpcException.HttpStatus> { client().sessionGet() }.code)
    }

    @Test
    fun `result diferente de success vira erro do servidor`() {
        enqueue("""{"arguments":{},"result":"no method name"}""")
        val error = assertFails<RpcException.Server> { client().sessionGet() }
        assertEquals("no method name", error.result)
    }

    @Test
    fun `corpo que nao e JSON vira resposta invalida`() {
        enqueue("<html>roteador</html>")
        assertFails<RpcException.InvalidResponse> { client().sessionGet() }
    }

    @Test
    fun `tempo esgotado vira erro de rede`() {
        server.enqueue(MockResponse.Builder().headersDelay(3, TimeUnit.SECONDS).build())
        assertFails<RpcException.Network> { client(timeoutSeconds = 1).sessionGet() }
    }

    @Test
    fun `servidor desligado vira erro de rede`() {
        val client = client()
        server.close()
        assertFails<RpcException.Network> { client.sessionGet() }
    }

    @Test
    fun `endereco invalido e informado`() {
        assertFails<RpcException.InvalidAddress> {
            RpcClient(RpcConfig("http://nome com espaço/rpc")).sessionGet()
        }
    }

    // ---- Leitura de respostas ----

    @Test
    fun `le a sessao`() = runBlocking {
        enqueue(fixture("session-get"))

        val session = client().sessionGet()

        assertEquals("4.1.4 (a6d907d9ea)", session.version)
        assertEquals(19, session.rpcVersion)
        assertEquals("/downloads", session.downloadDir)
    }

    @Test
    fun `le torrents reais`() = runBlocking {
        enqueue(fixture("torrent-get"))

        val (full, magnet) = client().torrentGet(fields = Torrent.DETAIL_FIELDS)

        assertEquals("Exemplo", full.name)
        assertEquals(TorrentStatus.SEEDING, full.status)
        assertEquals(305_000L, full.totalSize)
        assertEquals(1.0, full.percentDone, 0.0)
        assertFalse(full.hasError)
        assertEquals("Exemplo/video.bin", full.files[1].name)
        assertEquals(300_000L, full.files[1].length)
        assertTrue(full.fileStats[1].wanted)
        assertEquals("127.0.0.1:1", full.trackerStats.single().host)

        // Magnet ainda sem metadados.
        assertEquals(TorrentStatus.STOPPED, magnet.status)
        assertEquals(0.0, magnet.metadataPercentComplete, 0.0)
        assertEquals(-1.0, magnet.uploadRatio, 0.0)
        assertTrue(magnet.files.isEmpty())
    }

    @Test
    fun `status desconhecido vira pausado`() = runBlocking {
        enqueue("""{"arguments":{"torrents":[{"id":1,"status":99}]},"result":"success"}""")
        assertEquals(TorrentStatus.STOPPED, client().torrentGet().single().status)
    }

    @Test
    fun `torrent-get sem ids pede todos`() = runBlocking {
        enqueue(fixture("torrent-get"))

        client().torrentGet()

        val arguments = takeBody().arguments()
        assertFalse("ids" in arguments)
        assertEquals(
            Torrent.LIST_FIELDS,
            arguments.getValue("fields").jsonArray.map { it.jsonPrimitive.content },
        )
    }

    // ---- Ações ----

    @Test
    fun `acoes usam o metodo certo e os hashes`() = runBlocking {
        val client = client()
        val actions: List<Pair<String, suspend (List<String>) -> Unit>> = listOf(
            "torrent-start" to client::torrentStart,
            "torrent-start-now" to client::torrentStartNow,
            "torrent-stop" to client::torrentStop,
            "torrent-verify" to client::torrentVerify,
            "torrent-reannounce" to client::torrentReannounce,
        )
        for ((method, action) in actions) {
            enqueueSuccess()
            action(listOf("aa", "bb"))

            val body = takeBody()
            assertEquals(method, body.text("method"))
            assertEquals(listOf("aa", "bb"), body.arguments().ids())
        }
    }

    @Test
    fun `remover informa se apaga os dados`() = runBlocking {
        val client = client()
        for (delete in listOf(false, true)) {
            enqueueSuccess()
            client.torrentRemove(listOf("aa"), delete)

            val body = takeBody()
            assertEquals("torrent-remove", body.text("method"))
            assertEquals(delete.toString(), body.arguments().text("delete-local-data"))
        }
    }

    @Test
    fun `lista vazia de ids nao chama o servidor`() = runBlocking {
        val client = client()

        client.torrentRemove(emptyList(), deleteData = true)
        client.torrentStop(emptyList())
        assertTrue(client.torrentGet(hashes = emptyList()).isEmpty())

        assertEquals(0, server.requestCount)
    }

    // ---- Adicionar ----

    @Test
    fun `adiciona por link com as opcoes`() = runBlocking {
        enqueue(fixture("torrent-added"))

        val result = client().torrentAdd(
            AddSource.Url("magnet:?xt=urn:btih:abc"),
            downloadDir = "/filmes",
            paused = true,
        )

        assertFalse(result.duplicate)
        assertEquals("Exemplo", result.torrent.name)
        val arguments = takeBody().arguments()
        assertEquals("magnet:?xt=urn:btih:abc", arguments.text("filename"))
        assertEquals("/filmes", arguments.text("download-dir"))
        assertEquals("true", arguments.text("paused"))
        assertFalse("metainfo" in arguments)
    }

    @Test
    fun `adiciona arquivo em base64 e reconhece duplicado`() = runBlocking {
        enqueue(fixture("torrent-duplicate"))
        val bytes = byteArrayOf(0, 1, 2, -1)

        val result = client().torrentAdd(AddSource.Metainfo(bytes))

        assertTrue(result.duplicate)
        assertEquals(1, result.torrent.id)
        val arguments = takeBody().arguments()
        assertArrayEquals(bytes, java.util.Base64.getDecoder().decode(arguments.text("metainfo")))
        assertFalse("download-dir" in arguments)
        assertFalse("filename" in arguments)
    }
}
