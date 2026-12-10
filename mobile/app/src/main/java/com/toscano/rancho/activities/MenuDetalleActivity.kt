package com.toscano.rancho.activities

import android.content.Intent
import android.os.Bundle
import com.google.gson.Gson
import com.toscano.rancho.R
import com.toscano.rancho.databinding.ActivityMenuDetalleBinding
import com.toscano.rancho.databinding.ViewKpiComidaBinding
import com.toscano.rancho.databinding.ViewSeccionComidaBinding
import com.toscano.rancho.models.MenuHistorico
import com.toscano.rancho.utils.iconosBarraClaros
import com.toscano.rancho.utils.Formatos
import com.toscano.rancho.utils.Formatos.capitalizar
import com.toscano.rancho.utils.aparecer
import com.toscano.rancho.utils.paddingBarras

/** Detalle de un menú histórico: desayuno, almuerzo, merienda y comensales. */
class MenuDetalleActivity : BaseActivity() {

    private lateinit var b: ActivityMenuDetalleBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (redirigido) return
        val menu = try {
            Gson().fromJson(intent.getStringExtra(EXTRA_MENU), MenuHistorico::class.java)
        } catch (e: Exception) {
            null
        }
        if (menu == null) {
            finish(); return
        }
        b = ActivityMenuDetalleBinding.inflate(layoutInflater)
        setContentView(b.root)
        iconosBarraClaros()
        b.encabezado.paddingBarras(arriba = true)
        b.barraAccion.paddingBarras(abajo = true)
        b.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        b.fecha.text = Formatos.fechaLarga(menu.fecha).capitalizar()
        val c = menu.comensales
        kpi(b.kpiDesayuno, R.string.comida_desayuno, c?.desayuno)
        kpi(b.kpiAlmuerzo, R.string.comida_almuerzo, c?.almuerzo)
        kpi(b.kpiMerienda, R.string.comida_merienda, c?.merienda)
        kpi(b.kpiTotal, R.string.total, c?.totalRaciones)

        seccion(b.seccionDesayuno, R.drawable.ic_sunrise, R.string.comida_desayuno, menu.desayuno, c?.desayuno)
        seccion(b.seccionAlmuerzo, R.drawable.ic_restaurant, R.string.comida_almuerzo, menu.almuerzo, c?.almuerzo)
        seccion(b.seccionMerienda, R.drawable.ic_moon, R.string.comida_merienda, menu.merienda, c?.merienda)
        if (savedInstanceState == null) b.secciones.aparecer()

        b.botonUsar.setOnClickListener {
            setResult(
                RESULT_OK,
                Intent()
                    .putExtra(RES_DESAYUNO, Formatos.menuEnLineas(menu.desayuno))
                    .putExtra(RES_ALMUERZO, Formatos.menuEnLineas(menu.almuerzo))
                    .putExtra(RES_MERIENDA, Formatos.menuEnLineas(menu.merienda))
            )
            finish()
        }
    }

    private fun kpi(v: ViewKpiComidaBinding, etiqueta: Int, valor: Int?) {
        v.etiqueta.setText(etiqueta)
        v.valor.text = Formatos.entero(valor)
    }

    private fun seccion(v: ViewSeccionComidaBinding, icono: Int, titulo: Int, texto: String?, comensales: Int?) {
        v.icono.setImageResource(icono)
        v.titulo.setText(titulo)
        v.comensales.text = getString(R.string.detalle_comensales, Formatos.entero(comensales))
        val lineas = Formatos.menuEnLineas(texto)
        v.contenido.text = lineas.ifBlank { getString(R.string.detalle_sin_contenido) }
        v.contenido.setTextColor(getColor(if (lineas.isBlank()) R.color.gris_secundario else R.color.grafito))
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.entrar_izquierda, R.anim.salir_derecha)
    }

    companion object {
        const val EXTRA_MENU = "menu"
        const val RES_DESAYUNO = "desayuno"
        const val RES_ALMUERZO = "almuerzo"
        const val RES_MERIENDA = "merienda"
    }
}
