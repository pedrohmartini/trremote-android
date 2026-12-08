package io.github.pedrohmartini.trremote.ui

import io.github.pedrohmartini.trremote.rpc.RpcException

/** Mensagem para o usuário, com uma dica nos erros mais comuns do Transmission. */
fun connectionErrorMessage(error: RpcException): String {
    val hint = when ((error as? RpcException.HttpStatus)?.code) {
        403 -> "O IP do celular não está liberado no servidor (rpc-whitelist)."
        421 -> "O nome usado no endereço não está liberado no servidor (rpc-host-whitelist)."
        404 -> "Confira o caminho da RPC."
        else -> null
    }
    val message = error.message.orEmpty().replaceFirstChar { it.uppercase() }
    return if (hint == null) message else "$message\n$hint"
}
