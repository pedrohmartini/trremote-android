package io.github.pedrohmartini.trremote.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import io.github.pedrohmartini.trremote.rpc.RpcConfig
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json

object ProfilesSerializer : Serializer<ProfilesData> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = ProfilesData()

    override suspend fun readFrom(input: InputStream): ProfilesData = try {
        json.decodeFromString(input.readBytes().decodeToString())
    } catch (e: IllegalArgumentException) {
        throw CorruptionException("perfis ilegíveis", e)
    }

    override suspend fun writeTo(t: ProfilesData, output: OutputStream) {
        output.write(json.encodeToString(t).encodeToByteArray())
    }
}

/** Perfis salvos e o perfil ativo. */
class ProfileRepository(
    private val store: DataStore<ProfilesData>,
    private val cipher: PasswordCipher,
) {
    val data: Flow<ProfilesData> = store.data

    /** Cria ou atualiza (pelo id). O primeiro perfil cadastrado vira o ativo. */
    suspend fun save(profile: ServerProfile, password: String) {
        val stored = profile.copy(
            encryptedPassword = if (password.isEmpty()) "" else cipher.encrypt(password),
        )
        store.updateData { data ->
            val exists = data.profiles.any { it.id == stored.id }
            val profiles =
                if (exists) data.profiles.map { if (it.id == stored.id) stored else it }
                else data.profiles + stored
            data.copy(profiles = profiles, activeId = data.activeId ?: stored.id)
        }
    }

    suspend fun delete(id: String) {
        store.updateData { data ->
            val profiles = data.profiles.filterNot { it.id == id }
            val activeId = if (data.activeId == id) profiles.firstOrNull()?.id else data.activeId
            ProfilesData(profiles, activeId)
        }
    }

    suspend fun setActive(id: String) {
        store.updateData { data ->
            if (data.profiles.any { it.id == id }) data.copy(activeId = id) else data
        }
    }

    fun password(profile: ServerProfile): String =
        if (profile.encryptedPassword.isEmpty()) ""
        else cipher.decrypt(profile.encryptedPassword).orEmpty()

    fun rpcConfig(profile: ServerProfile, password: String = password(profile)) = RpcConfig(
        url = profile.url,
        username = profile.username.ifEmpty { null },
        password = password.ifEmpty { null },
        timeoutSeconds = profile.timeoutSeconds.toLong(),
    )
}
