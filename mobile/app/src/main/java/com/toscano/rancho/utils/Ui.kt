package com.toscano.rancho.utils

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import com.google.android.material.snackbar.Snackbar
import com.toscano.rancho.R
import com.toscano.rancho.network.ApiError

/** Mensaje comprensible para cada tipo de error; nunca se muestran trazas técnicas. */
fun ApiError.mensaje(context: Context): String = when (this) {
    ApiError.SinConexion -> context.getString(R.string.error_conexion)
    ApiError.TiempoAgotado -> context.getString(R.string.error_tiempo)
    ApiError.NoAutorizado -> context.getString(R.string.error_no_autorizado)
    ApiError.Prohibido -> context.getString(R.string.error_prohibido)
    is ApiError.SolicitudInvalida -> detalle?.takeIf { it.isNotBlank() } ?: context.getString(R.string.error_solicitud)
    ApiError.DatosNoValidos -> context.getString(R.string.error_validacion)
    is ApiError.Servidor -> context.getString(R.string.error_servidor, codigo)
    ApiError.RespuestaVacia -> context.getString(R.string.error_vacio)
    ApiError.RespuestaIlegible -> context.getString(R.string.error_formato)
    is ApiError.Desconocido -> context.getString(R.string.error_desconocido)
}

fun ApiError.detalle(context: Context): String? = when (this) {
    ApiError.SinConexion -> context.getString(R.string.error_conexion_detalle)
    ApiError.TiempoAgotado -> context.getString(R.string.error_tiempo_detalle)
    else -> null
}

fun ApiError.icono(): Int = when (this) {
    ApiError.SinConexion, ApiError.TiempoAgotado -> R.drawable.ic_cloud_off
    else -> R.drawable.ic_warning
}

fun View.snackbar(mensaje: String, accion: String? = null, alPulsar: (() -> Unit)? = null) {
    val snack = Snackbar.make(this, mensaje, if (accion != null) Snackbar.LENGTH_LONG else Snackbar.LENGTH_SHORT)
    if (accion != null && alPulsar != null) snack.setAction(accion) { alPulsar() }
    // En la pantalla principal el mensaje aparece sobre la barra de navegación, sin taparla.
    rootView.findViewById<View>(com.toscano.rancho.R.id.anilloPedido)?.takeIf { it.isShown }?.let { snack.anchorView = it }
    snack.show()
}

fun View.ocultarTeclado() {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    imm.hideSoftInputFromWindow(windowToken, 0)
}

/** Agrega como padding los márgenes de las barras del sistema (edge-to-edge). */
fun View.paddingBarras(arriba: Boolean = false, abajo: Boolean = false, teclado: Boolean = false) {
    val inicialArriba = paddingTop
    val inicialAbajo = paddingBottom
    val inicialIzquierda = paddingLeft
    val inicialDerecha = paddingRight
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
        val inferior = if (teclado) maxOf(barras.bottom, ime.bottom) else barras.bottom
        v.updatePadding(
            left = inicialIzquierda + barras.left,
            right = inicialDerecha + barras.right,
            top = if (arriba) inicialArriba + barras.top else inicialArriba,
            bottom = if (abajo) inicialAbajo + inferior else inicialAbajo
        )
        insets
    }
}

/** Igual que [paddingBarras] pero usando margen inferior (útil para vistas flotantes). */
fun View.margenInferiorBarras(extra: Int = 0) {
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        v.updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = barras.bottom + extra }
        insets
    }
}

/** Aparición suave y discreta de un bloque de contenido. */
fun View.aparecer(retraso: Long = 0L) {
    alpha = 0f
    translationY = resources.getDimension(R.dimen.space_3)
    visibility = View.VISIBLE
    animate().alpha(1f).translationY(0f).setStartDelay(retraso).setDuration(260L).start()
}

/** Íconos claros en la barra de estado, para pantallas con encabezado oscuro. */
fun android.app.Activity.iconosBarraClaros() {
    androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
}
