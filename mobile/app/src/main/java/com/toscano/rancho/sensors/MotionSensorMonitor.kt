package com.toscano.rancho.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.acos
import kotlin.math.sqrt

/**
 * Lee el acelerómetro y el giroscopio para la captura de la confronta.
 *
 * - Nivelación: ángulo entre el eje Z del teléfono y la gravedad (filtro paso bajo).
 *   Presupone que la confronta está sobre una superficie horizontal.
 * - Estabilidad: magnitud suavizada de la velocidad angular del giroscopio.
 * - Sacudida: magnitud del acelerómetro mayor a 15 m/s² dos veces en menos de un segundo,
 *   con un tiempo de espera de 2 s entre detecciones.
 *
 * Se debe llamar a [iniciar] en onResume y a [detener] en onPause.
 */
class MotionSensorMonitor(
    context: Context,
    private val alLeer: (Lectura) -> Unit,
    private val alSacudir: (() -> Unit)? = null
) : SensorEventListener {

    data class Lectura(
        val ax: Float, val ay: Float, val az: Float,
        val gx: Float, val gy: Float, val gz: Float,
        /** Inclinación respecto a la horizontal, en grados. */
        val inclinacion: Float,
        /** Posición de la burbuja normalizada entre -1 y 1. */
        val burbujaX: Float, val burbujaY: Float,
        val nivelado: Boolean,
        /** null cuando no hay giroscopio. */
        val estable: Boolean?,
        val tieneAcelerometro: Boolean,
        val tieneGiroscopio: Boolean
    )

    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val acelerometro: Sensor? = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val giroscopio: Sensor? = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    val tieneAcelerometro get() = acelerometro != null
    val tieneGiroscopio get() = giroscopio != null

    /** Permite pausar la detección de sacudidas sin detener las lecturas. */
    @Volatile
    var sacudidaHabilitada: Boolean = true

    private val gravedad = FloatArray(3)
    private val acel = FloatArray(3)
    private val giro = FloatArray(3)
    private var energiaGiro = 0f
    private var inicializado = false
    private var activo = false

    private var ultimoPico = 0L
    private var ultimaSacudida = 0L
    private var ultimaEntrega = 0L

    fun iniciar() {
        if (activo) return
        activo = true
        inicializado = false
        acelerometro?.let { manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        giroscopio?.let { manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        if (acelerometro == null) entregar(forzar = true)
    }

    fun detener() {
        if (!activo) return
        activo = false
        manager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> procesarAcelerometro(event.values)
            Sensor.TYPE_GYROSCOPE -> {
                giro[0] = event.values[0]; giro[1] = event.values[1]; giro[2] = event.values[2]
                val magnitud = sqrt(giro[0] * giro[0] + giro[1] * giro[1] + giro[2] * giro[2])
                energiaGiro = energiaGiro * 0.85f + magnitud * 0.15f
            }
        }
        entregar()
    }

    private fun procesarAcelerometro(v: FloatArray) {
        acel[0] = v[0]; acel[1] = v[1]; acel[2] = v[2]
        if (!inicializado) {
            v.copyInto(gravedad); inicializado = true
        } else {
            for (i in 0..2) gravedad[i] = gravedad[i] * FILTRO + v[i] * (1 - FILTRO)
        }
        detectarSacudida(sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]))
    }

    private fun detectarSacudida(magnitud: Float) {
        if (alSacudir == null || !sacudidaHabilitada || magnitud < UMBRAL_SACUDIDA) return
        val ahora = SystemClock.elapsedRealtime()
        if (ahora - ultimaSacudida < ESPERA_SACUDIDA_MS) return
        if (ahora - ultimoPico in 80..VENTANA_PICOS_MS) {
            ultimaSacudida = ahora
            ultimoPico = 0L
            alSacudir.invoke()
        } else if (ahora - ultimoPico > VENTANA_PICOS_MS) {
            ultimoPico = ahora
        }
    }

    /** Limita las actualizaciones de la interfaz a unas 20 por segundo. */
    private fun entregar(forzar: Boolean = false) {
        val ahora = SystemClock.elapsedRealtime()
        if (!forzar && ahora - ultimaEntrega < 50) return
        ultimaEntrega = ahora

        val g = sqrt(gravedad[0] * gravedad[0] + gravedad[1] * gravedad[1] + gravedad[2] * gravedad[2])
        val inclinacion = if (g > 0.1f) Math.toDegrees(acos((gravedad[2] / g).coerceIn(-1f, 1f).toDouble())).toFloat() else 0f
        val bx = if (g > 0.1f) (gravedad[0] / g / LIMITE_BURBUJA).coerceIn(-1f, 1f) else 0f
        val by = if (g > 0.1f) (-gravedad[1] / g / LIMITE_BURBUJA).coerceIn(-1f, 1f) else 0f

        alLeer(
            Lectura(
                ax = acel[0], ay = acel[1], az = acel[2],
                gx = giro[0], gy = giro[1], gz = giro[2],
                inclinacion = inclinacion,
                burbujaX = bx, burbujaY = by,
                nivelado = tieneAcelerometro && inicializado && inclinacion <= GRADOS_NIVELADO,
                estable = if (tieneGiroscopio) energiaGiro < UMBRAL_ESTABLE else null,
                tieneAcelerometro = tieneAcelerometro,
                tieneGiroscopio = tieneGiroscopio
            )
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private const val FILTRO = 0.8f
        const val GRADOS_NIVELADO = 6f
        private const val UMBRAL_ESTABLE = 0.12f
        private const val UMBRAL_SACUDIDA = 15f
        private const val ESPERA_SACUDIDA_MS = 2000L
        private const val VENTANA_PICOS_MS = 1000L
        /** sin(≈25°): a esa inclinación la burbuja llega al borde del indicador. */
        private const val LIMITE_BURBUJA = 0.42f
    }
}
