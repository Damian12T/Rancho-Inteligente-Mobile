package com.toscano.rancho.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toscano.rancho.network.ApiError
import com.toscano.rancho.network.ApiResult
import com.toscano.rancho.repository.RanchoRepository
import com.toscano.rancho.session.SessionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class LoginViewModel(private val repo: RanchoRepository = RanchoRepository()) : ViewModel() {

    sealed class Estado {
        object Inactivo : Estado()
        object Cargando : Estado()
        object CredencialesIncorrectas : Estado()
        data class Error(val error: ApiError) : Estado()
        object Exito : Estado()
    }

    private val _estado = MutableStateFlow<Estado>(Estado.Inactivo)
    val estado: StateFlow<Estado> = _estado

    private var trabajo: Job? = null

    fun iniciarSesion(usuario: String, contrasena: String) {
        if (trabajo?.isActive == true) return
        _estado.value = Estado.Cargando
        trabajo = viewModelScope.launch {
            when (val r = repo.login(usuario.trim(), contrasena)) {
                is ApiResult.Exito -> {
                    val user = r.data.user
                    SessionManager.guardarSesion(
                        token = r.data.accessToken.orEmpty(),
                        usuario = user?.username ?: usuario.trim(),
                        nombre = user?.nombre.orEmpty(),
                        rol = user?.rol.orEmpty()
                    )
                    _estado.value = Estado.Exito
                }
                is ApiResult.Fallo -> _estado.value =
                    if (r.error == ApiError.NoAutorizado) Estado.CredencialesIncorrectas else Estado.Error(r.error)
            }
        }
    }

    fun limpiarError() {
        if (_estado.value !is Estado.Cargando && _estado.value !is Estado.Exito) _estado.value = Estado.Inactivo
    }
}
