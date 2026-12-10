package com.toscano.rancho.models

import com.google.gson.annotations.SerializedName

/**
 * Menú histórico devuelto por GET /menus.
 * El backend también envía "lunch", pero la aplicación trabaja solo con
 * desayuno, almuerzo y merienda, por lo que ese campo no se mapea.
 */
data class MenuHistorico(
    @SerializedName("fecha") val fecha: String?,
    @SerializedName("desayuno") val desayuno: String?,
    @SerializedName("almuerzo") val almuerzo: String?,
    @SerializedName("merienda") val merienda: String?,
    @SerializedName("comensales") val comensales: ComensalesResumen?
)

data class ComensalesResumen(
    @SerializedName("desayuno") val desayuno: Int?,
    @SerializedName("almuerzo") val almuerzo: Int?,
    @SerializedName("merienda") val merienda: Int?,
    @SerializedName("total_raciones") val totalRaciones: Int?
)
