package io.github.pedrohmartini.trremote.rpc

import kotlinx.serialization.Serializable

/** De onde vem o torrent a adicionar. */
sealed interface AddSource {
    /** Link magnet ou URL de um arquivo .torrent (quem baixa é o servidor). */
    data class Url(val url: String) : AddSource

    /** Conteúdo de um arquivo .torrent que está no celular. */
    class Metainfo(val bytes: ByteArray) : AddSource
}

@Serializable
data class AddedTorrent(
    val id: Int = 0,
    val name: String = "",
    val hashString: String = "",
)

/** [duplicate] indica que o servidor já tinha esse torrent e nada foi adicionado. */
data class AddResult(val torrent: AddedTorrent, val duplicate: Boolean)
