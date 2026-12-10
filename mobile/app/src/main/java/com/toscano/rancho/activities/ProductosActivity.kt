package com.toscano.rancho.activities

import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.toscano.rancho.R
import com.toscano.rancho.adapters.ProductoAdapter
import com.toscano.rancho.databinding.ActivityProductosBinding
import com.toscano.rancho.models.ProductoCatalogo
import com.toscano.rancho.utils.iconosBarraClaros
import com.toscano.rancho.utils.CategoriaVisual
import com.toscano.rancho.utils.EstadoPantalla
import com.toscano.rancho.utils.Formatos
import com.toscano.rancho.utils.UiState
import com.toscano.rancho.utils.ocultarTeclado
import com.toscano.rancho.utils.paddingBarras
import com.toscano.rancho.viewmodels.ProductosViewModel
import kotlinx.coroutines.launch

/** RF-03: productos de una categoría (RecyclerView + LinearLayoutManager) con búsqueda en la API. */
class ProductosActivity : BaseActivity() {

    private lateinit var b: ActivityProductosBinding
    private val vm: ProductosViewModel by viewModels()
    private val adapter = ProductoAdapter()
    private lateinit var estado: EstadoPantalla
    private var animado = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (redirigido) return
        b = ActivityProductosBinding.inflate(layoutInflater)
        setContentView(b.root)
        iconosBarraClaros()
        b.contenidoEncabezado.paddingBarras(arriba = true)
        b.raiz.paddingBarras(abajo = true, teclado = true)

        b.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        b.tituloCategoria.text = Formatos.tituloLegible(vm.categoria)
        CategoriaVisual.para(vm.categoria).foto?.let { b.fotoCategoria.setImageResource(it) }

        b.listaProductos.layoutManager = LinearLayoutManager(this)
        b.listaProductos.adapter = adapter
        estado = EstadoPantalla(b.estado) { vm.reintentar() }

        b.editBuscar.doAfterTextChanged { vm.buscar(it?.toString().orEmpty()) }
        b.editBuscar.setOnEditorActionListener { v, accion, _ ->
            if (accion == EditorInfo.IME_ACTION_SEARCH) {
                v.ocultarTeclado(); true
            } else false
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.productos.collect { pintar(it) }
            }
        }
    }

    private fun pintar(s: UiState<List<ProductoCatalogo>>) {
        when (s) {
            is UiState.Cargando -> {
                if (adapter.itemCount == 0) {
                    estado.cargando(getString(R.string.cargando))
                    b.conteo.text = ""
                } else {
                    b.progresoBusqueda.isVisible = true
                }
            }
            is UiState.Exito -> {
                b.progresoBusqueda.isVisible = false
                adapter.submitList(s.data) { b.listaProductos.scrollToPosition(0) }
                val n = s.data.size
                b.conteo.text = if (n == 1) getString(R.string.productos_resultado_1)
                else getString(R.string.productos_resultados_n, Formatos.entero(n))
                if (n == 0) {
                    estado.vacio(getString(R.string.productos_vacio), getString(R.string.productos_vacio_detalle))
                } else {
                    estado.ocultar()
                    if (!animado) {
                        b.listaProductos.scheduleLayoutAnimation(); animado = true
                    }
                }
            }
            is UiState.Error -> {
                b.progresoBusqueda.isVisible = false
                adapter.submitList(emptyList())
                b.conteo.text = ""
                estado.error(s.error)
            }
        }
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.entrar_izquierda, R.anim.salir_derecha)
    }
}
