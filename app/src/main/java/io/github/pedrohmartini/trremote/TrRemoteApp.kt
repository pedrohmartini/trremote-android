package io.github.pedrohmartini.trremote

import android.app.Application
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import io.github.pedrohmartini.trremote.data.KeystoreCipher
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ProfilesData
import io.github.pedrohmartini.trremote.data.ProfilesSerializer

/**
 * Existe uma única instância enquanto o app está aberto; é aqui que ficam os objetos
 * compartilhados entre as telas (injeção de dependência manual).
 */
class TrRemoteApp : Application() {
    val profiles: ProfileRepository by lazy {
        val store = DataStoreFactory.create(
            serializer = ProfilesSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { ProfilesData() },
            produceFile = { dataStoreFile("profiles.json") },
        )
        ProfileRepository(store, KeystoreCipher())
    }
}
