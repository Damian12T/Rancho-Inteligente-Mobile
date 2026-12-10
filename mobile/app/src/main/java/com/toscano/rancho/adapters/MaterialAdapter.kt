package com.toscano.rancho.adapters

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.toscano.rancho.R
import com.toscano.rancho.databinding.ItemMaterialBinding
import com.toscano.rancho.databinding.ItemMaterialCategoriaBinding
import com.toscano.rancho.utils.CategoriaVisual
import com.toscano.rancho.utils.Formatos
import com.toscano.rancho.viewmodels.ResultadoViewModel.Fila
import java.util.Locale

/** Lista de materiales agrupada por categoría; tocar una fila la marca como adquirida. */
class MaterialAdapter(
    private val alAlternar: (Int) -> Unit
) : ListAdapter<Fila, RecyclerView.ViewHolder>(Diff) {

    class EncabezadoHolder(val b: ItemMaterialCategoriaBinding) : RecyclerView.ViewHolder(b.root)
    class ItemHolder(val b: ItemMaterialBinding) : RecyclerView.ViewHolder(b.root)

    override fun getItemViewType(position: Int) = if (getItem(position) is Fila.Encabezado) TIPO_ENCABEZADO else TIPO_ITEM

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TIPO_ENCABEZADO) {
            EncabezadoHolder(ItemMaterialCategoriaBinding.inflate(inflater, parent, false))
        } else {
            ItemHolder(ItemMaterialBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val fila = getItem(position)) {
            is Fila.Encabezado -> (holder as EncabezadoHolder).b.apply {
                nombre.text = fila.categoria.ifBlank { "—" }
                cantidad.text = fila.cantidad.toString()
                icono.setImageResource(CategoriaVisual.para(fila.categoria).icono)
            }
            is Fila.Item -> (holder as ItemHolder).b.apply {
                val m = fila.material
                val ctx = root.context
                val unidad = m.unidad?.trim().orEmpty().lowercase(Locale.getDefault())
                especie.text = Formatos.tituloLegible(m.especie)
                cantidad.text = Formatos.cantidad(m.cantidad)
                this.unidad.text = unidad
                precioUnitario.text = ctx.getString(R.string.resultado_precio_unitario, Formatos.dolares(m.precioUnitario), unidad)
                subtotal.text = Formatos.dolares(m.subtotal)

                check.isChecked = fila.adquirido
                especie.paintFlags = if (fila.adquirido) especie.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                else especie.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                val alfa = if (fila.adquirido) 0.5f else 1f
                bloqueTexto.alpha = alfa
                bloqueValores.alpha = alfa
                tarjeta.setCardBackgroundColor(ctx.getColor(if (fila.adquirido) R.color.verde_salvia_suave else R.color.blanco))
                tarjeta.contentDescription = "${especie.text}, ${cantidad.text} $unidad, ${subtotal.text}"
                tarjeta.setOnClickListener { alAlternar(fila.indice) }
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<Fila>() {
        override fun areItemsTheSame(a: Fila, b: Fila) = when {
            a is Fila.Encabezado && b is Fila.Encabezado -> a.categoria == b.categoria
            a is Fila.Item && b is Fila.Item -> a.indice == b.indice
            else -> false
        }
        override fun areContentsTheSame(a: Fila, b: Fila) = a == b
    }

    companion object {
        private const val TIPO_ENCABEZADO = 0
        private const val TIPO_ITEM = 1
    }
}
