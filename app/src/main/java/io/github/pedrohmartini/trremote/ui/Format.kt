package io.github.pedrohmartini.trremote.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor

private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

/** Tamanhos em múltiplos de 1000, como no desktop (GLib). */
fun formatSize(bytes: Long): String {
    if (bytes < 1000) return "${bytes.coerceAtLeast(0)} B"
    val units = listOf("kB", "MB", "GB", "TB", "PB")
    var value = bytes / 1000.0
    var unit = 0
    // 999,95 já apareceria como "1000,0": passa para a unidade seguinte.
    while (value >= 999.95 && unit < units.lastIndex) {
        value /= 1000
        unit++
    }
    return String.format(PT_BR, "%.1f %s", value, units[unit])
}

fun formatSpeed(bytesPerSecond: Long): String = "${formatSize(bytesPerSecond)}/s"

/** Tempo restante; vazio quando o servidor não sabe (valores negativos). */
fun formatEta(seconds: Long): String {
    if (seconds < 0) return ""
    val days = seconds / 86_400
    val hours = seconds % 86_400 / 3600
    val minutes = seconds % 3600 / 60
    val rest = seconds % 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${rest}s"
        else -> "${rest}s"
    }
}

fun formatPercent(fraction: Double): String {
    if (fraction >= 1.0) return "100%"
    // Trunca: 99,96% vira 99,9%, nunca 100,0%.
    val percent = floor(fraction.coerceAtLeast(0.0) * 1000) / 10
    return String.format(PT_BR, "%.1f%%", percent)
}

private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", PT_BR)

/** Data e hora locais; vazio quando o servidor não tem a data (0). */
fun formatDate(unixSeconds: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    if (unixSeconds <= 0) ""
    else DATE.format(Instant.ofEpochSecond(unixSeconds).atZone(zone))

/** Proporção enviado/baixado; -2 = infinita, outros negativos = indisponível. */
fun formatRatio(ratio: Double): String = when {
    ratio == -2.0 -> "∞"
    ratio < 0 -> "—"
    else -> String.format(PT_BR, "%.2f", ratio)
}
