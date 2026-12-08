package io.github.pedrohmartini.trremote.ui.torrents

import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.rpc.TorrentStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class TorrentFilterTest {
    private val downloading = Torrent(
        id = 1, name = "beta", status = TorrentStatus.DOWNLOADING, metadataPercentComplete = 1.0,
        leftUntilDone = 10, percentDone = 0.5, rateDownload = 100, addedDate = 2,
    )
    private val seeding = Torrent(
        id = 2, name = "Árvore", status = TorrentStatus.SEEDING, metadataPercentComplete = 1.0,
        percentDone = 1.0, peersGettingFromUs = 1, addedDate = 3,
    )
    private val magnet = Torrent(
        id = 3, name = "Casa", status = TorrentStatus.STOPPED, error = 3, addedDate = 1,
    )
    private val all = listOf(downloading, seeding, magnet)

    private fun ids(
        filter: TorrentFilter = TorrentFilter.ALL,
        query: String = "",
        order: SortOrder = SortOrder(),
    ) = visibleTorrents(all, filter, query, order).map { it.id }

    @Test
    fun `filtros seguem as regras do desktop`() {
        fun set(filter: TorrentFilter) = ids(filter).toSet()
        assertEquals(setOf(1), set(TorrentFilter.DOWNLOADING))
        assertEquals(setOf(2), set(TorrentFilter.SEEDING))
        assertEquals(setOf(3), set(TorrentFilter.PAUSED))
        assertEquals(setOf(2), set(TorrentFilter.COMPLETE))
        // Magnet sem metadados conta como incompleto, mesmo sem nada faltando.
        assertEquals(setOf(1, 3), set(TorrentFilter.INCOMPLETE))
        assertEquals(setOf(1, 2), set(TorrentFilter.ACTIVE))
        assertEquals(setOf(3), set(TorrentFilter.ERROR))
        assertEquals(emptySet<Int>(), set(TorrentFilter.CHECKING))
    }

    @Test
    fun `ordena por nome considerando acentos e busca sem diferenciar maiusculas`() {
        assertEquals(listOf(2, 1, 3), ids())
        assertEquals(listOf(3), ids(query = " CAS "))
    }

    @Test
    fun `escolher a mesma ordenacao inverte`() {
        val added = SortOrder().select(SortKey.ADDED)
        assertEquals(listOf(2, 1, 3), ids(order = added))
        assertEquals(listOf(3, 1, 2), ids(order = added.select(SortKey.ADDED)))
    }

    @Test
    fun `progresso depende da situacao`() {
        assertEquals(0.5, downloading.progress, 0.0)
        assertEquals(0.0, magnet.progress, 0.0)
        val checking = seeding.copy(status = TorrentStatus.CHECKING, recheckProgress = 0.2)
        assertEquals(0.2, checking.progress, 0.0)
    }
}
