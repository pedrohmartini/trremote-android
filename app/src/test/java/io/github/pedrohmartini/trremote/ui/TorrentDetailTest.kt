package io.github.pedrohmartini.trremote.ui

import androidx.datastore.core.DataStoreFactory
import io.github.pedrohmartini.trremote.data.PasswordCipher
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ProfilesSerializer
import io.github.pedrohmartini.trremote.data.ServerProfile
import io.github.pedrohmartini.trremote.rpc.FileStat
import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.rpc.TorrentFile
import io.github.pedrohmartini.trremote.ui.details.TorrentDetailState
import io.github.pedrohmartini.trremote.ui.details.TorrentDetailViewModel
import io.github.pedrohmartini.trremote.ui.details.fileRows
import io.github.pedrohmartini.trremote.ui.torrents.TorrentAction
import java.time.ZoneOffset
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
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TorrentDetailTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val server = MockWebServer()
    private val gone = AtomicBoolean(false)

    @Before
    fun start() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val torrents = if (gone.get()) "" else """{"hashString":"aa","name":"x"}"""
                return MockResponse(
                    body = """{"result":"success","arguments":{"torrents":[$torrents]}}""",
                )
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

    private suspend fun TorrentDetailViewModel.await(condition: (TorrentDetailState) -> Boolean) =
        withTimeout(5_000) { state.first(condition) }

    @Test
    fun `mostra o torrent, percebe quando some e avisa ao remover`() = runBlocking {
        val store = DataStoreFactory.create(ProfilesSerializer, scope = scope) {
            folder.root.resolve("profiles.json")
        }
        val repository = ProfileRepository(store, object : PasswordCipher {
            override fun encrypt(plain: String) = plain
            override fun decrypt(encrypted: String) = encrypted
        })
        repository.save(
            ServerProfile(id = "a", name = "a", host = server.hostName, port = server.port),
            "",
        )
        val viewModel = TorrentDetailViewModel(repository, "aa", refreshMillis = 50)
        val polling = launch(Dispatchers.IO) { viewModel.poll() }

        assertEquals("x", viewModel.await { it.torrent != null }.torrent!!.name)
        viewModel.perform(TorrentAction.REMOVE)
        viewModel.await { it.removed }

        gone.set(true)
        viewModel.await { it.missing && it.torrent == null }
        polling.cancelAndJoin()
    }

    @Test
    fun `arquivos sem a pasta raiz, em ordem de nome`() {
        val rows = fileRows(
            Torrent(
                name = "Pasta",
                files = listOf(TorrentFile("Pasta/b.txt", 10, 5), TorrentFile("Pasta/A/a.txt", 2, 2)),
                fileStats = listOf(FileStat(wanted = false), FileStat(priority = 1)),
            ),
        )
        assertEquals(listOf("A/a.txt", "b.txt"), rows.map { it.name })
        assertEquals(listOf(true, false), rows.map { it.wanted })
        assertEquals(1, rows.first().priority)
    }

    @Test
    fun `datas e proporcao`() {
        assertEquals("", formatDate(0))
        assertEquals("01/01/1970 00:01", formatDate(60, ZoneOffset.UTC))
        assertEquals("1,50", formatRatio(1.5))
        assertEquals("∞", formatRatio(-2.0))
        assertEquals("—", formatRatio(-1.0))
    }
}
