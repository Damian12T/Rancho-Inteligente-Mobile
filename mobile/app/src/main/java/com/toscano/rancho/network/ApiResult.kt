package com.toscano.rancho.network

import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

sealed class ApiResult<out T> {
    data class Exito<T>(val data: T) : ApiResult<T>()
    data class Fallo(val error: ApiError) : ApiResult<Nothing>()
}

/** Tipos de error que la interfaz sabe explicar al usuario. */
sealed class ApiError {
    object SinConexion : ApiError()
    object TiempoAgotado : ApiError()
    object NoAutorizado : ApiError()
    object Prohibido : ApiError()
    data class SolicitudInvalida(val detalle: String?) : ApiError()
    object DatosNoValidos : ApiError()
    data class Servidor(val codigo: Int) : ApiError()
    object RespuestaVacia : ApiError()
    object RespuestaIlegible : ApiError()
    data class Desconocido(val codigo: Int?) : ApiError()
}

/**
 * Ejecuta una llamada Retrofit y convierte cualquier resultado en [ApiResult].
 * Nunca lanza excepciones salvo la cancelación de la corrutina.
 */
suspend fun <T> llamarApi(bloque: suspend () -> Response<T>): ApiResult<T> {
    return try {
        val response = bloque()
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) ApiResult.Exito(body) else ApiResult.Fallo(ApiError.RespuestaVacia)
        } else {
            ApiResult.Fallo(errorPorCodigo(response.code(), leerDetalle(response)))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: SocketTimeoutException) {
        ApiResult.Fallo(ApiError.TiempoAgotado)
    } catch (e: IOException) {
        ApiResult.Fallo(ApiError.SinConexion)
    } catch (e: HttpException) {
        ApiResult.Fallo(errorPorCodigo(e.code(), null))
    } catch (e: JsonParseException) {
        ApiResult.Fallo(ApiError.RespuestaIlegible)
    } catch (e: IllegalStateException) {
        ApiResult.Fallo(ApiError.RespuestaIlegible)
    } catch (e: Exception) {
        ApiResult.Fallo(ApiError.Desconocido(null))
    }
}

private fun errorPorCodigo(codigo: Int, detalle: String?): ApiError = when (codigo) {
    400 -> ApiError.SolicitudInvalida(detalle)
    401 -> ApiError.NoAutorizado
    403 -> ApiError.Prohibido
    422 -> ApiError.DatosNoValidos
    in 500..599 -> ApiError.Servidor(codigo)
    else -> ApiError.Desconocido(codigo)
}

/** FastAPI devuelve {"detail": "..."}; solo se usa el texto cuando es una frase simple. */
private fun leerDetalle(response: Response<*>): String? = try {
    val texto = response.errorBody()?.string().orEmpty()
    val detalle = JsonParser.parseString(texto).asJsonObject.get("detail")
    if (detalle != null && detalle.isJsonPrimitive) detalle.asString.take(200) else null
} catch (e: Exception) {
    null
}
