package com.zef.dndapp.viewmodel

import androidx.lifecycle.ViewModel
import com.zef.dndapp.domain.model.AppState
import com.zef.dndapp.domain.model.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class MainViewModel : ViewModel() {

    private val _appState = MutableStateFlow(AppState())
    val appState: StateFlow<AppState> = _appState

    fun setRole(role: UserRole) {

        _appState.value = _appState.value.copy(
            role = role
        )
    }
}