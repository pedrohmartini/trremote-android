package io.github.pedrohmartini.trremote.ui.torrents

import androidx.datastore.core.DataStoreFactory
import io.github.pedrohmartini.trremote.data.PasswordCipher
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ProfilesSerializer
import io.github.pedrohmartini.trremote.data.ServerProfile
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TorrentListViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val server = MockWebServer()
    private val broken = AtomicBoolean(false)
    private val refuseActions = AtomicBoolean(false)
    private val actions = CopyOnWriteArrayList<String>()
    private val turtle = AtomicBoolean(false)

    private val repository by lazy {
        val store = DataStoreFactory.create(ProfilesSerializer, scope = scope) {
            folder.root.resolve("profiles.json")
        }
        ProfileRepository(store, object : PasswordCipher {
            override fun encrypt(plain: String) = plain
            override fun decrypt(encrypted: String) = encrypted
        })
    }

    @Before
    fun start() {
        // No teste não existe a thread de tela do Android, usada pelo viewModelScope.
        Dispatchers.setMain(Dispatchers.Unconfined)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (broken.get()) return MockResponse(code = 500)
                val body = request.body!!.utf8()
                if (listOf("session-stats", "session-get", "torrent-get").none { it in body }) {
                    actions += body
                    if (refuseActions.get()) return MockResponse(code = 403)
                    if ("session-set" in body) turtle.set("\"alt-speed-enabled\":true" in body)
                }
                val arguments =
                    if ("session-stats" in body) """{"downloadSpeed":42}"""
                    else if ("session-get" in body)
                        """{"alt-speed-enabled":${turtle.get()},"alt-speed-down":50}"""
                    else """{"torrents":[{"id":7,"name":"x","hashString":"aa"},
                        {"id":8,"name":"y","hashString":"bb","status":4}]}"""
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

    private fun profile(id: String, port: Int = server.port) =
        ServerProfile(id = id, name = id, host = server.hostName, port = port, timeoutSeconds = 2)

    private suspend fun TorrentListViewModel.await(condition: (TorrentListState) -> Boolean) =
        withTimeout(5_000) { state.first(condition) }

    @Test
    fun `atualiza, mantem a lista no erro e se recupera`() = runBlocking {
        repository.save(profile("a"), "")
        val viewModel = TorrentListViewModel(repository, refreshMillis = 50)
        val polling = launch(Dispatchers.IO) { viewModel.poll() }

        val loaded = viewModel.await { it.torrents != null }
        assertEquals(listOf(7, 8), loaded.torrents!!.map { it.id })
        assertEquals(42L, loaded.stats!!.downloadSpeed)

        broken.set(true)
        val failed = viewModel.await { it.error != null }
        assertNotNull(failed.torrents)

        broken.set(false)
        viewModel.await { it.error == null }

        // Cancelada (tela fora de vista), não há mais requisições.
        polling.cancelAndJoin()
        delay(100)
        val count = server.requestCount
        delay(200)
        assertEquals(count, server.requestCount)
    }

    @Test
    fun `trocar de servidor descarta a lista anterior`() = runBlocking {
        repository.save(profile("a"), "")
        repository.save(profile("b", port = 1), "")
        val viewModel = TorrentListViewModel(repository, refreshMillis = 50)
        val polling = launch(Dispatchers.IO) { viewModel.poll() }
        viewModel.await { it.torrents != null }

        repository.setActive("b")

        val other = viewModel.await { it.active?.id == "b" && it.error != null }
        assertEquals(null, other.torrents)
        polling.cancelAndJoin()
    }

    @Test
    fun `acao vai para os selecionados, inclusive fora do filtro`() = runBlocking {
        repository.save(profile("a"), "")
        val viewModel = TorrentListViewModel(repository, refreshMillis = 50)
        val polling = launch(Dispatchers.IO) { viewModel.poll() }
        viewModel.await { it.torrents != null }

        viewModel.toggleSelection("aa")
        viewModel.setFilter(TorrentFilter.DOWNLOADING)
        assertEquals(listOf("aa", "bb"), viewModel.state.value.visible.map { it.hashString })
        viewModel.selectAll()
        viewModel.perform(TorrentAction.REMOVE_WITH_DATA)

        assertEquals(emptySet<String>(), viewModel.state.value.selected)
        withTimeout(5_000) { while (actions.isEmpty()) delay(10) }
        val sent = actions.single()
        assertTrue(sent, "\"torrent-remove\"" in sent)
        assertTrue(sent, "\"delete-local-data\":true" in sent)
        assertTrue(sent, "\"aa\"" in sent && "\"bb\"" in sent)
        assertNull(viewModel.state.value.notice)
        polling.cancelAndJoin()
    }

    @Test
    fun `acao recusada vira aviso e a selecao some com o torrent`() = runBlocking {
        repository.save(profile("a"), "")
        val viewModel = TorrentListViewModel(repository, refreshMillis = 50)
        val polling = launch(Dispatchers.IO) { viewModel.poll() }
        viewModel.await { it.torrents != null }

        // Um hash que o servidor não lista (removido por outro cliente) é descartado.
        viewModel.toggleSelection("sumiu")
        viewModel.await { it.selected.isEmpty() }

        refuseActions.set(true)
        viewModel.toggleSelection("aa")
        viewModel.perform(TorrentAction.STOP)

        val failed = viewModel.await { it.notice != null }
        assertEquals(TorrentAction.STOP, failed.notice!!.action)
        assertNotNull(failed.notice!!.error)
        polling.cancelAndJoin()
    }

    @Test
    fun `modo tartaruga liga, desliga e avisa quando recusado`() = runBlocking {
        repository.save(profile("a"), "")
        val viewModel = TorrentListViewModel(repository, refreshMillis = 50)
        val polling = launch(Dispatchers.IO) { viewModel.poll() }
        assertEquals(false, viewModel.await { it.session != null }.session!!.altSpeedEnabled)

        viewModel.toggleTurtle()
        val on = viewModel.await { it.turtleNotice != null }
        assertNull(on.turtleNotice!!.error)
        assertEquals(true, on.session!!.altSpeedEnabled)
        assertEquals(50L, on.turtleNotice!!.session.altSpeedDown)
        assertTrue("\"alt-speed-enabled\":true" in actions.single())

        viewModel.turtleNoticeShown()
        refuseActions.set(true)
        viewModel.toggleTurtle()
        val refused = viewModel.await { it.turtleNotice != null }
        assertNotNull(refused.turtleNotice!!.error)
        assertEquals(true, refused.session!!.altSpeedEnabled)
        polling.cancelAndJoin()
    }
}
