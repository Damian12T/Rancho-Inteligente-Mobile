package com.toscano.rancho.session

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONObject

/**
 * Guarda la sesión del usuario: token cifrado, nombre y rol.
 * La contraseña nunca se guarda.
 */
object SessionManager {

    private const val PREFS = "rancho_sesion"
    private const val KEY_TOKEN = "token"
    private const val KEY_USUARIO = "usuario"
    private const val KEY_NOMBRE = "nombre"
    private const val KEY_ROL = "rol"

    private lateinit var prefs: SharedPreferences
    private lateinit var cipher: TokenCipher

    @Volatile
    private var tokenEnMemoria: String? = null

    private val _sesionExpirada = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Se emite cuando el backend rechaza el token (401) en una ruta protegida. */
    val sesionExpirada: SharedFlow<Unit> = _sesionExpirada.asSharedFlow()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        cipher = TokenCipher()
    }

    fun guardarSesion(token: String, usuario: String, nombre: String, rol: String) {
        tokenEnMemoria = token
        prefs.edit {
            putString(KEY_TOKEN, cipher.cifrar(token))
            putString(KEY_USUARIO, usuario)
            putString(KEY_NOMBRE, nombre)
            putString(KEY_ROL, rol)
        }
    }

    fun obtenerToken(): String? {
        tokenEnMemoria?.let { return it }
        val guardado = prefs.getString(KEY_TOKEN, null) ?: return null
        val token = cipher.descifrar(guardado)
        if (token == null) cerrarSesion()
        tokenEnMemoria = token
        return token
    }

    val nombre: String get() = prefs.getString(KEY_NOMBRE, null).orEmpty()
    val rol: String get() = prefs.getString(KEY_ROL, null).orEmpty()
    val usuario: String get() = prefs.getString(KEY_USUARIO, null).orEmpty()

    /** La sesión es válida si hay token y su fecha de expiración (exp del JWT) no ha pasado. */
    fun haySesionValida(): Boolean {
        val token = obtenerToken() ?: return false
        val expiracion = leerExpiracion(token) ?: return true
        return System.currentTimeMillis() / 1000 < expiracion - 30
    }

    fun cerrarSesion() {
        tokenEnMemoria = null
        prefs.edit { clear() }
    }

    /** Llamado por el interceptor cuando una ruta protegida responde 401. */
    fun notificarExpiracion() {
        if (obtenerToken() == null) return
        cerrarSesion()
        _sesionExpirada.tryEmit(Unit)
    }

    private fun leerExpiracion(token: String): Long? = try {
        val payload = token.split(".")[1]
        val json = String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
        JSONObject(json).optLong("exp").takeIf { it > 0 }
    } catch (e: Exception) {
        null
    }
}
