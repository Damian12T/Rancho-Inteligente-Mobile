package com.toscano.rancho.models

import com.google.gson.annotations.SerializedName

data class CategoriaItem(
    @SerializedName("nombre") val nombre: String?,
    @SerializedName("total_productos") val totalProductos: Int?
)

data class ProductoCatalogo(
    @SerializedName("categoria") val categoria: String?,
    @SerializedName("especie") val especie: String?,
    @SerializedName("unidad") val unidad: String?,
    @SerializedName("ultimo_precio") val ultimoPrecio: Double?,
    @SerializedName("precio_promedio") val precioPromedio: Double?,
    @SerializedName("cant_por_100_raciones") val cantPor100Raciones: Double?,
    @SerializedName("ultima_fecha") val ultimaFecha: String?
)
