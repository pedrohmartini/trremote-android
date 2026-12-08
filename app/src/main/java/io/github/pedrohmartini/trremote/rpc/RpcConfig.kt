package io.github.pedrohmartini.trremote.rpc

/** O que o cliente precisa saber para falar com um servidor. */
data class RpcConfig(
    /** URL completa, por exemplo `http://servidor:9091/transmission/rpc`. */
    val url: String,
    val username: String? = null,
    val password: String? = null,
    val timeoutSeconds: Long = 30,
) {
    // Evita que a senha apareça em logs.
    override fun toString() = "RpcConfig(url=$url)"
}
