package com.toscano.rancho.fragments

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.gson.Gson
import com.toscano.rancho.R
import com.toscano.rancho.activities.MainActivity
import com.toscano.rancho.activities.MenuDetalleActivity
import com.toscano.rancho.adapters.EncabezadoHistorialAdapter
import com.toscano.rancho.adapters.MenuAdapter
import com.toscano.rancho.databinding.FragmentHistorialBinding
import com.toscano.rancho.models.MenuDelDia
import com.toscano.rancho.models.MenuHistorico
import com.toscano.rancho.utils.EstadoPantalla
import com.toscano.rancho.utils.UiState
import com.toscano.rancho.utils.snackbar
import com.toscano.rancho.viewmodels.HistorialViewModel
import com.toscano.rancho.viewmodels.PedidoViewModel
import kotlinx.coroutines.launch

/** RF-03: historial de menús (GET /menus) con acceso al detalle de cada día. */
class HistorialFragment : Fragment() {

    private var _b: FragmentHistorialBinding? = null
    private val b get() = _b!!
    private val vm: HistorialViewModel by viewModels()
    private val pedidoVm: PedidoViewModel by activityViewModels()
    private val encabezado = EncabezadoHistorialAdapter()
    private lateinit var adapter: MenuAdapter
    private lateinit var estado: EstadoPantalla
    private var animado = false

    /** "Usar este menú" devuelve los tres textos desde el detalle. */
    private val abrirDetalle = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val datos = r.data ?: return@registerForActivityResult
        val nuevo = MenuDelDia(
            datos.getStringExtra(MenuDetalleActivity.RES_DESAYUNO).orEmpty(),
            datos.getStringExtra(MenuDetalleActivity.RES_ALMUERZO).orEmpty(),
            datos.getStringExtra(MenuDetalleActivity.RES_MERIENDA).orEmpty()
        )
        if (pedidoVm.menu.estaVacio()) {
            aplicarMenu(nuevo)
        } else {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.detalle_reemplazar_titulo)
                .setMessage(R.string.detalle_reemplazar_mensaje)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.reemplazar) { _, _ -> aplicarMenu(nuevo) }
                .show()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentHistorialBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = MenuAdapter { abrir(it) }
        b.listaMenus.layoutManager = LinearLayoutManager(requireContext())
        b.listaMenus.adapter = ConcatAdapter(encabezado, adapter)
        estado = EstadoPantalla(b.estado) { vm.cargar() }
        b.refrescar.setColorSchemeResources(R.color.verde_profundo)
        b.refrescar.setOnRefreshListener { vm.cargar() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.menus.collect { pintar(it) }
            }
        }
    }

    private fun pintar(s: UiState<List<MenuHistorico>>) {
        when (s) {
            is UiState.Cargando -> {
                if (!b.refrescar.isRefreshing) estado.cargando(getString(R.string.cargando))
                b.listaMenus.isVisible = false
            }
            is UiState.Exito -> {
                b.refrescar.isRefreshing = false
                if (s.data.isEmpty()) {
                    b.listaMenus.isVisible = false
                    estado.vacio(getString(R.string.historial_vacio), icono = R.drawable.ic_history)
                } else {
                    estado.ocultar()
                    b.listaMenus.isVisible = true
                    encabezado.registros = s.data.size
                    adapter.submitList(s.data)
                    if (!animado) {
                        b.listaMenus.scheduleLayoutAnimation(); animado = true
                    }
                }
            }
            is UiState.Error -> {
                b.refrescar.isRefreshing = false
                b.listaMenus.isVisible = false
                estado.error(s.error)
            }
        }
    }

    private fun abrir(menu: MenuHistorico) {
        abrirDetalle.launch(
            Intent(requireContext(), MenuDetalleActivity::class.java)
                .putExtra(MenuDetalleActivity.EXTRA_MENU, Gson().toJson(menu))
        )
        requireActivity().overridePendingTransition(R.anim.entrar_derecha, R.anim.salir_izquierda)
    }

    private fun aplicarMenu(menu: MenuDelDia) {
        pedidoVm.usarMenu(menu)
        (activity as? MainActivity)?.mostrarPedido()
        requireActivity().findViewById<View>(R.id.contenedorFragmentos)
            ?.snackbar(getString(R.string.detalle_menu_copiado))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }
}
