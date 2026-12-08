package io.github.pedrohmartini.trremote.rpc

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Dados do servidor vindos do `session-get`. */
@Serializable
data class Session(
    val version: String = "",
    @SerialName("rpc-version") val rpcVersion: Int = 0,
    @SerialName("download-dir") val downloadDir: String = "",
)

/** Velocidades totais do servidor (`session-stats`), em bytes por segundo. */
@Serializable
data class SessionStats(
    val downloadSpeed: Long = 0,
    val uploadSpeed: Long = 0,
)
