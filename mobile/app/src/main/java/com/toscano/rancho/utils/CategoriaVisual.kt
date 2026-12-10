package com.toscano.rancho.utils

import androidx.annotation.DrawableRes
import com.toscano.rancho.R
import java.text.Normalizer

/**
 * Recursos locales para las categorías que entrega el backend.
 * La API no envía imágenes, por eso se usan fotografías locales con licencia libre (CC0).
 * Una categoría desconocida usa un icono de respaldo en lugar de una foto.
 */
object CategoriaVisual {

    data class Visual(@DrawableRes val foto: Int?, @DrawableRes val icono: Int)

    fun para(nombre: String?): Visual {
        val clave = normalizar(nombre)
        return when {
            "VERDURA" in clave || "HORTALIZA" in clave -> Visual(R.drawable.photo_cat_verduras, R.drawable.ic_restaurant)
            "TERCENA" in clave || "CARNE" in clave -> Visual(R.drawable.photo_cat_tercena, R.drawable.ic_restaurant)
            "BODEGA" in clave || "BARRACA" in clave -> Visual(R.drawable.photo_cat_bodega, R.drawable.ic_inventory)
            "BEBIDA" in clave || "AGUA" in clave -> Visual(R.drawable.photo_cat_bebidas, R.drawable.ic_local_drink)
            "PAN" in clave -> Visual(R.drawable.photo_cat_panaderia, R.drawable.ic_restaurant)
            "GAS" in clave || "VARIOS" in clave -> Visual(R.drawable.photo_cat_gas, R.drawable.ic_inventory)
            else -> Visual(null, R.drawable.ic_inventory)
        }
    }

    private fun normalizar(texto: String?): String =
        Normalizer.normalize(texto.orEmpty(), Normalizer.Form.NFD)
            .replace("\\p{M}".toRegex(), "")
            .uppercase()
}
