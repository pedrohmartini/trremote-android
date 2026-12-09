package io.github.pedrohmartini.trremote.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.rpc.Peer
import io.github.pedrohmartini.trremote.rpc.Torrent
import io.github.pedrohmartini.trremote.ui.formatPercent
import io.github.pedrohmartini.trremote.ui.formatSpeed

/** Quem está trocando mais dados primeiro; os parados ficam em ordem de endereço. */
fun sortedPeers(peers: List<Peer>): List<Peer> = peers.sortedWith(
    compareByDescending<Peer> { it.rateToClient + it.rateToPeer }
        .thenBy { it.address }
        .thenBy { it.port },
)

@Composable
fun PeersTab(torrent: Torrent) {
    if (torrent.peers.isEmpty()) {
        Empty(R.string.no_peers)
        return
    }
    val peers = remember(torrent.peers) { sortedPeers(torrent.peers) }
    LazyColumn(Modifier.fillMaxSize()) {
        items(peers) { peer ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SelectionContainer { Text(peer.address) }
                if (peer.clientName.isNotEmpty()) Detail(peer.clientName)
                Detail(
                    "↓ ${formatSpeed(peer.rateToClient)}   ↑ ${formatSpeed(peer.rateToPeer)}" +
                        "   ·   ${formatPercent(peer.progress)}",
                )
                val notes = listOfNotNull(
                    peer.flagStr.takeIf { it.isNotEmpty() }
                        ?.let { stringResource(R.string.peer_flags, it) },
                    stringResource(R.string.peer_encrypted).takeIf { peer.isEncrypted },
                )
                if (notes.isNotEmpty()) Detail(notes.joinToString("   ·   "))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
