package com.example.as_sz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val profile: UserProfile? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null
)

class ProfileViewModel(
    private val repository: ProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    private fun loadProfile() {
        viewModelScope.launch {
            try {
                repository.profile.collect { profile ->
                    _uiState.update {
                        it.copy(
                            profile = profile,
                            isLoading = false
                        )
                    }
                }
            } catch (exception: IOException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Profil sa nepodarilo načítať."
                    )
                }
            }
        }
    }

    fun saveProfile(name: String, avatarId: Int) {
        if (name.isBlank() || avatarId !in 0..2 || _uiState.value.isSaving) {
            return
        }

        _uiState.update {
            it.copy(isSaving = true, error = null)
        }

        viewModelScope.launch {
            try {
                repository.saveProfile(name, avatarId)
            } catch (exception: IOException) {
                _uiState.update {
                    it.copy(error = "Profil sa nepodarilo uložiť.")
                }
            } finally {
                _uiState.update {
                    it.copy(isSaving = false)
                }
            }
        }
    }

    companion object {
        fun factory(repository: ProfileRepository) = viewModelFactory {
            initializer {
                ProfileViewModel(repository)
            }
        }
    }
}