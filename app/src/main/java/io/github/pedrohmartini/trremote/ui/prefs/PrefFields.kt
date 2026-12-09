package io.github.pedrohmartini.trremote.ui.prefs

import androidx.annotation.StringRes
import io.github.pedrohmartini.trremote.R
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Uma configuração do servidor. [key] é o nome no protocolo; [enabledBy] é a chave do
 * liga/desliga que precisa estar ligado para o campo fazer sentido.
 *
 * Na tela, todo valor é um texto (rascunho); [format] e [parse] convertem de e para o JSON.
 */
sealed class PrefField(val key: String, @StringRes val label: Int, val enabledBy: String?) {
    open fun format(value: JsonPrimitive): String = value.content

    /** Nulo quando o texto não serve. */
    abstract fun parse(draft: String): JsonPrimitive?

    class Toggle(key: String, label: Int, enabledBy: String? = null) :
        PrefField(key, label, enabledBy) {
        override fun parse(draft: String) = draft.toBooleanStrictOrNull()?.let(::JsonPrimitive)
    }

    class Number(
        key: String,
        label: Int,
        val range: LongRange,
        enabledBy: String? = null,
    ) : PrefField(key, label, enabledBy) {
        override fun parse(draft: String) =
            draft.trim().toLongOrNull()?.takeIf { it in range }?.let(::JsonPrimitive)
    }

    class Decimal(key: String, label: Int, enabledBy: String? = null) :
        PrefField(key, label, enabledBy) {
        // Vírgula na tela, ponto no protocolo.
        override fun format(value: JsonPrimitive) =
            value.doubleOrNull?.toString()?.removeSuffix(".0")?.replace('.', ',') ?: value.content

        override fun parse(draft: String) = draft.trim().replace(',', '.').toDoubleOrNull()
            ?.takeIf { it >= 0 && it <= 1000 }?.let(::JsonPrimitive)
    }

    class Text(key: String, label: Int, enabledBy: String? = null) :
        PrefField(key, label, enabledBy) {
        override fun parse(draft: String) = JsonPrimitive(draft.trim())
    }

    /** Uma entre várias opções; [options] liga o valor do protocolo ao nome na tela. */
    class Choice(key: String, label: Int, val options: List<Pair<String, Int>>) :
        PrefField(key, label, null) {
        override fun parse(draft: String) = JsonPrimitive(draft)
    }

    /** Horário, em minutos desde a meia-noite. */
    class Time(key: String, label: Int, enabledBy: String? = null) :
        PrefField(key, label, enabledBy) {
        override fun parse(draft: String) =
            draft.toLongOrNull()?.takeIf { it in 0..1439 }?.let(::JsonPrimitive)
    }

    /** Dias da semana como soma de bits: dom = 1, seg = 2, ... sáb = 64. */
    class Days(key: String, label: Int, enabledBy: String? = null) :
        PrefField(key, label, enabledBy) {
        override fun parse(draft: String) =
            draft.toLongOrNull()?.takeIf { it in 0..127 }?.let(::JsonPrimitive)
    }
}

data class PrefSection(@StringRes val title: Int, val fields: List<PrefField>)

data class PrefPage(@StringRes val title: Int, val sections: List<PrefSection>)

private val SPEEDS = 0L..10_000_000L
private val PEERS = 1L..65_535L

