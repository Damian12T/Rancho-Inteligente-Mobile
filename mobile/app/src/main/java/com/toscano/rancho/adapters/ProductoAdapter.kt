package com.toscano.rancho.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.toscano.rancho.R
import com.toscano.rancho.databinding.ItemProductoBinding
import com.toscano.rancho.models.ProductoCatalogo
import com.toscano.rancho.utils.Formatos
import java.util.Locale

class ProductoAdapter : ListAdapter<ProductoCatalogo, ProductoAdapter.Holder>(Diff) {

    inner class Holder(val b: ItemProductoBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemProductoBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val p = getItem(position)
        val ctx = holder.itemView.context
        val unidad = p.unidad?.trim().orEmpty()
        val unidadMinuscula = unidad.lowercase(Locale.getDefault())

        holder.b.especie.text = Formatos.tituloLegible(p.especie)
        holder.b.inicial.text = p.especie?.trim()?.firstOrNull()?.uppercase() ?: "·"
        holder.b.unidad.text = unidad
        holder.b.unidad.isVisible = unidad.isNotEmpty()
        holder.b.precio.text = Formatos.dolares(p.ultimoPrecio)
        holder.b.porUnidad.text = if (unidad.isNotEmpty()) ctx.getString(R.string.productos_por_unidad, unidadMinuscula)
        else ctx.getString(R.string.productos_ultimo_precio)

        val consumo = p.cantPor100Raciones
        holder.b.consumo.isVisible = consumo != null
        holder.b.iconoConsumo.isVisible = consumo != null
        holder.b.consumo.text = ctx.getString(R.string.productos_consumo, Formatos.cantidad(consumo), unidadMinuscula)

        val partes = buildList {
            p.precioPromedio?.let { add(ctx.getString(R.string.productos_promedio, Formatos.dolares(it))) }
            if (!p.ultimaFecha.isNullOrBlank()) add(ctx.getString(R.string.productos_actualizado, Formatos.fechaCorta(p.ultimaFecha)))
        }
        holder.b.detalle.isVisible = partes.isNotEmpty()
        holder.b.detalle.text = partes.joinToString("  ·  ")
    }

    private object Diff : DiffUtil.ItemCallback<ProductoCatalogo>() {
        override fun areItemsTheSame(a: ProductoCatalogo, b: ProductoCatalogo) =
            a.especie == b.especie && a.categoria == b.categoria && a.unidad == b.unidad
        override fun areContentsTheSame(a: ProductoCatalogo, b: ProductoCatalogo) = a == b
    }
}
