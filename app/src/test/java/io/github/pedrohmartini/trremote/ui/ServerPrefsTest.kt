package io.github.pedrohmartini.trremote.ui

import androidx.datastore.core.DataStoreFactory
import io.github.pedrohmartini.trremote.data.PasswordCipher
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ProfilesSerializer
import io.github.pedrohmartini.trremote.data.ServerProfile
import io.github.pedrohmartini.trremote.rpc.Peer
import io.github.pedrohmartini.trremote.ui.details.sortedPeers
import io.github.pedrohmartini.trremote.ui.prefs.ALL_PREF_FIELDS
import io.github.pedrohmartini.trremote.ui.prefs.PrefValues
import io.github.pedrohmartini.trremote.ui.prefs.ServerPrefsState
import io.github.pedrohmartini.trremote.ui.prefs.ServerPrefsViewModel
import io.github.pedrohmartini.trremote.ui.prefs.Task
import io.github.pedrohmartini.trremote.ui.stats.StatsViewModel
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val SETTINGS = """{"speed-limit-down-enabled":false,"speed-limit-down":100,
    "seedRatioLimit":2,"encryption":"preferred","alt-speed-time-begin":540,"version":"4"}"""

private fun field(key: String) = ALL_PREF_FIELDS.single { it.key == key }

class ServerPrefsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val server = MockWebServer()
    private val refuse = AtomicBoolean(false)
    private val sent = CopyOnWriteArrayList<String>()

    @Before
    fun start() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = request.body!!.utf8()
                if ("session-set" in body) {
                    if (refuse.get()) return MockResponse(code = 403)
                    sent += body
                }
                val arguments = when {
                    "port-test" in body -> """{"port-is-open":true}"""
                    "session-stats" in body ->
                        """{"torrentCount":3,"cumulative-stats":{"uploadedBytes":9}}"""
                    else -> SETTINGS
                }
                return MockResponse(body = """{"result":"success","arguments":$arguments}""")
            }
        }
        server.start()
    }

    @After
    fun stop() {
        scope.cancel()
        server.close()
        Dispatchers.resetMain()
    }

    private suspend fun repository(): ProfileRepository {
        val store = DataStoreFactory.create(ProfilesSerializer, scope = scope) {
            folder.root.resolve("profiles.json")
        }
        return ProfileRepository(store, object : PasswordCipher {
            override fun encrypt(plain: String) = plain
            override fun decrypt(encrypted: String) = encrypted
        }).also {
            it.save(
                ServerProfile(id = "a", name = "a", host = server.hostName, port = server.port),
                "",
            )
        }
    }

    private suspend fun ServerPrefsViewModel.await(condition: (ServerPrefsState) -> Boolean) =
        withTimeout(5_000) { state.first(condition) }

    @Test
    fun `so envia o que mudou, validado e no tipo certo`() {
        var values = PrefValues(Json.parseToJsonElement(SETTINGS).jsonObject)
        assertFalse(values.has(field("dht-enabled")))
        assertEquals("2", values.draft(field("seedRatioLimit")))

        // Voltar ao valor original desfaz a alteração.
        values = values.edit(field("speed-limit-down"), "5")
        values = values.edit(field("speed-limit-down"), "100")
        assertFalse(values.dirty)

        // Campo desligado não é validado; ligado, sim.
        values = values.edit(field("speed-limit-down"), "abc")
        assertTrue(values.valid)
        values = values.edit(field("speed-limit-down-enabled"), "true")
        assertFalse(values.valid)

        values = values.edit(field("speed-limit-down"), "250")
            .edit(field("seedRatioLimit"), "1,5")
        assertTrue(values.valid)
        assertEquals(
            """{"speed-limit-down-enabled":true,"speed-limit-down":250,"seedRatioLimit":1.5}""",
            values.changes().toString(),
        )
    }

    @Test
    fun `salva, mantem as alteracoes se recusado e testa a porta`() = runBlocking {
        val viewModel = ServerPrefsViewModel(repository())
        viewModel.await { it.values != null }

        refuse.set(true)
        viewModel.edit(field("speed-limit-down"), "7")
        viewModel.save()
        val failed = viewModel.await { it.notice != null }
        assertNotNull(failed.notice!!.error)
        assertTrue(failed.values!!.dirty)

        refuse.set(false)
        viewModel.noticeShown()
        viewModel.save()
        val saved = viewModel.await { it.notice != null }
        assertNull(saved.notice!!.error)
        assertFalse(saved.values!!.dirty)
        assertTrue(sent.single(), "\"arguments\":{\"speed-limit-down\":7}" in sent.single())

        viewModel.testPort()
        viewModel.await { it.portTest == Task.Done(true) }
        Unit
    }

    @Test
    fun `estatisticas do servidor`() = runBlocking {
        val viewModel = StatsViewModel(repository(), refreshMillis = 50)
        val polling = launch(Dispatchers.IO) { viewModel.poll() }
        val state = withTimeout(5_000) { viewModel.state.first { it.stats != null } }
        assertEquals("4", state.serverVersion)
        assertEquals(3, state.stats!!.torrentCount)
        assertEquals(9L, state.stats!!.cumulative.uploadedBytes)
        polling.cancelAndJoin()
    }

    @Test
    fun `peers ativos primeiro`() {
        val peers = listOf(Peer("c"), Peer("b", rateToPeer = 5), Peer("a"))
        assertEquals(listOf("b", "a", "c"), sortedPeers(peers).map { it.address })
    }
}
