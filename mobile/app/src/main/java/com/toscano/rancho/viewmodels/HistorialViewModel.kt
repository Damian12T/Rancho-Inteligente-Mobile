package com.toscano.rancho.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toscano.rancho.models.MenuHistorico
import com.toscano.rancho.network.ApiResult
import com.toscano.rancho.repository.RanchoRepository
import com.toscano.rancho.utils.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class HistorialViewModel(private val repo: RanchoRepository = RanchoRepository()) : ViewModel() {

    private val _menus = MutableStateFlow<UiState<List<MenuHistorico>>>(UiState.Cargando)
    val menus: StateFlow<UiState<List<MenuHistorico>>> = _menus

    private var trabajo: Job? = null

    init {
        cargar()
    }

    fun cargar() {
        trabajo?.cancel()
        if (_menus.value !is UiState.Exito) _menus.value = UiState.Cargando
        trabajo = viewModelScope.launch {
            _menus.value = when (val r = repo.menus()) {
                is ApiResult.Exito -> UiState.Exito(r.data)
                is ApiResult.Fallo -> UiState.Error(r.error)
            }
        }
    }
}
