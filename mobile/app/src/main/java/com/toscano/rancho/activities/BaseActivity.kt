package com.toscano.rancho.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.toscano.rancho.session.SessionManager
import kotlinx.coroutines.launch

/**
 * Base de las pantallas que requieren sesión: si el backend rechaza el token,
 * se regresa al login de forma ordenada limpiando la pila de navegación.
 */
abstract class BaseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (!SessionManager.haySesionValida()) {
            irAlLogin(expirada = SessionManager.obtenerToken() != null)
            return
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                SessionManager.sesionExpirada.collect { irAlLogin(expirada = true) }
            }
        }
    }

    protected fun irAlLogin(expirada: Boolean) {
        SessionManager.cerrarSesion()
        val intent = Intent(this, LoginActivity::class.java)
            .putExtra(LoginActivity.EXTRA_SESION_EXPIRADA, expirada)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
    }

    /** true si onCreate ya redirigió al login y la subclase no debe continuar. */
    protected val redirigido: Boolean get() = isFinishing
}
