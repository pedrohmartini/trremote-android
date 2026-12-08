package io.github.pedrohmartini.trremote.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProfileFormTest {
    private val valid = ProfileForm(name = "Casa", host = "servidor.lan")

    @Test
    fun `formulario valido gera a URL padrao`() {
        assertEquals(emptySet<FormField>(), valid.invalidFields())
        assertEquals("http://servidor.lan:9091/transmission/rpc", valid.toProfile("1").url)
    }

    @Test
    fun `monta URL com https, IPv6 e caminho sem barra`() {
        val profile = valid.copy(host = "fd00::1", port = " 443 ", path = "x/rpc", https = true)
            .toProfile("1")
        assertEquals("https://[fd00::1]:443/x/rpc", profile.url)
    }

    @Test
    fun `aponta os campos invalidos`() {
        val form = ProfileForm(name = " ", host = "http://x", port = "70000", timeout = "0")
        assertEquals(FormField.entries.toSet(), form.invalidFields())
        for (host in listOf("", "a b", "x/y", "x:9091", "u@x")) {
            assertEquals(host, setOf(FormField.HOST), valid.copy(host = host).invalidFields())
        }
    }

    @Test
    fun `senha nao aparece no texto do formulario`() {
        assertFalse("segredo" in valid.copy(password = "segredo").toString())
    }
}

class ProfileRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + Job())

    /** No teste não há Keystore: inverter o texto basta para ver que passou pela cifra. */
    private val cipher = object : PasswordCipher {
        override fun encrypt(plain: String) = plain.reversed()
        override fun decrypt(encrypted: String) = encrypted.reversed()
    }

    private val store: DataStore<ProfilesData> by lazy {
        DataStoreFactory.create(ProfilesSerializer, scope = scope) {
            folder.root.resolve("profiles.json")
        }
    }
    private val repository by lazy { ProfileRepository(store, cipher) }

    @After
    fun close() = scope.cancel()

    private fun profile(id: String, name: String = id) =
        ServerProfile(id = id, name = name, host = "h", username = "u")

    private suspend fun data() = repository.data.first()

    @Test
    fun `salva a senha cifrada e a recupera`() = runBlocking {
        repository.save(profile("a"), "segredo")

        val saved = data().profiles.single()
        assertEquals("segredo".reversed(), saved.encryptedPassword)
        assertFalse("segredo" in folder.root.resolve("profiles.json").readText())
        assertEquals("segredo", repository.password(saved))
        assertEquals("segredo", repository.rpcConfig(saved).password)
    }

    @Test
    fun `sem usuario nem senha nao envia autenticacao`() = runBlocking {
        repository.save(profile("a").copy(username = ""), "")

        val config = repository.rpcConfig(data().profiles.single())
        assertNull(config.username)
        assertNull(config.password)
    }

    @Test
    fun `primeiro perfil vira o ativo e editar nao duplica`() = runBlocking {
        repository.save(profile("a"), "")
        repository.save(profile("b"), "")
        repository.save(profile("a", name = "novo"), "")

        assertEquals("a", data().activeId)
        assertEquals(listOf("novo", "b"), data().profiles.map { it.name })
    }

    @Test
    fun `excluir o ativo passa para outro`() = runBlocking {
        repository.save(profile("a"), "")
        repository.save(profile("b"), "")

        repository.delete("a")
        assertEquals("b", data().activeId)
        repository.delete("b")
        assertNull(data().activeId)
    }

    @Test
    fun `ignora ativar um id inexistente`() = runBlocking {
        repository.save(profile("a"), "")
        repository.setActive("nada")
        assertEquals("a", data().activeId)
    }
}
