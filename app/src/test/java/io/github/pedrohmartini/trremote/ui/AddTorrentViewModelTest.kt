package io.github.pedrohmartini.trremote.ui

import androidx.datastore.core.DataStoreFactory
import io.github.pedrohmartini.trremote.data.PasswordCipher
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ProfilesSerializer
import io.github.pedrohmartini.trremote.data.ServerProfile
import io.github.pedrohmartini.trremote.ui.add.AddState
import io.github.pedrohmartini.trremote.ui.add.AddTorrentViewModel
import io.github.pedrohmartini.trremote.ui.add.PickedFile
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AddTorrentViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val server = MockWebServer()
    private val adds = CopyOnWriteArrayList<String>()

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
        Dispatchers.setMain(Dispatchers.Unconfined)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = request.body!!.utf8()
                val arguments = if ("session-get" in body) {
                    """{"download-dir":"/dados"}"""
                } else {
                    adds += body
                    """{"torrent-added":{"id":1,"name":"x"}}"""
                }
                return MockResponse(body = """{"result":"success","arguments":$arguments}""")
            }
        }
        server.start()
        runBlocking {
            repository.save(
                ServerProfile(id = "a", name = "a", host = server.hostName, port = server.port),
                "",
            )
        }
    }

    @After
    fun stop() {
        scope.cancel()
        server.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(text: String? = null, file: String? = null) = AddTorrentViewModel(
        repository,
        readFile = { address ->
            when (address) {
                "content://bom" -> PickedFile("a.torrent", "d1:ae".toByteArray())
                "content://outro" -> PickedFile("a.txt", "texto".toByteArray())
                else -> throw IOException()
            }
        },
        initialText = text,
        initialFile = file,
    )

    private suspend fun AddTorrentViewModel.await(condition: (AddState) -> Boolean) =
        withTimeout(5_000) { state.first(condition) }

    @Test
    fun `link compartilhado vai com a pasta padrao e pausado`() = runBlocking {
        val viewModel = viewModel(text = "olha: magnet:?xt=urn:btih:abc")
        viewModel.await { it.folder == "/dados" }
        // Nada é adicionado sem o usuário pedir.
        assertEquals(0, adds.size)

        viewModel.setPaused(true)
        viewModel.add()
        viewModel.await { it.result != null }

        val sent = adds.single()
        assertTrue(sent, "\"filename\":\"magnet:?xt=urn:btih:abc\"" in sent)
        assertTrue(sent, "\"download-dir\":\"/dados\"" in sent)
        assertTrue(sent, "\"paused\":true" in sent)
    }

    @Test
    fun `arquivo vai como metainfo`() = runBlocking {
        val viewModel = viewModel(file = "content://bom")
        viewModel.await { it.file != null && it.server != null }
        viewModel.setFolder("")
        viewModel.add()
        viewModel.await { it.result != null }

        val sent = adds.single()
        assertTrue(sent, "\"metainfo\"" in sent)
        assertTrue(sent, "download-dir" !in sent)
    }

    @Test
    fun `entrada invalida nao chama o servidor`() = runBlocking {
        val viewModel = viewModel(file = "content://outro")
        viewModel.await { it.fileError && it.server != null }
        viewModel.pickFile("content://quebrado")
        viewModel.setLink("nada")
        viewModel.add()

        assertTrue(viewModel.await { it.linkError }.fileError)
        assertEquals(0, adds.size)
    }
}
