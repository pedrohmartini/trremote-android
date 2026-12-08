package io.github.pedrohmartini.trremote.ui.add

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.IntentCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.pedrohmartini.trremote.MainActivity
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.TrRemoteApp
import io.github.pedrohmartini.trremote.ui.theme.TrRemoteTheme

/**
 * Tela de adicionar torrent. É uma Activity à parte para outros apps poderem abri-la
 * (links magnet, arquivos .torrent, "Compartilhar") e voltar a eles ao fechar.
 */
class AddTorrentActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // O "intent" é o pedido que abriu a tela, com o link ou o arquivo.
        val stream = if (intent.action == Intent.ACTION_SEND) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.data?.takeIf { it.scheme == "content" }
        }
        val text = when {
            stream != null -> null
            intent.action == Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> intent.dataString
        }

        val repository = (application as TrRemoteApp).profiles
        val resolver = applicationContext.contentResolver
        setContent {
            TrRemoteTheme {
                AddTorrentScreen(
                    viewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                AddTorrentViewModel(
                                    repository,
                                    readFile = resolver::readTorrentFile,
                                    initialText = text,
                                    initialFile = stream?.toString(),
                                )
                            }
                        },
                    ),
                    onClose = ::finish,
                    onAdded = { result, server ->
                        val message =
                            if (result.duplicate) R.string.torrent_duplicate
                            else R.string.torrent_added
                        Toast.makeText(this, getString(message, server), Toast.LENGTH_LONG).show()
                        finish()
                    },
                    onOpenApp = {
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    },
                )
            }
        }
    }
}
