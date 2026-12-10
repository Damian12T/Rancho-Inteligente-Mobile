package com.toscano.rancho.utils

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Formatos de presentación: dólares estadounidenses con dos decimales y fechas en español. */
object Formatos {

    private val simbolos = DecimalFormatSymbols(Locale.US)
    private val moneda = DecimalFormat("#,##0.00", simbolos)
    private val cantidad = DecimalFormat("#,##0.##", simbolos)
    private val entero = DecimalFormat("#,##0", simbolos)
    private val espanol = Locale.forLanguageTag("es-EC")

    fun dolares(valor: Double?): String = if (valor == null) "—" else "$" + moneda.format(valor)

    fun cantidad(valor: Double?): String = if (valor == null) "—" else cantidad.format(valor)

    fun entero(valor: Int?): String = if (valor == null) "—" else entero.format(valor)

    /** "2026-03-31" → "martes, 31 de marzo de 2026". Si no se puede interpretar, se muestra tal cual. */
    fun fechaLarga(iso: String?): String = convertir(iso, "EEEE, d 'de' MMMM 'de' yyyy")

    /** "2026-03-31" → "31 mar 2026" */
    fun fechaCorta(iso: String?): String = convertir(iso, "d MMM yyyy")

    fun diaDelMes(iso: String?): String = convertir(iso, "dd")

    fun mesAbreviado(iso: String?): String = convertir(iso, "MMM").uppercase(espanol).trimEnd('.')

    fun diaSemana(iso: String?): String = convertir(iso, "EEEE")

    fun hoyLargo(): String = SimpleDateFormat("EEEE, d 'de' MMMM", espanol).format(Date()).capitalizar()

    private fun convertir(iso: String?, patron: String): String {
        if (iso.isNullOrBlank()) return "—"
        return try {
            val entrada = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val fecha = entrada.parse(iso.take(10)) ?: return iso
            SimpleDateFormat(patron, espanol).format(fecha)
        } catch (e: Exception) {
            iso
        }
    }

    fun String.capitalizar(): String = replaceFirstChar { if (it.isLowerCase()) it.titlecase(espanol) else it.toString() }

    /** Convierte un texto en mayúsculas del backend a una forma más legible. */
    fun tituloLegible(texto: String?): String {
        if (texto.isNullOrBlank()) return "—"
        return texto.trim().lowercase(espanol).split(" ").joinToString(" ") { palabra ->
            if (palabra.length <= 2 && palabra in setOf("y", "de", "en", "la", "el", "a")) palabra
            else palabra.replaceFirstChar { it.titlecase(espanol) }
        }.replaceFirstChar { it.titlecase(espanol) }
    }

    /** Resumen de una comida en una sola línea, en minúsculas con mayúscula inicial. */
    fun resumenComida(texto: String?): String =
        texto.orEmpty().split("|").map { it.trim() }.filter { it.isNotEmpty() }
            .joinToString("  ·  ") { it.lowercase(espanol).capitalizar() }

    /** Los menús históricos separan los platos con " | "; se presentan uno por línea. */
    fun menuEnLineas(texto: String?): String =
        texto.orEmpty().split("|").map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
}
