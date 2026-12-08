package io.github.pedrohmartini.trremote.rpc

import java.io.IOException

/** Tudo que pode dar errado numa chamada ao servidor. */
sealed class RpcException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** O endereço configurado não forma uma URL válida. */
    class InvalidAddress(url: String, cause: Throwable) :
        RpcException("endereço inválido: $url", cause)

    /** Servidor inacessível, conexão recusada, tempo esgotado, erro de TLS... */
    class Network(cause: IOException) :
        RpcException("falha de conexão: ${cause.message ?: cause.javaClass.simpleName}", cause)

    class Unauthorized : RpcException("usuário ou senha inválidos")

    class HttpStatus(val code: Int) : RpcException("resposta inesperada do servidor: HTTP $code")

    /** O servidor respondeu, mas com `result` diferente de "success". */
    class Server(val result: String) : RpcException("o servidor recusou a requisição: $result")

    class InvalidResponse(cause: Throwable) :
        RpcException("resposta inválida: ${cause.message}", cause)
}
