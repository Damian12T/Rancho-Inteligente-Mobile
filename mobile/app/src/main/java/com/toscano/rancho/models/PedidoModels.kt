package com.toscano.rancho.models

import com.google.gson.annotations.SerializedName

data class GenerarListaResponse(
    @SerializedName("comensales_detectados") val comensalesDetectados: ComensalesResumen?,
    @SerializedName("resumen_ia") val resumenIa: String?,
    @SerializedName("total_estimado") val totalEstimado: Double?,
    @SerializedName("materiales") val materiales: List<MaterialSugerido>?,
    @SerializedName("advertencias") val advertencias: List<String>?
)

data class MaterialSugerido(
    @SerializedName("categoria") val categoria: String?,
    @SerializedName("especie") val especie: String?,
    @SerializedName("unidad") val unidad: String?,
    @SerializedName("cantidad") val cantidad: Double?,
    @SerializedName("precio_unitario") val precioUnitario: Double?,
    @SerializedName("subtotal") val subtotal: Double?
)

/** Menú del día tal como lo escribe el usuario en el formulario. */
data class MenuDelDia(
    val desayuno: String = "",
    val almuerzo: String = "",
    val merienda: String = ""
) {
    fun estaVacio() = desayuno.isBlank() && almuerzo.isBlank() && merienda.isBlank()
}
