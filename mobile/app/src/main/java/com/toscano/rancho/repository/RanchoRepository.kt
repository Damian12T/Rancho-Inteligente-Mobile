package com.toscano.rancho.repository

import com.toscano.rancho.models.CategoriaItem
import com.toscano.rancho.models.GenerarListaResponse
import com.toscano.rancho.models.LoginRequest
import com.toscano.rancho.models.LoginResponse
import com.toscano.rancho.models.MenuDelDia
import com.toscano.rancho.models.MenuHistorico
import com.toscano.rancho.models.ProductoCatalogo
import com.toscano.rancho.network.ApiClient
import com.toscano.rancho.network.ApiError
import com.toscano.rancho.network.ApiResult
import com.toscano.rancho.network.RanchoApiService
import com.toscano.rancho.network.llamarApi
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File

/** Punto único de acceso al backend para los ViewModels. */
class RanchoRepository(private val api: RanchoApiService = ApiClient.service) {

    suspend fun login(usuario: String, contrasena: String): ApiResult<LoginResponse> {
        val resultado = llamarApi { api.login(LoginRequest(usuario, contrasena)) }
        if (resultado is ApiResult.Exito && resultado.data.accessToken.isNullOrBlank()) {
            return ApiResult.Fallo(ApiError.RespuestaIlegible)
        }
        return resultado
    }

    /** Devuelve los campos del JSON de /health tal como los entrega el servidor. */
    suspend fun health(): ApiResult<Map<String, String>> {
        val resultado = llamarApi { api.getHealth() }
        if (resultado !is ApiResult.Exito) return resultado as ApiResult.Fallo
        return try {
            val json = JSONObject(resultado.data.string())
            val mapa = linkedMapOf<String, String>()
            json.keys().forEach { clave -> mapa[clave] = json.get(clave).toString() }
            ApiResult.Exito(mapa)
        } catch (e: Exception) {
            ApiResult.Fallo(ApiError.RespuestaIlegible)
        }
    }

    suspend fun categorias(): ApiResult<List<CategoriaItem>> =
        llamarApi { api.getCategorias() }.filtrarLista { !it.nombre.isNullOrBlank() }

    suspend fun catalogo(categoria: String?, busqueda: String?): ApiResult<List<ProductoCatalogo>> =
        llamarApi {
            api.getCatalogo(categoria?.takeIf { it.isNotBlank() }, busqueda?.takeIf { it.isNotBlank() })
        }.filtrarLista { !it.especie.isNullOrBlank() }

    suspend fun menus(): ApiResult<List<MenuHistorico>> =
        llamarApi { api.getMenus() }.filtrarLista { !it.fecha.isNullOrBlank() }

    /**
     * Envía multipart/form-data. "lunch" no se envía porque el contrato lo declara opcional.
     * comensales_manual solo viaja cuando el usuario lo escribió.
     */
    suspend fun generarLista(
        foto: File?,
        menu: MenuDelDia,
        comensalesManual: Int?
    ): ApiResult<GenerarListaResponse> {
        val texto = "text/plain".toMediaType()
        val partFoto = foto?.takeIf { it.exists() && it.length() > 0 }?.let {
            MultipartBody.Part.createFormData(
                "foto_confronta",
                it.name,
                it.asRequestBody("image/jpeg".toMediaType())
            )
        }
        val resultado = llamarApi {
            api.generarLista(
                fotoConfronta = partFoto,
                desayuno = menu.desayuno.trim().toRequestBody(texto),
                almuerzo = menu.almuerzo.trim().toRequestBody(texto),
                merienda = menu.merienda.trim().toRequestBody(texto),
                comensalesManual = comensalesManual?.toString()?.toRequestBody(texto)
            )
        }
        if (resultado is ApiResult.Exito && resultado.data.comensalesDetectados == null &&
            resultado.data.materiales == null
        ) {
            return ApiResult.Fallo(ApiError.RespuestaIlegible)
        }
        return resultado
    }

    private inline fun <T> ApiResult<List<T>>.filtrarLista(valido: (T) -> Boolean): ApiResult<List<T>> =
        when (this) {
            is ApiResult.Exito -> ApiResult.Exito(data.filter { it != null && valido(it) })
            is ApiResult.Fallo -> this
        }
}
