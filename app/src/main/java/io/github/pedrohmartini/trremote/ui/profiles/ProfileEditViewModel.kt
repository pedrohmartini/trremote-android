package io.github.pedrohmartini.trremote.ui.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.pedrohmartini.trremote.data.FormField
import io.github.pedrohmartini.trremote.data.ProfileForm
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.data.toForm
import io.github.pedrohmartini.trremote.rpc.RpcClient
import io.github.pedrohmartini.trremote.rpc.RpcException
import io.github.pedrohmartini.trremote.ui.connectionErrorMessage
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface TestResult {
    data object Running : TestResult
    data class Success(val version: String, val rpcVersion: Int) : TestResult
    data class Failure(val message: String) : TestResult
}

data class ProfileEditState(
    val loading: Boolean = true,
    val form: ProfileForm = ProfileForm(),
    val errors: Set<FormField> = emptySet(),
    val test: TestResult? = null,
    /** Salvou ou excluiu: a tela deve fechar. */
    val finished: Boolean = false,
)

class ProfileEditViewModel(
    private val repository: ProfileRepository,
    private val profileId: String?,
) : ViewModel() {
    val isNew = profileId == null

    private val _state = MutableStateFlow(ProfileEditState(loading = !isNew))
    val state: StateFlow<ProfileEditState> = _state.asStateFlow()

    private var testJob: Job? = null

    init {
        if (profileId != null) {
            viewModelScope.launch {
                val profile = repository.data.first().profiles.find { it.id == profileId }
                _state.update {
                    if (profile == null) it.copy(finished = true)
                    else it.copy(
                        loading = false,
                        form = profile.toForm(repository.password(profile)),
                    )
                }
            }
        }
    }

    fun onFormChange(form: ProfileForm) {
        // Um resultado de teste antigo não vale para os dados novos.
        testJob?.cancel()
        _state.update { it.copy(form = form, errors = emptySet(), test = null) }
    }

    fun onPasswordChange(password: String) {
        val form = _state.value.form
        if (password != form.password) onFormChange(form.copy(password = password))
    }

    /** Testa o que está digitado, mesmo antes de salvar. */
    fun test() {
        val form = _state.value.form
        val errors = form.invalidFields() - FormField.NAME
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }
        testJob?.cancel()
        testJob = viewModelScope.launch {
            _state.update { it.copy(test = TestResult.Running) }
            val profile = form.toProfile(id = "")
            val result = try {
                val session = RpcClient(repository.rpcConfig(profile, form.password)).sessionGet()
                TestResult.Success(session.version, session.rpcVersion)
            } catch (e: RpcException) {
                TestResult.Failure(connectionErrorMessage(e))
            }
            _state.update { it.copy(test = result) }
        }
    }

    fun save() {
        val form = _state.value.form
        val errors = form.invalidFields()
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }
        viewModelScope.launch {
            val profile = form.toProfile(profileId ?: UUID.randomUUID().toString())
            repository.save(profile, form.password)
            _state.update { it.copy(finished = true) }
        }
    }

    fun delete() {
        val id = profileId ?: return
        viewModelScope.launch {
            repository.delete(id)
            _state.update { it.copy(finished = true) }
        }
    }
}
