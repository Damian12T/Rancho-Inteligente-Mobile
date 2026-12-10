package com.toscano.rancho.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toscano.rancho.models.ProductoCatalogo
import com.toscano.rancho.network.ApiResult
import com.toscano.rancho.repository.RanchoRepository
import com.toscano.rancho.utils.UiState
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Lista de productos de una categoría con búsqueda en la API.
 * La búsqueda usa debounce y collectLatest: cada texto nuevo cancela la petición anterior,
 * así una respuesta antigua nunca reemplaza a una más reciente.
 */
@OptIn(FlowPreview::class)
class ProductosViewModel(estado: SavedStateHandle) : ViewModel() {

    private val repo = RanchoRepository()
    val categoria: String = estado.get<String>(EXTRA_CATEGORIA).orEmpty()

    private val consulta = MutableStateFlow(Consulta(""))

    private val _productos = MutableStateFlow<UiState<List<ProductoCatalogo>>>(UiState.Cargando)
    val productos: StateFlow<UiState<List<ProductoCatalogo>>> = _productos

    /** El número de intento fuerza una nueva petición al pulsar "Reintentar". */
    private data class Consulta(val texto: String, val intento: Int = 0)

    init {
        viewModelScope.launch {
            consulta
                .debounce { if (it.texto.isEmpty() || it.intento > 0) 0L else 400L }
                .map { it.copy(texto = it.texto.trim()) }
                .distinctUntilChanged()
                .collectLatest { c ->
                    _productos.value = UiState.Cargando
                    _productos.value = when (val r = repo.catalogo(categoria, c.texto)) {
                        is ApiResult.Exito -> UiState.Exito(r.data)
                        is ApiResult.Fallo -> UiState.Error(r.error)
                    }
                }
        }
    }

    fun buscar(texto: String) {
        consulta.value = Consulta(texto, 0)
    }

    fun reintentar() {
        consulta.value = consulta.value.copy(intento = consulta.value.intento + 1)
    }

    companion object {
        const val EXTRA_CATEGORIA = "categoria"
    }
}
