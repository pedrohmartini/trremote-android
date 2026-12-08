package io.github.pedrohmartini.trremote.data

import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

const val DEFAULT_PORT = 9091
const val DEFAULT_PATH = "/transmission/rpc"
const val DEFAULT_TIMEOUT_SECONDS = 30

/** Um servidor cadastrado, com os mesmos campos do TrRemote desktop. */
@Serializable
data class ServerProfile(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = DEFAULT_PORT,
    val path: String = DEFAULT_PATH,
    val https: Boolean = false,
    val username: String = "",
    /** Senha cifrada pela chave do Keystore; vazio = sem senha. */
    val encryptedPassword: String = "",
    val timeoutSeconds: Int = DEFAULT_TIMEOUT_SECONDS,
) {
    val url: String get() = buildUrl(host, port, path, https)
}

/** Tudo que é salvo em disco. */
@Serializable
data class ProfilesData(
    val profiles: List<ServerProfile> = emptyList(),
    val activeId: String? = null,
)

internal fun buildUrl(host: String, port: Int, path: String, https: Boolean): String {
    val scheme = if (https) "https" else "http"
    // Endereços IPv6 precisam de colchetes dentro da URL.
    val hostPart = if (':' in host && !host.startsWith("[")) "[$host]" else host
    val pathPart = if (path.startsWith("/")) path else "/$path"
    return "$scheme://$hostPart:$port$pathPart"
}

enum class FormField { NAME, HOST, PORT, TIMEOUT }

/** O formulário como o usuário digita (tudo texto, ainda sem validar). */
data class ProfileForm(
    val name: String = "",
    val host: String = "",
    val port: String = DEFAULT_PORT.toString(),
    val path: String = DEFAULT_PATH,
    val https: Boolean = false,
    val username: String = "",
    val password: String = "",
    val timeout: String = DEFAULT_TIMEOUT_SECONDS.toString(),
) {
    fun invalidFields(): Set<FormField> = buildSet {
        if (name.isBlank()) add(FormField.NAME)
        if (!isValidHost(host.trim())) add(FormField.HOST)
        if (port.trim().toIntOrNull() !in 1..65535) add(FormField.PORT)
        if (timeout.trim().toIntOrNull() !in 1..300) add(FormField.TIMEOUT)
    }

    /** Só chamar quando [invalidFields] estiver vazio (o nome não é necessário para testar). */
    fun toProfile(id: String) = ServerProfile(
        id = id,
        name = name.trim(),
        host = host.trim(),
        port = port.trim().toInt(),
        path = path.trim().ifEmpty { DEFAULT_PATH }.let { if (it.startsWith("/")) it else "/$it" },
        https = https,
        username = username.trim(),
        timeoutSeconds = timeout.trim().toInt(),
    )

    private fun isValidHost(host: String): Boolean =
        host.isNotEmpty() &&
            host.none { it.isWhitespace() || it in "/?#@" } &&
            buildUrl(host, DEFAULT_PORT, "/", false).toHttpUrlOrNull() != null

    // Evita que a senha apareça em logs.
    override fun toString() = "ProfileForm(name=$name, host=$host)"
}

fun ServerProfile.toForm(password: String) = ProfileForm(
    name = name,
    host = host,
    port = port.toString(),
    path = path,
    https = https,
    username = username,
    password = password,
    timeout = timeoutSeconds.toString(),
)
