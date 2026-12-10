package com.toscano.rancho.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.toscano.rancho.R
import com.toscano.rancho.activities.MainActivity
import com.toscano.rancho.activities.ProductosActivity
import com.toscano.rancho.adapters.CategoriaAdapter
import com.toscano.rancho.databinding.FragmentCatalogoBinding
import com.toscano.rancho.session.SessionManager
import com.toscano.rancho.utils.EstadoPantalla
import com.toscano.rancho.utils.Formatos
import com.toscano.rancho.utils.UiState
import com.toscano.rancho.viewmodels.CatalogoViewModel
import com.toscano.rancho.viewmodels.ProductosViewModel
import kotlinx.coroutines.launch

/** RF-03: pantalla principal del catálogo con la cuadrícula de categorías (GridLayoutManager). */
class CatalogoFragment : Fragment() {

    private var _b: FragmentCatalogoBinding? = null
    private val b get() = _b!!
    private val vm: CatalogoViewModel by viewModels()
    private lateinit var adapter: CategoriaAdapter
    private lateinit var estado: EstadoPantalla
    private var animado = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentCatalogoBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        b.fechaHoy.text = Formatos.hoyLargo()
        // Saludo breve con el primer nombre; el nombre completo aparece en el menú de usuario.
        val nombre = SessionManager.nombre.ifBlank { SessionManager.usuario }
        b.saludo.text = getString(R.string.catalogo_saludo, nombre.trim().substringBefore(' '))
        b.rol.text = SessionManager.rol
        b.rol.isVisible = SessionManager.rol.isNotBlank()

        adapter = CategoriaAdapter { categoria ->
            startActivity(
                Intent(requireContext(), ProductosActivity::class.java)
                    .putExtra(ProductosViewModel.EXTRA_CATEGORIA, categoria.nombre)
            )
            requireActivity().overridePendingTransition(R.anim.entrar_derecha, R.anim.salir_izquierda)
        }
        b.gridCategorias.layoutManager = GridLayoutManager(requireContext(), 2)
        b.gridCategorias.adapter = adapter

        estado = EstadoPantalla(b.estado) { vm.cargar() }
        b.refrescar.setColorSchemeResources(R.color.verde_profundo)
        b.refrescar.setOnRefreshListener { vm.cargar() }

        val abrirPedido = View.OnClickListener { (activity as? MainActivity)?.mostrarPedido() }
        b.tarjetaPedido.setOnClickListener(abrirPedido)
        b.botonComenzar.setOnClickListener(abrirPedido)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.categorias.collect { pintar(it) }
            }
        }
    }

    private fun pintar(s: UiState<List<com.toscano.rancho.models.CategoriaItem>>) {
        when (s) {
            is UiState.Cargando -> {
                if (!b.refrescar.isRefreshing) estado.cargando(getString(R.string.cargando))
                b.gridCategorias.isVisible = false
                b.totalCategorias.isVisible = false
            }
            is UiState.Exito -> {
                b.refrescar.isRefreshing = false
                if (s.data.isEmpty()) {
                    estado.vacio(getString(R.string.catalogo_sin_categorias), icono = R.drawable.ic_inventory)
                    b.gridCategorias.isVisible = false
                } else {
                    estado.ocultar()
                    b.gridCategorias.isVisible = true
                    adapter.submitList(s.data)
                    if (!animado) {
                        b.gridCategorias.scheduleLayoutAnimation(); animado = true
                    }
                    val total = s.data.sumOf { it.totalProductos ?: 0 }
                    b.totalCategorias.text = getString(R.string.catalogo_productos_n, Formatos.entero(total))
                    b.totalCategorias.isVisible = true
                }
            }
            is UiState.Error -> {
                b.refrescar.isRefreshing = false
                b.gridCategorias.isVisible = false
                b.totalCategorias.isVisible = false
                estado.error(s.error)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }
}
