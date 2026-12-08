package io.github.pedrohmartini.trremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.pedrohmartini.trremote.ui.TrRemoteNavHost
import io.github.pedrohmartini.trremote.ui.theme.TrRemoteTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Desenha por trás das barras de status e navegação do sistema.
        enableEdgeToEdge()
        setContent {
            TrRemoteTheme {
                TrRemoteNavHost((application as TrRemoteApp).profiles)
            }
        }
    }
}
