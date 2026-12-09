package io.github.pedrohmartini.trremote.rpc

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** Situação do torrent; [code] é o número usado pelo protocolo. */
@Serializable(with = TorrentStatusSerializer::class)
enum class TorrentStatus(val code: Int) {
    STOPPED(0),
    CHECK_WAIT(1),
    CHECKING(2),
    DOWNLOAD_WAIT(3),
    DOWNLOADING(4),
    SEED_WAIT(5),
    SEEDING(6),
}

internal object TorrentStatusSerializer : KSerializer<TorrentStatus> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("TorrentStatus", PrimitiveKind.INT)

    // Código desconhecido vira "pausado", como no desktop.
    override fun deserialize(decoder: Decoder): TorrentStatus {
        val code = decoder.decodeInt()
        return TorrentStatus.entries.firstOrNull { it.code == code } ?: TorrentStatus.STOPPED
    }

    override fun serialize(encoder: Encoder, value: TorrentStatus) = encoder.encodeInt(value.code)
}

/**
 * Um torrent. Só vêm preenchidos os campos pedidos no `torrent-get`;
 * os demais ficam com o valor padrão.
 */
@Serializable
data class Torrent(
    val id: Int = 0,
    val name: String = "",
    val hashString: String = "",
    val status: TorrentStatus = TorrentStatus.STOPPED,
    /** 0 = sem erro. */
    val error: Int = 0,
    val errorString: String = "",
    val totalSize: Long = 0,
    val sizeWhenDone: Long = 0,
    val leftUntilDone: Long = 0,
    val percentDone: Double = 0.0,
    val metadataPercentComplete: Double = 0.0,
    val recheckProgress: Double = 0.0,
    val rateDownload: Long = 0,
    val rateUpload: Long = 0,
    /** Segundos; -1 = indisponível, -2 = desconhecido. */
    val eta: Long = -1,
    val uploadedEver: Long = 0,
    val downloadedEver: Long = 0,
    /** -1 = indisponível, -2 = infinita. */
    val uploadRatio: Double = -1.0,
    val addedDate: Long = 0,
    val doneDate: Long = 0,
    val activityDate: Long = 0,
    val queuePosition: Int = 0,
    val downloadDir: String = "",
    val peersConnected: Int = 0,
    val peersSendingToUs: Int = 0,
    val peersGettingFromUs: Int = 0,
    val isFinished: Boolean = false,
    val isPrivate: Boolean = false,

    // Detalhes
    val comment: String = "",
    val creator: String = "",
    val dateCreated: Long = 0,
    val magnetLink: String = "",
    val haveValid: Long = 0,
    val haveUnchecked: Long = 0,
    val corruptEver: Long = 0,
    val pieceCount: Int = 0,
    val pieceSize: Long = 0,
    val files: List<TorrentFile> = emptyList(),
    /** Mesma ordem de [files]. */
    val fileStats: List<FileStat> = emptyList(),
    val trackerStats: List<Tracker> = emptyList(),
    val peers: List<Peer> = emptyList(),
) {
    val hasError: Boolean get() = error != 0

    companion object {
        /** Campos pedidos para a lista (o suficiente para os itens, filtros e ordenação). */
        val LIST_FIELDS = listOf(
            "id", "name", "hashString", "status", "error", "errorString", "totalSize",
            "sizeWhenDone", "leftUntilDone", "percentDone", "metadataPercentComplete",
            "recheckProgress", "rateDownload", "rateUpload", "eta", "uploadRatio", "addedDate",
            "queuePosition", "peersConnected", "peersSendingToUs", "peersGettingFromUs",
        )

        /** Campos da tela de detalhes: os da lista mais os extras. */
        val DETAIL_FIELDS = LIST_FIELDS + listOf(
            "uploadedEver", "downloadedEver", "doneDate", "activityDate", "downloadDir",
            "isFinished", "isPrivate", "comment", "creator", "dateCreated", "magnetLink",
            "haveValid", "haveUnchecked", "corruptEver", "pieceCount", "pieceSize", "files",
            "fileStats", "trackerStats", "peers",
        )
    }
}

@Serializable
data class TorrentFile(
    val name: String = "",
    val length: Long = 0,
    val bytesCompleted: Long = 0,
)

@Serializable
data class FileStat(
    val bytesCompleted: Long = 0,
    val wanted: Boolean = true,
    /** -1 baixa, 0 normal, 1 alta. */
    val priority: Int = 0,
)

/** Um tracker do torrent, com o resultado do último contato. */
@Serializable
data class Tracker(
    val id: Int = 0,
    val tier: Int = 0,
    val announce: String = "",
    val host: String = "",
    val lastAnnounceTime: Long = 0,
    val lastAnnounceResult: String = "",
    val lastAnnounceSucceeded: Boolean = false,
    val lastAnnouncePeerCount: Int = 0,
    val nextAnnounceTime: Long = 0,
    /** -1 = desconhecido. */
    val seederCount: Int = -1,
    val leecherCount: Int = -1,
    val downloadCount: Int = -1,
)

/** Outro participante conectado ao torrent. */
@Serializable
data class Peer(
    val address: String = "",
    val port: Int = 0,
    val clientName: String = "",
    val progress: Double = 0.0,
    /** Bytes por segundo que ele nos envia. */
    val rateToClient: Long = 0,
    /** Bytes por segundo que enviamos a ele. */
    val rateToPeer: Long = 0,
    val isEncrypted: Boolean = false,
    /** Letras que resumem a situação, como no desktop. */
    val flagStr: String = "",
)
