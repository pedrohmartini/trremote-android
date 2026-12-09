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

/** Resposta do `session-stats`; velocidades em bytes por segundo. */
@Serializable
data class SessionStats(
    val downloadSpeed: Long = 0,
    val uploadSpeed: Long = 0,
    val torrentCount: Int = 0,
    val activeTorrentCount: Int = 0,
    val pausedTorrentCount: Int = 0,
    /** Desde que o servidor foi ligado. */
    @SerialName("current-stats") val current: TransferStats = TransferStats(),
    /** Somando todas as vezes. */
    @SerialName("cumulative-stats") val cumulative: TransferStats = TransferStats(),
)

@Serializable
data class TransferStats(
    val uploadedBytes: Long = 0,
    val downloadedBytes: Long = 0,
    val filesAdded: Long = 0,
    val sessionCount: Long = 0,
    val secondsActive: Long = 0,
)
