package com.toscano.rancho.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.google.gson.Gson
import com.toscano.rancho.models.GenerarListaResponse
import com.toscano.rancho.models.MaterialSugerido
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.Normalizer

/**
 * Resultado de la generación. Los valores del backend no se recalculan:
 * el filtro y el marcado de "adquirido" son solo estado local de la pantalla.
 */
class ResultadoViewModel(private val estado: SavedStateHandle) : ViewModel() {

    val resultado: GenerarListaResponse? = try {
        Gson().fromJson(estado.get<String>(EXTRA_RESULTADO), GenerarListaResponse::class.java)
    } catch (e: Exception) {
        null
    }

    /** Materiales en el orden del backend, agrupados por la primera aparición de cada categoría. */
    val materiales: List<MaterialSugerido> = resultado?.materiales.orEmpty()
        .filterNotNull()
        .withIndex()
        .groupBy { it.value.categoria?.trim().orEmpty() }
        .values.flatten()
        .map { it.value }

    /** Categorías presentes en la respuesta, para el filtro local. */
    val categorias: List<String> = materiales.map { it.categoria?.trim().orEmpty() }.distinct().filter { it.isNotEmpty() }

    sealed class Fila {
        data class Encabezado(val categoria: String, val cantidad: Int) : Fila()
        data class Item(val indice: Int, val material: MaterialSugerido, val adquirido: Boolean) : Fila()
    }

    private val adquiridos: MutableSet<Int> = estado.get<IntArray>(KEY_ADQUIRIDOS)?.toMutableSet() ?: mutableSetOf()
    private var categoriaFiltro: String? = estado[KEY_CATEGORIA]
    private var textoFiltro: String = estado[KEY_TEXTO] ?: ""

    private val _filas = MutableStateFlow(construirFilas())
    val filas: StateFlow<List<Fila>> = _filas

    private val _avance = MutableStateFlow(adquiridos.size to materiales.size)
    val avance: StateFlow<Pair<Int, Int>> = _avance

    val categoriaSeleccionada: String? get() = categoriaFiltro
    val texto: String get() = textoFiltro

    fun alternar(indice: Int) {
        if (!adquiridos.add(indice)) adquiridos.remove(indice)
        estado[KEY_ADQUIRIDOS] = adquiridos.toIntArray()
        _avance.value = adquiridos.size to materiales.size
        _filas.value = construirFilas()
    }

    fun filtrarCategoria(categoria: String?) {
        categoriaFiltro = categoria
        estado[KEY_CATEGORIA] = categoria
        _filas.value = construirFilas()
    }

    fun filtrarTexto(texto: String) {
        textoFiltro = texto
        estado[KEY_TEXTO] = texto
        _filas.value = construirFilas()
    }

    private fun construirFilas(): List<Fila> {
        val busqueda = normalizar(textoFiltro)
        val visibles = materiales.withIndex().filter { (_, m) ->
            (categoriaFiltro == null || m.categoria?.trim() == categoriaFiltro) &&
                (busqueda.isEmpty() || normalizar(m.especie).contains(busqueda))
        }
        val filas = mutableListOf<Fila>()
        visibles.groupBy { it.value.categoria?.trim().orEmpty() }.forEach { (categoria, items) ->
            filas += Fila.Encabezado(categoria, items.size)
            items.forEach { (i, m) -> filas += Fila.Item(i, m, i in adquiridos) }
        }
        return filas
    }

    private fun normalizar(t: String?) = Normalizer.normalize(t.orEmpty().trim(), Normalizer.Form.NFD)
        .replace("\\p{M}".toRegex(), "").lowercase()

    companion object {
        const val EXTRA_RESULTADO = "resultado"
        private const val KEY_ADQUIRIDOS = "adquiridos"
        private const val KEY_CATEGORIA = "categoria_filtro"
        private const val KEY_TEXTO = "texto_filtro"
    }
}