/** As mesmas opções do desktop. */
val PREF_PAGES = listOf(
    PrefPage(
        R.string.prefs_speed,
        listOf(
            PrefSection(
                R.string.prefs_limits,
                listOf(
                    PrefField.Toggle("speed-limit-down-enabled", R.string.pref_limit_down),
                    PrefField.Number(
                        "speed-limit-down", R.string.pref_limit_down_value, SPEEDS,
                        enabledBy = "speed-limit-down-enabled",
                    ),
                    PrefField.Toggle("speed-limit-up-enabled", R.string.pref_limit_up),
                    PrefField.Number(
                        "speed-limit-up", R.string.pref_limit_up_value, SPEEDS,
                        enabledBy = "speed-limit-up-enabled",
                    ),
                ),
            ),
            PrefSection(
                R.string.turtle_mode,
                listOf(
                    PrefField.Toggle("alt-speed-enabled", R.string.pref_alt_enabled),
                    PrefField.Number("alt-speed-down", R.string.pref_alt_down, SPEEDS),
                    PrefField.Number("alt-speed-up", R.string.pref_alt_up, SPEEDS),
                    PrefField.Toggle("alt-speed-time-enabled", R.string.pref_alt_schedule),
                    PrefField.Time(
                        "alt-speed-time-begin", R.string.pref_alt_begin,
                        enabledBy = "alt-speed-time-enabled",
                    ),
                    PrefField.Time(
                        "alt-speed-time-end", R.string.pref_alt_end,
                        enabledBy = "alt-speed-time-enabled",
                    ),
                    PrefField.Days(
                        "alt-speed-time-day", R.string.pref_alt_days,
                        enabledBy = "alt-speed-time-enabled",
                    ),
                ),
            ),
            PrefSection(
                R.string.prefs_seeding,
                listOf(
                    PrefField.Toggle("seedRatioLimited", R.string.pref_ratio_enabled),
                    PrefField.Decimal(
                        "seedRatioLimit", R.string.info_ratio, enabledBy = "seedRatioLimited",
                    ),
                    PrefField.Toggle("idle-seeding-limit-enabled", R.string.pref_idle_enabled),
                    PrefField.Number(
                        "idle-seeding-limit", R.string.pref_idle_minutes, 1L..1_000_000L,
                        enabledBy = "idle-seeding-limit-enabled",
                    ),
                ),
            ),
        ),
    ),
    PrefPage(
        R.string.tab_general,
        listOf(
            PrefSection(
                R.string.prefs_folders,
                listOf(
                    PrefField.Text("download-dir", R.string.pref_download_dir),
                    PrefField.Toggle("incomplete-dir-enabled", R.string.pref_incomplete_enabled),
                    PrefField.Text(
                        "incomplete-dir", R.string.pref_incomplete_dir,
                        enabledBy = "incomplete-dir-enabled",
                    ),
                ),
            ),
            PrefSection(
                R.string.prefs_behavior,
                listOf(
                    PrefField.Toggle("start-added-torrents", R.string.pref_start_added),
                    PrefField.Toggle("trash-original-torrent-files", R.string.pref_trash_original),
                    PrefField.Toggle("rename-partial-files", R.string.pref_rename_partial),
                    PrefField.Number("cache-size-mb", R.string.pref_cache, 0L..4096L),
                ),
            ),
            PrefSection(
                R.string.prefs_on_done,
                listOf(
                    PrefField.Toggle("script-torrent-done-enabled", R.string.pref_script_enabled),
                    PrefField.Text(
                        "script-torrent-done-filename", R.string.pref_script,
                        enabledBy = "script-torrent-done-enabled",
                    ),
                ),
            ),
        ),
    ),
    PrefPage(
        R.string.prefs_network,
        listOf(
            PrefSection(
                R.string.prefs_port,
                listOf(
                    PrefField.Number("peer-port", R.string.pref_peer_port, PEERS),
                    PrefField.Toggle("peer-port-random-on-start", R.string.pref_port_random),
                    PrefField.Toggle("port-forwarding-enabled", R.string.pref_port_forwarding),
                ),
            ),
            PrefSection(
                R.string.tab_peers,
                listOf(
                    PrefField.Choice(
                        "encryption", R.string.pref_encryption,
                        listOf(
                            "required" to R.string.encryption_required,
                            "preferred" to R.string.encryption_preferred,
                            "tolerated" to R.string.encryption_tolerated,
                        ),
                    ),
                    PrefField.Number("peer-limit-global", R.string.pref_peers_global, PEERS),
                    PrefField.Number("peer-limit-per-torrent", R.string.pref_peers_torrent, PEERS),
                ),
            ),
            PrefSection(
                R.string.prefs_protocol,
                listOf(
                    PrefField.Toggle("pex-enabled", R.string.pref_pex),
                    PrefField.Toggle("dht-enabled", R.string.pref_dht),
                    PrefField.Toggle("lpd-enabled", R.string.pref_lpd),
                    PrefField.Toggle("utp-enabled", R.string.pref_utp),
                ),
            ),
            PrefSection(
                R.string.prefs_blocklist,
                listOf(
                    PrefField.Toggle("blocklist-enabled", R.string.pref_blocklist_enabled),
                    PrefField.Text(
                        "blocklist-url", R.string.pref_blocklist_url,
                        enabledBy = "blocklist-enabled",
                    ),
                ),
            ),
        ),
    ),
    PrefPage(
        R.string.prefs_queues,
        listOf(
            PrefSection(
                R.string.prefs_queues,
                listOf(
                    PrefField.Toggle("download-queue-enabled", R.string.pref_download_queue),
                    PrefField.Number(
                        "download-queue-size", R.string.pref_download_queue_size, 1L..1000L,
                        enabledBy = "download-queue-enabled",
                    ),
                    PrefField.Toggle("seed-queue-enabled", R.string.pref_seed_queue),
                    PrefField.Number(
                        "seed-queue-size", R.string.pref_seed_queue_size, 1L..1000L,
                        enabledBy = "seed-queue-enabled",
                    ),
                    PrefField.Toggle("queue-stalled-enabled", R.string.pref_stalled),
                    PrefField.Number(
                        "queue-stalled-minutes", R.string.pref_stalled_minutes, 1L..10_000L,
                        enabledBy = "queue-stalled-enabled",
                    ),
                ),
            ),
        ),
    ),
)

