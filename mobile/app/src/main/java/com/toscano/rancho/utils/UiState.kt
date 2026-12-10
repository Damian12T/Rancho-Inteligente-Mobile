package com.toscano.rancho.utils

import com.toscano.rancho.network.ApiError

/** Estado común de las pantallas que consultan la API. */
sealed class UiState<out T> {
    object Cargando : UiState<Nothing>()
    data class Exito<T>(val data: T) : UiState<T>()
    data class Error(val error: ApiError) : UiState<Nothing>()
}
