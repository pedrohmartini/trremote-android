package io.github.pedrohmartini.trremote.ui.add

import android.content.ContentResolver
import android.provider.OpenableColumns
import androidx.core.net.toUri
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Um .torrent costuma ter poucos KB; o limite evita carregar um arquivo errado enorme. */
private const val MAX_BYTES = 10 * 1024 * 1024

/**
 * Lê um arquivo entregue por outro app ou pelo seletor do sistema. O Android não dá o caminho
 * do arquivo, e sim um endereço `content://` com permissão temporária de leitura.
 */
fun ContentResolver.readTorrentFile(address: String): PickedFile {
    val uri = address.toUri()
    // Só `content://`: um `file://` poderia apontar para os arquivos internos do próprio app.
    if (uri.scheme != ContentResolver.SCHEME_CONTENT) throw IOException("endereço não aceito")

    val name = query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    } ?: uri.lastPathSegment.orEmpty()

    val output = ByteArrayOutputStream()
    val input = openInputStream(uri) ?: throw IOException("arquivo indisponível")
    input.use {
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val count = it.read(buffer)
            if (count < 0) break
            output.write(buffer, 0, count)
            if (output.size() > MAX_BYTES) throw IOException("arquivo grande demais")
        }
    }
    return PickedFile(name, output.toByteArray())
}
