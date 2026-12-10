package com.toscano.rancho.camera

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.toscano.rancho.R

/**
 * Máscara oscura con un recorte en proporción de hoja (A4 vertical) y esquinas de guía.
 * El color de las esquinas indica si el teléfono está nivelado.
 */
class MarcoDocumentoView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val densidad = resources.displayMetrics.density
    private val mascara = Paint().apply { color = ContextCompat.getColor(context, R.color.camara_mascara) }
    private val borrar = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
    private val borde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * densidad
        color = Color.argb(90, 246, 245, 239)
    }
    private val esquina = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * densidad
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.advertencia)
    }
    private val marco = RectF()
    private val trazo = Path()

    /** Espacio reservado arriba y abajo para los controles. */
    var margenSuperior = 140f * densidad
    var margenInferior = 200f * densidad

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    fun nivelado(valor: Boolean) {
        val color = ContextCompat.getColor(context, if (valor) R.color.exito else R.color.advertencia)
        if (esquina.color != color) {
            esquina.color = color
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val disponibleAlto = height - margenSuperior - margenInferior
        var ancho = width * 0.82f
        var alto = ancho * 1.414f
        if (alto > disponibleAlto) {
            alto = disponibleAlto; ancho = alto / 1.414f
        }
        val izquierda = (width - ancho) / 2f
        val arriba = margenSuperior + (disponibleAlto - alto) / 2f
        marco.set(izquierda, arriba, izquierda + ancho, arriba + alto)
        val radio = 14f * densidad

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), mascara)
        canvas.drawRoundRect(marco, radio, radio, borrar)
        canvas.drawRoundRect(marco, radio, radio, borde)

        val l = 28f * densidad
        trazo.reset()
        // Superior izquierda
        trazo.moveTo(marco.left, marco.top + l); trazo.lineTo(marco.left, marco.top + radio)
        trazo.quadTo(marco.left, marco.top, marco.left + radio, marco.top); trazo.lineTo(marco.left + l, marco.top)
        // Superior derecha
        trazo.moveTo(marco.right - l, marco.top); trazo.lineTo(marco.right - radio, marco.top)
        trazo.quadTo(marco.right, marco.top, marco.right, marco.top + radio); trazo.lineTo(marco.right, marco.top + l)
        // Inferior derecha
        trazo.moveTo(marco.right, marco.bottom - l); trazo.lineTo(marco.right, marco.bottom - radio)
        trazo.quadTo(marco.right, marco.bottom, marco.right - radio, marco.bottom); trazo.lineTo(marco.right - l, marco.bottom)
        // Inferior izquierda
        trazo.moveTo(marco.left + l, marco.bottom); trazo.lineTo(marco.left + radio, marco.bottom)
        trazo.quadTo(marco.left, marco.bottom, marco.left, marco.bottom - radio); trazo.lineTo(marco.left, marco.bottom - l)
        canvas.drawPath(trazo, esquina)
    }
}
