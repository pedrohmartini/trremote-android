package io.github.pedrohmartini.trremote.ui.torrents

import androidx.datastore.core.DataStoreFactory
import io.github.pedrohmartini.trremote.data.PasswordCipher
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ProfilesSerializer
import io.github.pedrohmartini.trremote.data.ServerProfile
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
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (broken.get()) return MockResponse(code = 500)
                val arguments =
                    if ("session-stats" in request.body!!.utf8()) """{"downloadSpeed":42}"""
                    else """{"torrents":[{"id":7,"name":"x"}]}"""
                return MockResponse(body = """{"result":"success","arguments":$arguments}""")
            }
        }
        server.start()
    }

    @After
    fun stop() {
        scope.cancel()
        server.close()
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
        assertEquals(7, loaded.torrents!!.single().id)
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
}
