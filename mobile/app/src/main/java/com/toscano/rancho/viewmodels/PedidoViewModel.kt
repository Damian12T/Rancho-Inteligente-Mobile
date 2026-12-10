package com.toscano.rancho.viewmodels

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.toscano.rancho.camera.ImageProcessor
import com.toscano.rancho.models.GenerarListaResponse
import com.toscano.rancho.models.MenuDelDia
import com.toscano.rancho.network.ApiError
import com.toscano.rancho.network.ApiResult
import com.toscano.rancho.repository.RanchoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * RF-06: estado del formulario de pedido. Vive a nivel de MainActivity para que el menú,
 * los comensales y la fotografía no se pierdan al cambiar de pestaña o rotar la pantalla.
 */
class PedidoViewModel(app: Application, private val estado: SavedStateHandle) : AndroidViewModel(app) {

    private val repo = RanchoRepository()

    data class FotoInfo(val ruta: String, val ancho: Int, val alto: Int, val kilobytes: Long)

    sealed class Envio {
        object Inactivo : Envio()
        object Enviando : Envio()
        data class Error(val error: ApiError) : Envio()
    }

    sealed class Validacion {
        object SinMenu : Validacion()
        object SinFuente : Validacion()
        object ComensalesInvalidos : Validacion()
    }

    val menu: MenuDelDia
        get() = MenuDelDia(
            estado[KEY_DESAYUNO] ?: "",
            estado[KEY_ALMUERZO] ?: "",
            estado[KEY_MERIENDA] ?: ""
        )
    val comensales: String get() = estado[KEY_COMENSALES] ?: ""

    private val _foto = MutableStateFlow(leerFotoGuardada())
    val foto: StateFlow<FotoInfo?> = _foto

    private val _procesandoFoto = MutableStateFlow(false)
    val procesandoFoto: StateFlow<Boolean> = _procesandoFoto

    private val _envio = MutableStateFlow<Envio>(Envio.Inactivo)
    val envio: StateFlow<Envio> = _envio

    /** Cambia cuando el formulario se modifica desde fuera (historial o limpieza). */
    private val _versionFormulario = MutableStateFlow(0)
    val versionFormulario: StateFlow<Int> = _versionFormulario

    /** Resultado aún no mostrado; se conserva aunque la pantalla no esté visible al llegar. */
    private val _resultado = MutableStateFlow<GenerarListaResponse?>(null)
    val resultado: StateFlow<GenerarListaResponse?> = _resultado

    fun resultadoMostrado() {
        _resultado.value = null
    }

    private val _errorFoto = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val errorFoto: SharedFlow<Unit> = _errorFoto

    private var trabajoEnvio: Job? = null

    val enviando: Boolean get() = _envio.value is Envio.Enviando

    fun actualizarDesayuno(texto: String) { estado[KEY_DESAYUNO] = texto }
    fun actualizarAlmuerzo(texto: String) { estado[KEY_ALMUERZO] = texto }
    fun actualizarMerienda(texto: String) { estado[KEY_MERIENDA] = texto }
    fun actualizarComensales(texto: String) { estado[KEY_COMENSALES] = texto }

    /** Copia un menú del historial; la fotografía se conserva. */
    fun usarMenu(nuevo: MenuDelDia) {
        estado[KEY_DESAYUNO] = nuevo.desayuno
        estado[KEY_ALMUERZO] = nuevo.almuerzo
        estado[KEY_MERIENDA] = nuevo.merienda
        _versionFormulario.value++
    }

    fun recibirFoto(origen: Uri) = procesar { ImageProcessor.procesar(getApplication(), origen) }

    fun recibirCaptura(archivo: File) = procesar { ImageProcessor.procesar(getApplication(), archivo) }

    private fun procesar(bloque: suspend () -> ImageProcessor.Foto) {
        _procesandoFoto.value = true
        viewModelScope.launch {
            try {
                val nueva = bloque()
                eliminarArchivoFoto()
                val info = FotoInfo(nueva.archivo.absolutePath, nueva.ancho, nueva.alto, nueva.kilobytes)
                estado[KEY_FOTO] = arrayOf(info.ruta, info.ancho.toString(), info.alto.toString(), info.kilobytes.toString())
                _foto.value = info
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorFoto.tryEmit(Unit)
            } finally {
                _procesandoFoto.value = false
            }
        }
    }

    fun eliminarFoto() {
        eliminarArchivoFoto()
        estado[KEY_FOTO] = null
        _foto.value = null
    }

    fun limpiarTodo() {
        if (enviando) return
        eliminarFoto()
        estado[KEY_DESAYUNO] = ""
        estado[KEY_ALMUERZO] = ""
        estado[KEY_MERIENDA] = ""
        estado[KEY_COMENSALES] = ""
        _envio.value = Envio.Inactivo
        _versionFormulario.value++
    }

    /** Valida y envía. Devuelve la lista de problemas encontrados (vacía si se envió). */
    fun generar(): List<Validacion> {
        if (enviando) return emptyList()
        val errores = mutableListOf<Validacion>()
        val m = menu
        if (m.estaVacio()) errores += Validacion.SinMenu

        val textoComensales = comensales.trim()
        val numero = textoComensales.toIntOrNull()
        val fotoValida = _foto.value?.let { File(it.ruta).let { f -> f.exists() && f.length() > 0 } } == true
        if (textoComensales.isNotEmpty() && (numero == null || numero <= 0)) {
            errores += Validacion.ComensalesInvalidos
        } else if (!fotoValida && numero == null) {
            errores += Validacion.SinFuente
        }
        if (!fotoValida && _foto.value != null) eliminarFoto()
        if (errores.isNotEmpty()) return errores

        _envio.value = Envio.Enviando
        trabajoEnvio = viewModelScope.launch {
            val archivo = _foto.value?.let { File(it.ruta) }
            when (val r = repo.generarLista(archivo, m, numero)) {
                is ApiResult.Exito -> {
                    _envio.value = Envio.Inactivo
                    _resultado.value = r.data
                }
                // Un POST con resultado incierto nunca se reintenta solo: el usuario decide.
                is ApiResult.Fallo -> _envio.value = Envio.Error(r.error)
            }
        }
        return emptyList()
    }

    fun descartarError() {
        if (_envio.value is Envio.Error) _envio.value = Envio.Inactivo
    }

    private fun eliminarArchivoFoto() {
        _foto.value?.let { File(it.ruta).delete() }
    }

    private fun leerFotoGuardada(): FotoInfo? {
        val datos = estado.get<Array<String>>(KEY_FOTO) ?: return null
        if (datos.size < 4 || !File(datos[0]).exists()) return null
        return FotoInfo(datos[0], datos[1].toInt(), datos[2].toInt(), datos[3].toLong())
    }

    companion object {
        private const val KEY_DESAYUNO = "desayuno"
        private const val KEY_ALMUERZO = "almuerzo"
        private const val KEY_MERIENDA = "merienda"
        private const val KEY_COMENSALES = "comensales"
        private const val KEY_FOTO = "foto"
    }
}
