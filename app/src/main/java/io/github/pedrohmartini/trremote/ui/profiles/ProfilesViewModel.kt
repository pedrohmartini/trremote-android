package io.github.pedrohmartini.trremote.ui.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.ProfilesData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProfilesViewModel(private val repository: ProfileRepository) : ViewModel() {
    /** Nulo enquanto os perfis ainda não foram lidos do disco. */
    val data: StateFlow<ProfilesData?> =
        repository.data.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setActive(id: String) {
        viewModelScope.launch { repository.setActive(id) }
    }
}
