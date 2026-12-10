package com.toscano.rancho.sensors

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.toscano.rancho.R
import kotlin.math.min

/**
 * Nivelador circular: una burbuja que se desplaza según la inclinación del teléfono.
 * Verde dentro del círculo central (nivelado), ámbar fuera de él.
 */
class NivelView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    /** true para dibujar sobre fondo oscuro (pantalla de cámara). */
    var modoOscuro: Boolean = false
        set(value) {
            field = value; actualizarColores(); invalidate()
        }

    private var objetivoX = 0f
    private var objetivoY = 0f
    private var actualX = 0f
    private var actualY = 0f
    private var nivelado = false
    private var disponible = true

    private val anillo = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val guia = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val centro = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val burbuja = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val densidad = resources.displayMetrics.density

    init {
        actualizarColores()
    }

    private fun actualizarColores() {
        val base = if (modoOscuro) 0x66F6F5EF else ContextCompat.getColor(context, R.color.gris_borde)
        anillo.color = base
        anillo.strokeWidth = 1.5f * densidad
        guia.color = if (modoOscuro) 0x33F6F5EF else ContextCompat.getColor(context, R.color.verde_salvia)
        guia.strokeWidth = 1f * densidad
        centro.strokeWidth = 1.5f * densidad
    }

    fun actualizar(x: Float, y: Float, nivelado: Boolean, disponible: Boolean = true) {
        objetivoX = x; objetivoY = y
        this.nivelado = nivelado
        this.disponible = disponible
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Interpolación suave hacia la última lectura.
        actualX += (objetivoX - actualX) * 0.35f
        actualY += (objetivoY - actualY) * 0.35f

        val cx = width / 2f
        val cy = height / 2f
        val radio = min(width, height) / 2f - 2f * densidad
        val radioBurbuja = radio * 0.2f
        val radioCentro = radio * 0.3f
        val recorrido = radio - radioBurbuja - 2f * densidad

        val colorEstado = ContextCompat.getColor(
            context, if (!disponible) R.color.gris_secundario else if (nivelado) R.color.exito else R.color.advertencia
        )

        canvas.drawCircle(cx, cy, radio, anillo)
        canvas.drawCircle(cx, cy, radio * 0.66f, guia)
        canvas.drawLine(cx - radio, cy, cx + radio, cy, guia)
        canvas.drawLine(cx, cy - radio, cx, cy + radio, guia)

        centro.color = colorEstado
        canvas.drawCircle(cx, cy, radioCentro, centro)

        if (disponible) {
            val bx = cx + actualX * recorrido
            val by = cy + actualY * recorrido
            halo.color = colorEstado
            halo.alpha = 60
            canvas.drawCircle(bx, by, radioBurbuja * 1.5f, halo)
            burbuja.color = colorEstado
            canvas.drawCircle(bx, by, radioBurbuja, burbuja)
        }

        if (kotlin.math.abs(objetivoX - actualX) > 0.002f || kotlin.math.abs(objetivoY - actualY) > 0.002f) {
            postInvalidateOnAnimation()
        }
    }
}
