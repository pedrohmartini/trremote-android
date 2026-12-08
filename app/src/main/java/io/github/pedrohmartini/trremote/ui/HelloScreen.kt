package io.github.pedrohmartini.trremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.pedrohmartini.trremote.R
import io.github.pedrohmartini.trremote.ui.theme.TrRemoteTheme

/** Tela provisória da fase 1: serve para conferir o tema e as cores dinâmicas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelloScreen() {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = stringResource(R.string.hello),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            val colors = MaterialTheme.colorScheme
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(colors.primary, colors.secondary, colors.tertiary).forEach { color ->
                    Box(
                        Modifier
                            .size(48.dp)
                            .background(color, CircleShape),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HelloScreenPreview() {
    TrRemoteTheme {
        HelloScreen()
    }
}
