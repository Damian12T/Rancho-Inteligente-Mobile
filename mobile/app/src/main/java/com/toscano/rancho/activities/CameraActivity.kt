package com.toscano.rancho.activities

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.toscano.rancho.R
import com.toscano.rancho.camera.ImageProcessor
import com.toscano.rancho.databinding.ActivityCameraBinding
import com.toscano.rancho.sensors.MotionSensorMonitor
import com.toscano.rancho.utils.paddingBarras
import com.toscano.rancho.utils.snackbar
import kotlinx.coroutines.launch
import java.io.File

/**
 * RF-04: escáner de confrontas con CameraX.
 * Muestra el nivelador (acelerómetro) y la estabilidad (giroscopio) durante la captura.
 * Los sensores solo orientan: nunca bloquean el botón de captura.
 */
class CameraActivity : BaseActivity() {

    private lateinit var b: ActivityCameraBinding
    private var imageCapture: ImageCapture? = null
    private var camara: Camera? = null
    private var flashActivo = false
    private var capturando = false
    private var archivoRevision: File? = null
    private var sensores: MotionSensorMonitor? = null

    private val elegirDeGaleria = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            setResult(RESULT_OK, Intent().setData(uri))
            finish()
        }
    }

    private val volverDesdeRevision = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = descartarRevision()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (redirigido) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            finish(); return
        }
        b = ActivityCameraBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.capaCaptura.paddingBarras(arriba = true, abajo = true)
        b.capaRevision.paddingBarras(arriba = true, abajo = true)
        b.nivel.modoOscuro = true
        onBackPressedDispatcher.addCallback(this, volverDesdeRevision)

        b.botonCerrar.setOnClickListener { finish() }
        b.botonCapturar.setOnClickListener { capturar() }
        b.botonFlash.setOnClickListener { alternarFlash() }
        b.botonGaleria.setOnClickListener {
            elegirDeGaleria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        b.botonRetomar.setOnClickListener { descartarRevision() }
        b.botonUsar.setOnClickListener { usarCaptura() }

        sensores = MotionSensorMonitor(this, ::mostrarSensores, alSacudir = null)
        if (sensores?.tieneAcelerometro == false) {
            b.textoNivel.setText(R.string.sensores_sin_acelerometro)
        }
        if (sensores?.tieneGiroscopio == false) b.textoEstabilidad.setText(R.string.sensores_sin_giroscopio)

        iniciarCamara()
    }

    private fun iniciarCamara() {
        val futuro = ProcessCameraProvider.getInstance(this)
        futuro.addListener({
            try {
                val proveedor = futuro.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(b.vistaPrevia.surfaceProvider) }
                val captura = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setFlashMode(ImageCapture.FLASH_MODE_OFF)
                    .build()
                val selector = if (proveedor.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
                proveedor.unbindAll()
                camara = proveedor.bindToLifecycle(this, selector, preview, captura)
                imageCapture = captura
                b.botonFlash.isVisible = camara?.cameraInfo?.hasFlashUnit() == true
            } catch (e: Exception) {
                camaraNoDisponible()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun camaraNoDisponible() {
        b.botonCapturar.isEnabled = false
        b.botonCapturar.alpha = 0.4f
        b.botonFlash.isVisible = false
        b.instruccion.setText(R.string.camara_no_disponible)
        b.root.snackbar(getString(R.string.camara_no_disponible))
    }

    private fun alternarFlash() {
        flashActivo = !flashActivo
        imageCapture?.flashMode = if (flashActivo) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        b.botonFlash.setImageResource(if (flashActivo) R.drawable.ic_flash_on else R.drawable.ic_flash_off)
    }

    private fun capturar() {
        val captura = imageCapture ?: return
        if (capturando) return
        capturando = true
        b.progresoCaptura.isVisible = true
        b.botonCapturar.animate().scaleX(0.88f).scaleY(0.88f).setDuration(90L)
            .withEndAction { b.botonCapturar.animate().scaleX(1f).scaleY(1f).setDuration(120L).start() }.start()
        val archivo = ImageProcessor.nuevoArchivoCaptura(this)
        captura.takePicture(
            ImageCapture.OutputFileOptions.Builder(archivo).build(),
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(resultado: ImageCapture.OutputFileResults) {
                    capturando = false
                    b.progresoCaptura.isVisible = false
                    mostrarRevision(archivo)
                }

                override fun onError(error: ImageCaptureException) {
                    capturando = false
                    b.progresoCaptura.isVisible = false
                    archivo.delete()
                    b.root.snackbar(getString(R.string.camara_error_captura))
                }
            }
        )
    }

    private fun mostrarRevision(archivo: File) {
        archivoRevision = archivo
        lifecycleScope.launch {
            val imagen = ImageProcessor.miniatura(archivo)
            if (imagen == null) {
                archivo.delete(); archivoRevision = null
                b.root.snackbar(getString(R.string.camara_error_captura))
                return@launch
            }
            b.imagenRevision.setImageBitmap(imagen)
            b.capaRevision.alpha = 0f
            b.capaRevision.isVisible = true
            b.capaRevision.animate().alpha(1f).setDuration(200L).start()
            volverDesdeRevision.isEnabled = true
            sensores?.detener()
        }
    }

    private fun descartarRevision() {
        archivoRevision?.delete()
        archivoRevision = null
        b.imagenRevision.setImageDrawable(null)
        b.capaRevision.isVisible = false
        volverDesdeRevision.isEnabled = false
        sensores?.iniciar()
    }

    private fun usarCaptura() {
        val archivo = archivoRevision ?: return
        archivoRevision = null
        setResult(RESULT_OK, Intent().putExtra(RES_ARCHIVO, archivo.absolutePath))
        finish()
    }

    private fun mostrarSensores(l: MotionSensorMonitor.Lectura) {
        b.nivel.actualizar(l.burbujaX, l.burbujaY, l.nivelado, l.tieneAcelerometro)
        if (l.tieneAcelerometro) {
            b.textoNivel.setText(if (l.nivelado) R.string.sensores_nivelado else R.string.sensores_inclinado)
            b.marco.nivelado(l.nivelado)
        }
        if (l.estable != null) {
            b.textoEstabilidad.setText(if (l.estable) R.string.sensores_estable else R.string.sensores_movimiento)
            b.textoEstabilidad.setTextColor(
                getColor(if (l.estable) R.color.sobre_verde_secundario else R.color.dorado)
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (::b.isInitialized && b.capaRevision.visibility != View.VISIBLE) sensores?.iniciar()
    }

    override fun onPause() {
        sensores?.detener()
        super.onPause()
    }

    override fun onDestroy() {
        sensores?.detener()
        // Una captura revisada pero no usada no debe quedar en el dispositivo.
        if (isFinishing) archivoRevision?.delete()
        super.onDestroy()
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, R.anim.salir_suave)
    }

    companion object {
        const val RES_ARCHIVO = "archivo"
    }
}
