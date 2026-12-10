package com.toscano.rancho.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.toscano.rancho.R
import com.toscano.rancho.databinding.ItemCategoriaBinding
import com.toscano.rancho.models.CategoriaItem
import com.toscano.rancho.utils.CategoriaVisual
import com.toscano.rancho.utils.Formatos

class CategoriaAdapter(
    private val alSeleccionar: (CategoriaItem) -> Unit
) : ListAdapter<CategoriaItem, CategoriaAdapter.Holder>(Diff) {

    inner class Holder(val b: ItemCategoriaBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemCategoriaBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context
        val visual = CategoriaVisual.para(item.nombre)

        holder.b.nombre.text = Formatos.tituloLegible(item.nombre)
        val total = item.totalProductos ?: 0
        holder.b.cantidad.text = if (total == 1) ctx.getString(R.string.catalogo_producto_1)
        else ctx.getString(R.string.catalogo_productos_n, Formatos.entero(total))

        holder.b.foto.isVisible = visual.foto != null
        visual.foto?.let { holder.b.foto.setImageResource(it) }
        holder.b.iconoRespaldo.isVisible = visual.foto == null
        holder.b.iconoRespaldo.setImageResource(visual.icono)
        holder.b.tarjeta.contentDescription = "${holder.b.nombre.text}, ${holder.b.cantidad.text}"
        holder.b.tarjeta.setOnClickListener { alSeleccionar(item) }
    }

    private object Diff : DiffUtil.ItemCallback<CategoriaItem>() {
        override fun areItemsTheSame(a: CategoriaItem, b: CategoriaItem) = a.nombre == b.nombre
        override fun areContentsTheSame(a: CategoriaItem, b: CategoriaItem) = a == b
    }
}
