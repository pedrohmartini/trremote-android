package io.github.pedrohmartini.trremote.rpc

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Dados do servidor vindos do `session-get`. */
@Serializable
data class Session(
    val version: String = "",
    @SerialName("rpc-version") val rpcVersion: Int = 0,
    @SerialName("download-dir") val downloadDir: String = "",
    /** "Modo tartaruga": o servidor usa os limites alternativos, abaixo (em kB/s). */
    @SerialName("alt-speed-enabled") val altSpeedEnabled: Boolean = false,
    @SerialName("alt-speed-down") val altSpeedDown: Long = 0,
    @SerialName("alt-speed-up") val altSpeedUp: Long = 0,
)

/** Velocidades totais do servidor (`session-stats`), em bytes por segundo. */
@Serializable
data class SessionStats(
    val downloadSpeed: Long = 0,
    val uploadSpeed: Long = 0,
)