val ALL_PREF_FIELDS: List<PrefField> =
    PREF_PAGES.flatMap { page -> page.sections.flatMap { it.fields } }

/** O que o servidor informou mais o que o usuário mexeu e ainda não salvou. */
data class PrefValues(
    val original: JsonObject,
    val edits: Map<String, String> = emptyMap(),
) {
    /** Falso para opções que esta versão do Transmission não tem. */
    fun has(field: PrefField) = original[field.key].let { it != null && it !is JsonArray }

    private fun originalDraft(field: PrefField): String =
        (original[field.key] as? JsonPrimitive)?.let(field::format).orEmpty()

    fun draft(field: PrefField): String = edits[field.key] ?: originalDraft(field)

    fun isOn(key: String): Boolean = edits[key]?.toBooleanStrictOrNull()
        ?: (original[key] as? JsonPrimitive)?.booleanOrNull
        ?: false

    fun isEnabled(field: PrefField) = field.enabledBy?.let(::isOn) ?: true

    /** Voltar ao valor do servidor desfaz a alteração. */
    fun edit(field: PrefField, draft: String): PrefValues = copy(
        edits = if (draft == originalDraft(field)) edits - field.key
        else edits + (field.key to draft),
    )

    fun isInvalid(field: PrefField): Boolean =
        field.key in edits && isEnabled(field) && field.parse(draft(field)) == null

    val dirty: Boolean get() = edits.isNotEmpty()

    val valid: Boolean get() = ALL_PREF_FIELDS.none(::isInvalid)

    /** Só o que mudou, pronto para o `session-set`. */
    fun changes(): JsonObject = JsonObject(
        ALL_PREF_FIELDS.mapNotNull { field ->
            val parsed = edits[field.key]?.let(field::parse) ?: return@mapNotNull null
            field.key to parsed
        }.toMap(),
    )

    fun number(key: String): Long? = (original[key] as? JsonPrimitive)?.longOrNull
}
