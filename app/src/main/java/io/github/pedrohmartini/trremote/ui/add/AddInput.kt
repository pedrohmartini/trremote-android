package io.github.pedrohmartini.trremote.ui.add

import java.net.URLDecoder

/** Arquivo .torrent lido do celular. */
class PickedFile(val name: String, val bytes: ByteArray)

private val LINK = Regex("""(magnet:\?|https?://)\S+""", RegexOption.IGNORE_CASE)

/**
 * Acha o link dentro de um texto colado ou compartilhado ("veja isto: magnet:?…").
 * Havendo um magnet, ele tem preferência sobre endereços de páginas.
 */
fun extractLink(text: String): String? {
    val links = LINK.findAll(text).map { it.value }.toList()
    return links.firstOrNull { it.startsWith("magnet:", ignoreCase = true) } ?: links.firstOrNull()
}

/** Nome legível de um link magnet (parâmetro `dn`), se houver. */
fun magnetName(link: String): String? {
    if (!link.startsWith("magnet:?", ignoreCase = true)) return null
    val value = link.substringAfter('?').split('&')
        .firstOrNull { it.startsWith("dn=") }
        ?.removePrefix("dn=")
        ?: return null
    return try {
        URLDecoder.decode(value, "UTF-8").ifBlank { null }
    } catch (e: IllegalArgumentException) { // "%" solto no nome
        value
    }
}

/** Um .torrent é um "dicionário bencode": sempre começa com `d` e termina com `e`. */
fun looksLikeTorrent(bytes: ByteArray): Boolean =
    bytes.size > 2 && bytes.first() == 'd'.code.toByte() && bytes.last() == 'e'.code.toByte()
