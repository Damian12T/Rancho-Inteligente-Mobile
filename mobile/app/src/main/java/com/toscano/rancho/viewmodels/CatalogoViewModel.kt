package com.toscano.rancho.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toscano.rancho.models.CategoriaItem
import com.toscano.rancho.network.ApiResult
import com.toscano.rancho.repository.RanchoRepository
import com.toscano.rancho.utils.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class CatalogoViewModel(private val repo: RanchoRepository = RanchoRepository()) : ViewModel() {

    private val _categorias = MutableStateFlow<UiState<List<CategoriaItem>>>(UiState.Cargando)
    val categorias: StateFlow<UiState<List<CategoriaItem>>> = _categorias

    private var trabajo: Job? = null

    init {
        cargar()
    }

    fun cargar() {
        trabajo?.cancel()
        if (_categorias.value !is UiState.Exito) _categorias.value = UiState.Cargando
        trabajo = viewModelScope.launch {
            _categorias.value = when (val r = repo.categorias()) {
                is ApiResult.Exito -> UiState.Exito(r.data)
                is ApiResult.Fallo -> UiState.Error(r.error)
            }
        }
    }
}
