package io.github.pedrohmartini.trremote.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.pedrohmartini.trremote.R

/**
 * Tela vazia ou de erro: ícone grande num círculo, título opcional, texto e botão opcional.
 * O [modifier] define o espaço ocupado; o conteúdo fica centralizado nele.
 */
@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    isError: Boolean = false,
    button: String? = null,
    onButton: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(if (isError) colors.errorContainer else colors.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = if (isError) colors.onErrorContainer else colors.onSecondaryContainer,
                modifier = Modifier.size(48.dp),
            )
        }
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 24.dp),
            )
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = if (title != null) 8.dp else 24.dp),
        )
        if (button != null) {
            Button(onClick = onButton, modifier = Modifier.padding(top = 24.dp)) { Text(button) }
        }
    }
}

/** Aviso de que a última atualização falhou; os dados na tela podem estar desatualizados. */
@Composable
fun ConnectionBanner(message: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.errorContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_cloud_off),
            contentDescription = null,
            tint = colors.onErrorContainer,
            modifier = Modifier.size(20.dp),
        )
        Text(
            stringResource(R.string.no_connection, message),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onErrorContainer,
        )
    }
}
