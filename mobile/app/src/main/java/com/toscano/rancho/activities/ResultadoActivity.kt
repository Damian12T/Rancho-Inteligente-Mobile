package com.toscano.rancho.activities

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.TextView
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.toscano.rancho.R
import com.toscano.rancho.adapters.MaterialAdapter
import com.toscano.rancho.databinding.ActivityResultadoBinding
import com.toscano.rancho.databinding.ViewIndicadorComidaBinding
import com.toscano.rancho.models.GenerarListaResponse
import com.toscano.rancho.utils.EstadoPantalla
import com.toscano.rancho.utils.Formatos
import com.toscano.rancho.utils.aparecer
import com.toscano.rancho.utils.paddingBarras
import com.toscano.rancho.viewmodels.ResultadoViewModel
import kotlinx.coroutines.launch
import java.util.Locale

/** RF-06: presentación de la lista de compras devuelta por el backend. */
class ResultadoActivity : BaseActivity() {

    private lateinit var b: ActivityResultadoBinding
    private val vm: ResultadoViewModel by viewModels()
    private lateinit var adapter: MaterialAdapter
    private val fechaGeneracion: String by lazy { Formatos.hoyLargo() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (redirigido) return
        val r = vm.resultado
        if (r == null) {
            finish(); return
        }
        b = ActivityResultadoBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.toolbar.paddingBarras(arriba = true)
        b.contenido.paddingBarras(abajo = true)

        b.toolbar.subtitle = getString(R.string.resultado_generado, fechaGeneracion.replaceFirstChar { it.lowercase() })
        b.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        b.toolbar.setOnMenuItemClickListener {
            if (it.itemId == R.id.accion_compartir) compartir(r)
            true
        }
        b.botonCompartir.setOnClickListener { compartir(r) }

        pintarResumen(r)
        prepararLista()

        if (savedInstanceState == null) {
            b.tarjetaPresupuesto.aparecer()
            animarTotal(r.totalEstimado)
        } else {
            b.total.text = Formatos.dolares(r.totalEstimado)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { vm.filas.collect { pintarFilas(it) } }
                launch {
                    vm.avance.collect { (hechos, total) ->
                        b.textoAvance.text = getString(R.string.resultado_avance, hechos.toString(), total.toString())
                        b.barraAvance.setProgressCompat(if (total == 0) 0 else hechos * 100 / total, true)
                    }
                }
            }
        }
    }

    private fun pintarResumen(r: GenerarListaResponse) {
        val c = r.comensalesDetectados
        b.numMateriales.text = Formatos.entero(vm.materiales.size)
        b.numRaciones.text = Formatos.entero(c?.totalRaciones)
        indicador(b.comDesayuno, R.drawable.ic_sunrise, R.string.comida_desayuno, c?.desayuno)
        indicador(b.comAlmuerzo, R.drawable.ic_restaurant, R.string.comida_almuerzo, c?.almuerzo)
        indicador(b.comMerienda, R.drawable.ic_moon, R.string.comida_merienda, c?.merienda)

        // Resumen del análisis: se muestra tal como lo entrega el backend, con opción de expandir.
        val resumen = r.resumenIa?.trim().orEmpty()
        b.tarjetaResumen.isVisible = resumen.isNotEmpty()
        b.resumenIa.text = resumen
        b.resumenIa.post {
            val recortado = (b.resumenIa.layout?.getEllipsisCount((b.resumenIa.lineCount - 1).coerceAtLeast(0)) ?: 0) > 0
            b.botonVerMas.isVisible = recortado || b.resumenIa.lineCount > 4
        }
        b.botonVerMas.setOnClickListener {
            val expandido = b.resumenIa.maxLines == Int.MAX_VALUE
            b.resumenIa.maxLines = if (expandido) 4 else Int.MAX_VALUE
            b.botonVerMas.setText(if (expandido) R.string.resultado_ver_mas else R.string.resultado_ver_menos)
            b.botonVerMas.setIconResource(if (expandido) R.drawable.ic_expand_more else R.drawable.ic_expand_less)
        }

        // Advertencias: todas, sin ocultar ninguna.
        val advertencias = r.advertencias.orEmpty().filterNotNull().map { it.trim() }.filter { it.isNotEmpty() }
        b.tarjetaAdvertencias.isVisible = advertencias.isNotEmpty()
        b.tituloAdvertencias.text = getString(R.string.resultado_advertencias) + " (${advertencias.size})"
        b.listaAdvertencias.removeAllViews()
        advertencias.forEach { texto ->
            val linea = LayoutInflater.from(this).inflate(R.layout.item_advertencia, b.listaAdvertencias, false) as TextView
            linea.text = texto
            b.listaAdvertencias.addView(linea)
        }
    }

    private fun indicador(v: ViewIndicadorComidaBinding, icono: Int, etiqueta: Int, valor: Int?) {
        v.icono.setImageResource(icono)
        v.etiqueta.setText(etiqueta)
        v.valor.text = Formatos.entero(valor)
    }

    /** El monto aparece con un conteo breve; el valor final es exactamente total_estimado. */
    private fun animarTotal(total: Double?) {
        if (total == null) {
            b.total.text = Formatos.dolares(null); return
        }
        val animador = android.animation.ValueAnimator.ofFloat(0f, 1f).setDuration(600L)
        animador.interpolator = android.view.animation.DecelerateInterpolator()
        animador.addUpdateListener {
            val f = it.animatedValue as Float
            b.total.text = if (f >= 1f) Formatos.dolares(total) else Formatos.dolares(total * f)
        }
        animador.start()
    }

    private fun prepararLista() {
        adapter = MaterialAdapter { vm.alternar(it) }
        b.listaMateriales.layoutManager = LinearLayoutManager(this)
        b.listaMateriales.adapter = adapter
        b.listaMateriales.itemAnimator?.changeDuration = 120L

        val estado = EstadoPantalla(b.estado)
        if (vm.materiales.isEmpty()) {
            estado.vacio(getString(R.string.resultado_sin_materiales), icono = R.drawable.ic_receipt)
            b.campoFiltro.isVisible = false
            b.chipsCategorias.isVisible = false
            b.barraAvance.isVisible = false
            b.textoAvance.isVisible = false
            return
        }

        // Filtros locales: solo se muestran cuando la lista es extensa.
        val extensa = vm.materiales.size > 8
        b.campoFiltro.isVisible = extensa
        b.chipsCategorias.isVisible = vm.categorias.size > 1
        b.editFiltro.setText(vm.texto)
        b.editFiltro.doAfterTextChanged { vm.filtrarTexto(it?.toString().orEmpty()) }

        b.chipsCategorias.removeAllViews()
        val todas = crearChip(getString(R.string.resultado_todas), null)
        b.chipsCategorias.addView(todas)
        vm.categorias.forEach { b.chipsCategorias.addView(crearChip(Formatos.tituloLegible(it), it)) }
        val seleccion = (0 until b.chipsCategorias.childCount)
            .map { b.chipsCategorias.getChildAt(it) as Chip }
            .firstOrNull { it.tag == vm.categoriaSeleccionada } ?: todas
        seleccion.isChecked = true
        b.chipsCategorias.setOnCheckedStateChangeListener { grupo, ids ->
            val chip = ids.firstOrNull()?.let { grupo.findViewById<Chip>(it) }
            vm.filtrarCategoria(chip?.tag as String?)
        }
    }

    private fun crearChip(texto: String, categoria: String?): Chip =
        (layoutInflater.inflate(R.layout.item_chip_filtro, b.chipsCategorias, false) as Chip).apply {
            text = texto
            tag = categoria
            id = android.view.View.generateViewId()
        }

    private fun pintarFilas(filas: List<ResultadoViewModel.Fila>) {
        adapter.submitList(filas)
        if (vm.materiales.isNotEmpty()) {
            val estado = EstadoPantalla(b.estado)
            if (filas.isEmpty()) estado.vacio(getString(R.string.resultado_sin_coincidencias)) else estado.ocultar()
        }
    }

    /** Texto plano con productos, cantidades, precios y presupuesto. Sin tokens ni fotografías. */
    private fun compartir(r: GenerarListaResponse) {
        val c = r.comensalesDetectados
        val texto = buildString {
            appendLine("LISTA DE COMPRAS — RANCHO")
            appendLine(fechaGeneracion)
            appendLine()
            appendLine(
                "Raciones: ${Formatos.entero(c?.totalRaciones)} " +
                    "(Desayuno ${Formatos.entero(c?.desayuno)} · Almuerzo ${Formatos.entero(c?.almuerzo)} · " +
                    "Merienda ${Formatos.entero(c?.merienda)})"
            )
            vm.materiales.groupBy { it.categoria?.trim().orEmpty() }.forEach { (categoria, items) ->
                appendLine()
                appendLine("[${categoria.ifBlank { "SIN CATEGORÍA" }}]")
                items.forEach { m ->
                    val unidad = m.unidad?.trim().orEmpty().lowercase(Locale.getDefault())
                    appendLine(
                        "• ${Formatos.tituloLegible(m.especie)}: ${Formatos.cantidad(m.cantidad)} $unidad " +
                            "× ${Formatos.dolares(m.precioUnitario)} = ${Formatos.dolares(m.subtotal)}"
                    )
                }
            }
            appendLine()
            append("PRESUPUESTO ESTIMADO: ${Formatos.dolares(r.totalEstimado)} USD")
        }
        val envio = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.resultado_titulo) + " — Rancho")
            .putExtra(Intent.EXTRA_TEXT, texto)
        startActivity(Intent.createChooser(envio, getString(R.string.resultado_compartir_selector)))
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.entrar_izquierda, R.anim.salir_derecha)
    }

    companion object {
        const val EXTRA_RESULTADO = ResultadoViewModel.EXTRA_RESULTADO
    }
}
