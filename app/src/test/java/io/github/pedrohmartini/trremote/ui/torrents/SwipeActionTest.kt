package io.github.pedrohmartini.trremote.ui.torrents

import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.rpc.TorrentStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeActionTest {
    @Test
    fun stoppedTorrentStarts() {
        assertEquals(TorrentAction.START, swipeAction(Torrent(status = TorrentStatus.STOPPED)))
    }

    @Test
    fun everyOtherStatusStops() {
        TorrentStatus.entries.filter { it != TorrentStatus.STOPPED }.forEach { status ->
            assertEquals(status.name, TorrentAction.STOP, swipeAction(Torrent(status = status)))
        }
    }
}
