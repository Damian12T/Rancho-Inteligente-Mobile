package com.toscano.rancho.activities

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.toscano.rancho.BuildConfig
import com.toscano.rancho.R
import com.toscano.rancho.camera.ImageProcessor
import com.toscano.rancho.databinding.ActivityMainBinding
import com.toscano.rancho.databinding.DialogEstadoServidorBinding
import com.toscano.rancho.fragments.CatalogoFragment
import com.toscano.rancho.fragments.HistorialFragment
import com.toscano.rancho.fragments.PedidoFragment
import com.toscano.rancho.network.ApiResult
import com.toscano.rancho.repository.RanchoRepository
import com.toscano.rancho.session.SessionManager
import com.toscano.rancho.utils.mensaje
import com.toscano.rancho.utils.paddingBarras
import com.toscano.rancho.viewmodels.PedidoViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** RF-02: contenedor principal con barra superior, menú de opciones y navegación inferior. */
class MainActivity : BaseActivity() {

    private lateinit var b: ActivityMainBinding
    private val pedidoVm: PedidoViewModel by viewModels()
    private var consultaServidor: Job? = null

    private val volverAlCatalogo = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            b.navegacion.selectedItemId = R.id.nav_catalogo
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (redirigido) return
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        // Inicio limpio (sin estado que restaurar): ninguna foto temporal anterior pertenece al pedido.
        if (savedInstanceState == null) ImageProcessor.limpiarTemporales(this)

        b.barraSuperior.paddingBarras(arriba = true)
        b.barraInferior.paddingBarras(abajo = true)

        // Primer elemento del menú: nombre completo del usuario autenticado.
        b.toolbar.menu.findItem(R.id.accion_usuario)?.title =
            SessionManager.nombre.ifBlank { SessionManager.usuario }

        b.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.accion_estado_servidor -> mostrarEstadoServidor()
                R.id.accion_acerca_de -> mostrarAcercaDe()
                R.id.accion_cerrar_sesion -> confirmarCierreSesion()
            }
            true
        }

        b.navegacion.setOnItemSelectedListener { item ->
            mostrarSeccion(item.itemId)
            true
        }
        b.navegacion.setOnItemReselectedListener { }
        b.botonPedido.setOnClickListener { mostrarPedido() }
        onBackPressedDispatcher.addCallback(this, volverAlCatalogo)

        // Al recrear la actividad (rotación, cambio de tema) se vuelve a la sección que estaba abierta.
        val inicial = savedInstanceState?.getInt(KEY_SECCION, R.id.nav_catalogo) ?: R.id.nav_catalogo
        b.navegacion.menu.findItem(inicial)?.isChecked = true
        mostrarSeccion(inicial)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::b.isInitialized) outState.putInt(KEY_SECCION, b.navegacion.selectedItemId)
    }

    fun mostrarPedido() {
        b.navegacion.selectedItemId = R.id.nav_pedido
    }

    /** Las secciones se muestran y ocultan para conservar su estado (lista, búsqueda, formulario). */
    private fun mostrarSeccion(id: Int) {
        val tag = when (id) {
            R.id.nav_pedido -> TAG_PEDIDO
            R.id.nav_historial -> TAG_HISTORIAL
            else -> TAG_CATALOGO
        }
        val fm = supportFragmentManager
        val tx = fm.beginTransaction().setReorderingAllowed(true)
            .setCustomAnimations(R.anim.entrar_suave, 0)
        listOf(TAG_CATALOGO, TAG_PEDIDO, TAG_HISTORIAL).forEach { t ->
            val existente = fm.findFragmentByTag(t)
            if (t == tag) {
                if (existente == null) tx.add(R.id.contenedorFragmentos, crearFragmento(t), t)
                else tx.show(existente)
            } else if (existente != null && !existente.isHidden) {
                tx.hide(existente)
            }
        }
        tx.commitNow()

        b.tituloSeccion.text = getString(
            when (tag) {
                TAG_PEDIDO -> R.string.nav_pedido
                TAG_HISTORIAL -> R.string.nav_historial
                else -> R.string.nav_catalogo
            }
        )
        val activo = tag == TAG_PEDIDO
        b.anilloPedido.background = ContextCompat.getDrawable(
            this, if (activo) R.drawable.bg_anillo_pedido_activo else R.drawable.bg_anillo_pedido
        )
        b.anilloPedido.animate().scaleX(if (activo) 1.06f else 1f).scaleY(if (activo) 1.06f else 1f)
            .setDuration(180L).start()
        volverAlCatalogo.isEnabled = tag != TAG_CATALOGO
    }

    private fun crearFragmento(tag: String): Fragment = when (tag) {
        TAG_PEDIDO -> PedidoFragment()
        TAG_HISTORIAL -> HistorialFragment()
        else -> CatalogoFragment()
    }

    private fun mostrarEstadoServidor() {
        val vista = DialogEstadoServidorBinding.inflate(layoutInflater)
        val dialogo: AlertDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.menu_estado_servidor)
            .setIcon(R.drawable.ic_dns)
            .setView(vista.root)
            .setPositiveButton(R.string.cerrar, null)
            .setOnDismissListener { consultaServidor?.cancel() }
            .show()

        consultaServidor?.cancel()
        consultaServidor = lifecycleScope.launch {
            val inicio = SystemClock.elapsedRealtime()
            val resultado = RanchoRepository().health()
            val ms = SystemClock.elapsedRealtime() - inicio
            if (!dialogo.isShowing) return@launch
            vista.filaCargando.isVisible = false
            vista.bloqueResultado.isVisible = true
            when (resultado) {
                is ApiResult.Exito -> {
                    val datos = resultado.data
                    val enLinea = datos["status"].equals("ok", ignoreCase = true)
                    vista.textoEstadoServidor.text = getString(
                        if (enLinea) R.string.servidor_en_linea else R.string.servidor_sin_respuesta
                    )
                    vista.puntoEstado.background.setTint(
                        getColor(if (enLinea) R.color.exito else R.color.advertencia)
                    )
                    val etiquetas = linkedMapOf(
                        "status" to "Estado",
                        "version" to "Versión",
                        "catalogo_items" to "Productos en catálogo",
                        "menus_historicos" to "Menús históricos"
                    )
                    val lineas = etiquetas.mapNotNull { (clave, etiqueta) ->
                        datos[clave]?.let { "$etiqueta: $it" }
                    } + "Tiempo de respuesta: $ms ms"
                    vista.detalleServidor.text = lineas.joinToString("\n")
                }
                is ApiResult.Fallo -> {
                    vista.textoEstadoServidor.text = getString(R.string.servidor_sin_respuesta)
                    vista.puntoEstado.background.setTint(getColor(R.color.error))
                    vista.detalleServidor.text = resultado.error.mensaje(this@MainActivity)
                }
            }
        }
    }

    private fun mostrarAcercaDe() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.menu_acerca_de)
            .setIcon(R.drawable.ic_rancho_logo)
            .setMessage(getString(R.string.acerca_de_mensaje, BuildConfig.VERSION_NAME))
            .setPositiveButton(R.string.cerrar, null)
            .show()
    }

    private fun confirmarCierreSesion() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.cerrar_sesion_titulo)
            .setMessage(R.string.cerrar_sesion_mensaje)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.menu_cerrar_sesion) { _, _ ->
                pedidoVm.limpiarTodo()
                irAlLogin(expirada = false)
            }
            .show()
    }

    companion object {
        private const val TAG_CATALOGO = "catalogo"
        private const val TAG_PEDIDO = "pedido"
        private const val TAG_HISTORIAL = "historial"
        private const val KEY_SECCION = "seccion"
    }
}
