package com.toscano.rancho.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.toscano.rancho.R
import com.toscano.rancho.databinding.ItemHistorialEncabezadoBinding
import com.toscano.rancho.databinding.ItemMenuBinding
import com.toscano.rancho.databinding.ViewLineaComidaBinding
import com.toscano.rancho.models.MenuHistorico
import com.toscano.rancho.utils.Formatos
import com.toscano.rancho.utils.Formatos.capitalizar

class MenuAdapter(
    private val alSeleccionar: (MenuHistorico) -> Unit
) : ListAdapter<MenuHistorico, MenuAdapter.Holder>(Diff) {

    inner class Holder(val b: ItemMenuBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemMenuBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val m = getItem(position)
        val ctx = holder.itemView.context
        holder.b.dia.text = Formatos.diaDelMes(m.fecha)
        holder.b.mes.text = Formatos.mesAbreviado(m.fecha)
        holder.b.diaSemana.text = Formatos.diaSemana(m.fecha).capitalizar()
        val total = m.comensales?.totalRaciones
        holder.b.raciones.isVisible = total != null
        holder.b.raciones.text = ctx.getString(R.string.historial_raciones, Formatos.entero(total))

        linea(holder.b.lineaDesayuno, R.drawable.ic_sunrise, m.desayuno)
        linea(holder.b.lineaAlmuerzo, R.drawable.ic_restaurant, m.almuerzo)
        linea(holder.b.lineaMerienda, R.drawable.ic_moon, m.merienda)

        holder.b.tarjeta.setOnClickListener { alSeleccionar(m) }
    }

    private fun linea(b: ViewLineaComidaBinding, icono: Int, texto: String?) {
        b.root.isVisible = !texto.isNullOrBlank()
        b.icono.setImageResource(icono)
        b.texto.text = Formatos.resumenComida(texto)
    }

    private object Diff : DiffUtil.ItemCallback<MenuHistorico>() {
        override fun areItemsTheSame(a: MenuHistorico, b: MenuHistorico) = a.fecha == b.fecha
        override fun areContentsTheSame(a: MenuHistorico, b: MenuHistorico) = a == b
    }
}

/** Encabezado de la lista de historial (título y número real de registros). */
class EncabezadoHistorialAdapter : RecyclerView.Adapter<EncabezadoHistorialAdapter.Holder>() {

    class Holder(val b: ItemHistorialEncabezadoBinding) : RecyclerView.ViewHolder(b.root)

    var registros: Int? = null
        set(value) {
            field = value; notifyItemChanged(0)
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemHistorialEncabezadoBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = 1

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val ctx = holder.itemView.context
        val base = ctx.getString(R.string.historial_subtitulo)
        holder.b.subtitulo.text = registros?.let {
            base + "  ·  " + ctx.getString(R.string.historial_n_registros, Formatos.entero(it))
        } ?: base
    }
}
