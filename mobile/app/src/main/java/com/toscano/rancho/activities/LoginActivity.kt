package com.toscano.rancho.activities

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.progressindicator.CircularProgressIndicatorSpec
import com.google.android.material.progressindicator.IndeterminateDrawable
import com.toscano.rancho.R
import com.toscano.rancho.databinding.ActivityLoginBinding
import com.toscano.rancho.session.SessionManager
import com.toscano.rancho.utils.aparecer
import com.toscano.rancho.utils.mensaje
import com.toscano.rancho.utils.ocultarTeclado
import com.toscano.rancho.utils.iconosBarraClaros
import com.toscano.rancho.utils.paddingBarras
import com.toscano.rancho.viewmodels.LoginViewModel
import kotlinx.coroutines.launch

/** RF-01: inicio de sesión contra POST /api/v1/auth/login. */
class LoginActivity : AppCompatActivity() {

    private lateinit var b: ActivityLoginBinding
    private val vm: LoginViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (SessionManager.haySesionValida()) {
            abrirPrincipal()
            return
        }
        val expirada = intent.getBooleanExtra(EXTRA_SESION_EXPIRADA, false) || SessionManager.obtenerToken() != null
        SessionManager.cerrarSesion()

        b = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.formulario.paddingBarras(abajo = true, teclado = true)
        iconosBarraClaros()

        b.editContrasena.setOnEditorActionListener { _, accion, _ ->
            if (accion == EditorInfo.IME_ACTION_DONE) {
                enviar(); true
            } else false
        }
        b.botonIngresar.setOnClickListener { enviar() }
        b.editUsuario.doAfterTextChanged { b.campoUsuario.error = null; vm.limpiarError() }
        b.editContrasena.doAfterTextChanged { b.campoContrasena.error = null; vm.limpiarError() }

        if (savedInstanceState == null) {
            b.marcaLogin.aparecer()
            b.formulario.aparecer(120)
            if (expirada) mostrarError(getString(R.string.login_sesion_expirada))
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.estado.collect { pintar(it) }
            }
        }
    }

    private fun enviar() {
        val usuario = b.editUsuario.text?.toString().orEmpty()
        val contrasena = b.editContrasena.text?.toString().orEmpty()
        var valido = true
        if (usuario.isBlank()) {
            b.campoUsuario.error = getString(R.string.login_usuario_vacio); valido = false
        }
        if (contrasena.isEmpty()) {
            b.campoContrasena.error = getString(R.string.login_contrasena_vacia); valido = false
        }
        if (!valido) return
        b.root.ocultarTeclado()
        vm.iniciarSesion(usuario, contrasena)
    }

    private fun pintar(estado: LoginViewModel.Estado) {
        val cargando = estado is LoginViewModel.Estado.Cargando
        b.botonIngresar.isEnabled = !cargando
        b.editUsuario.isEnabled = !cargando
        b.editContrasena.isEnabled = !cargando
        b.textoEspera.visibility = if (cargando) android.view.View.VISIBLE else android.view.View.INVISIBLE
        if (cargando) {
            val spec = CircularProgressIndicatorSpec(this, null, 0, R.style.Rancho_Progress).apply {
                indicatorColors = intArrayOf(getColor(R.color.marfil))
                trackColor = android.graphics.Color.TRANSPARENT
                indicatorSize = resources.getDimensionPixelSize(R.dimen.space_5)
                trackThickness = resources.getDimensionPixelSize(R.dimen.space_1) / 2
            }
            b.botonIngresar.icon = IndeterminateDrawable.createCircularDrawable(this, spec)
            b.botonIngresar.text = getString(R.string.login_verificando)
        } else {
            b.botonIngresar.icon = null
            b.botonIngresar.text = getString(R.string.login_boton)
        }

        when (estado) {
            is LoginViewModel.Estado.CredencialesIncorrectas ->
                mostrarError(getString(R.string.login_credenciales_incorrectas))
            is LoginViewModel.Estado.Error -> mostrarError(estado.error.mensaje(this))
            is LoginViewModel.Estado.Exito -> abrirPrincipal()
            is LoginViewModel.Estado.Inactivo -> if (b.textoError.text != getString(R.string.login_sesion_expirada)) {
                b.bannerError.isVisible = false
            }
            else -> Unit
        }
    }

    private fun mostrarError(texto: String) {
        b.textoError.text = texto
        if (!b.bannerError.isVisible) b.bannerError.aparecer()
    }

    private fun abrirPrincipal() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        overridePendingTransition(R.anim.entrar_suave, R.anim.salir_suave)
        finish()
    }

    companion object {
        const val EXTRA_SESION_EXPIRADA = "sesion_expirada"
    }
}
