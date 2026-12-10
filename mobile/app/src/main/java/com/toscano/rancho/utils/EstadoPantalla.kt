package com.toscano.rancho.utils

import android.view.View
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import com.toscano.rancho.R
import com.toscano.rancho.databinding.ViewEstadoBinding
import com.toscano.rancho.network.ApiError

/** Controla el componente view_estado.xml con un estilo único en todas las pantallas. */
class EstadoPantalla(private val b: ViewEstadoBinding, private val alReintentar: (() -> Unit)? = null) {

    private val context get() = b.root.context

    fun cargando(mensaje: String? = null) {
        b.root.isVisible = true
        b.progresoEstado.isVisible = true
        b.marcoIconoEstado.isVisible = false
        b.tituloEstado.isVisible = mensaje != null
        b.tituloEstado.text = mensaje
        b.mensajeEstado.isVisible = false
        b.botonEstado.isVisible = false
    }

    fun vacio(titulo: String, mensaje: String? = null, @DrawableRes icono: Int = R.drawable.ic_search) {
        mostrar(icono, titulo, mensaje, conBoton = false)
    }

    fun error(error: ApiError) {
        mostrar(error.icono(), error.mensaje(context), error.detalle(context), conBoton = alReintentar != null)
    }

    fun ocultar() {
        b.root.isVisible = false
    }

    private fun mostrar(@DrawableRes icono: Int, titulo: String, mensaje: String?, conBoton: Boolean) {
        b.root.isVisible = true
        b.progresoEstado.isVisible = false
        b.marcoIconoEstado.isVisible = true
        b.iconoEstado.setImageResource(icono)
        b.tituloEstado.isVisible = true
        b.tituloEstado.text = titulo
        b.mensajeEstado.isVisible = !mensaje.isNullOrBlank()
        b.mensajeEstado.text = mensaje
        b.botonEstado.isVisible = conBoton
        b.botonEstado.setOnClickListener { alReintentar?.invoke() }
        b.root.alpha = 0f
        b.root.animate().alpha(1f).setDuration(200L).start()
    }

    val visible: Boolean get() = b.root.visibility == View.VISIBLE
}
