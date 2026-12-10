package com.toscano.rancho.fragments

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.gson.Gson
import com.toscano.rancho.R
import com.toscano.rancho.activities.CameraActivity
import com.toscano.rancho.activities.ResultadoActivity
import com.toscano.rancho.databinding.FragmentPedidoBinding
import com.toscano.rancho.databinding.ViewCabeceraEtapaBinding
import com.toscano.rancho.sensors.MotionSensorMonitor
import com.toscano.rancho.utils.mensaje
import com.toscano.rancho.utils.ocultarTeclado
import com.toscano.rancho.utils.snackbar
import com.toscano.rancho.viewmodels.PedidoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * RF-04, RF-05 y RF-06: formulario de pedido en tres etapas
 * (confronta, menú del día y generación), con sensores integrados.
 */
class PedidoFragment : Fragment() {

    private var _b: FragmentPedidoBinding? = null
    private val b get() = _b!!
    private val vm: PedidoViewModel by activityViewModels()
    private var sensores: MotionSensorMonitor? = null
    private var dialogoAbierto: AlertDialog? = null
    private var sincronizando = false
    private var versionMostrada = -1

    private val pedirPermisoCamara = registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) abrirCamara() else explicarPermisoDenegado()
    }

    private val capturar = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val datos = r.data ?: return@registerForActivityResult
        datos.getStringExtra(CameraActivity.RES_ARCHIVO)?.let { vm.recibirCaptura(File(it)) }
        datos.data?.let { vm.recibirFoto(it) }
    }

    /** Selector de fotos de Android; en versiones antiguas usa el selector de documentos. */
    private val elegirDeGaleria = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let { vm.recibirFoto(it) }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentPedidoBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        cabecera(b.cabeceraEtapa1, R.string.pedido_etapa_1, "1", R.string.pedido_confronta, R.string.pedido_confronta_ayuda)
        cabecera(b.cabeceraEtapa2, R.string.pedido_etapa_2, "2", R.string.pedido_menu, R.string.pedido_menu_ayuda)
        cabecera(b.cabeceraEtapa3, R.string.pedido_etapa_3, "3", R.string.pedido_generar_titulo, R.string.pedido_generar_ayuda)

        b.botonCapturar.setOnClickListener { solicitarCamara() }
        b.botonRetomar.setOnClickListener { solicitarCamara() }
        b.botonGaleria.setOnClickListener { abrirGaleria() }
        b.botonGaleria2.setOnClickListener { abrirGaleria() }
        b.botonEliminarFoto.setOnClickListener { confirmarEliminarFoto() }
        b.botonGenerar.setOnClickListener { generar() }

        b.editDesayuno.doAfterTextChanged { if (!sincronizando) { vm.actualizarDesayuno(it.toString()); alCambiarMenu() } }
        b.editAlmuerzo.doAfterTextChanged { if (!sincronizando) { vm.actualizarAlmuerzo(it.toString()); alCambiarMenu() } }
        b.editMerienda.doAfterTextChanged { if (!sincronizando) { vm.actualizarMerienda(it.toString()); alCambiarMenu() } }
        b.editComensales.doAfterTextChanged {
            if (!sincronizando) {
                vm.actualizarComensales(it.toString())
                b.campoComensales.error = null
                actualizarChecks()
            }
        }

        sensores = MotionSensorMonitor(requireContext(), ::mostrarSensores, ::alSacudir)
        prepararTarjetaSensores()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { vm.versionFormulario.collect { if (it != versionMostrada) { versionMostrada = it; cargarFormulario() } } }
                launch { vm.foto.collect { mostrarFoto(it) } }
                launch { vm.procesandoFoto.collect { mostrarProcesandoFoto(it) } }
                launch { vm.envio.collect { mostrarEnvio(it) } }
                launch { vm.errorFoto.collect { b.root.snackbar(getString(R.string.pedido_error_foto)) } }
                launch {
                    vm.resultado.collect { r ->
                        if (r != null) {
                            vm.resultadoMostrado()
                            startActivity(
                                Intent(requireContext(), ResultadoActivity::class.java)
                                    .putExtra(ResultadoActivity.EXTRA_RESULTADO, Gson().toJson(r))
                            )
                            requireActivity().overridePendingTransition(R.anim.entrar_derecha, R.anim.salir_izquierda)
                        }
                    }
                }
            }
        }
    }

    // ---------- Formulario ----------

    private fun cabecera(c: ViewCabeceraEtapaBinding, etiqueta: Int, numero: String, titulo: Int, ayuda: Int) {
        c.etiqueta.setText(etiqueta)
        c.numero.text = numero
        c.titulo.setText(titulo)
        c.ayuda.setText(ayuda)
    }

    /** Copia al formulario lo que hay en el ViewModel (al crear la vista, usar un menú o limpiar). */
    private fun cargarFormulario() {
        sincronizando = true
        val m = vm.menu
        if (b.editDesayuno.text.toString() != m.desayuno) b.editDesayuno.setText(m.desayuno)
        if (b.editAlmuerzo.text.toString() != m.almuerzo) b.editAlmuerzo.setText(m.almuerzo)
        if (b.editMerienda.text.toString() != m.merienda) b.editMerienda.setText(m.merienda)
        if (b.editComensales.text.toString() != vm.comensales) b.editComensales.setText(vm.comensales)
        sincronizando = false
        b.errorMenu.isVisible = false
        b.campoComensales.error = null
        actualizarChecks()
    }

    private fun alCambiarMenu() {
        if (!vm.menu.estaVacio()) b.errorMenu.isVisible = false
        actualizarChecks()
    }

    private fun actualizarChecks() {
        val comensales = vm.comensales.trim().toIntOrNull()
        val etapa1 = vm.foto.value != null || (comensales != null && comensales > 0)
        val etapa2 = !vm.menu.estaVacio()
        mostrarCheck(b.cabeceraEtapa1, etapa1)
        mostrarCheck(b.cabeceraEtapa2, etapa2)
    }

    private fun mostrarCheck(c: ViewCabeceraEtapaBinding, visible: Boolean) {
        val objetivo = if (visible) View.VISIBLE else View.INVISIBLE
        if (c.check.visibility == objetivo) return
        c.check.visibility = objetivo
        if (visible) {
            c.check.scaleX = 0.6f; c.check.scaleY = 0.6f
            c.check.animate().scaleX(1f).scaleY(1f).setDuration(180L).start()
        }
    }

    private fun generar() {
        b.root.ocultarTeclado()
        val errores = vm.generar()
        b.errorMenu.isVisible = PedidoViewModel.Validacion.SinMenu in errores
        b.campoComensales.error = when {
            PedidoViewModel.Validacion.ComensalesInvalidos in errores -> getString(R.string.pedido_error_comensales)
            PedidoViewModel.Validacion.SinFuente in errores -> getString(R.string.pedido_error_fuente)
            else -> null
        }
        when {
            PedidoViewModel.Validacion.ComensalesInvalidos in errores ||
                PedidoViewModel.Validacion.SinFuente in errores -> b.scroll.smoothScrollTo(0, 0)
            PedidoViewModel.Validacion.SinMenu in errores -> {
                val y = (b.errorMenu.parent.parent as View).top
                b.scroll.smoothScrollTo(0, y)
            }
        }
    }

    // ---------- Fotografía ----------

    private fun solicitarCamara() {
        if (vm.enviando) return
        when {
            ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED -> abrirCamara()
            shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) -> explicarPermiso()
            else -> pedirPermisoCamara.launch(Manifest.permission.CAMERA)
        }
    }

    private fun abrirCamara() {
        capturar.launch(Intent(requireContext(), CameraActivity::class.java))
        requireActivity().overridePendingTransition(R.anim.entrar_suave, 0)
    }

    private fun abrirGaleria() {
        if (vm.enviando) return
        elegirDeGaleria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    private fun explicarPermiso() {
        mostrarDialogo(
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.permiso_camara_titulo)
                .setIcon(R.drawable.ic_camera)
                .setMessage(R.string.permiso_camara_mensaje)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.permiso_conceder) { _, _ -> pedirPermisoCamara.launch(Manifest.permission.CAMERA) }
        )
    }

    /** Si el usuario marcó "No volver a preguntar", solo queda abrir la configuración. */
    private fun explicarPermisoDenegado() {
        val permanente = !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
        val dialogo = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.permiso_camara_titulo)
            .setIcon(R.drawable.ic_camera)
            .setNegativeButton(R.string.cancelar, null)
        if (permanente) {
            dialogo.setMessage(R.string.permiso_camara_denegado)
                .setPositiveButton(R.string.permiso_configuracion) { _, _ ->
                    startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", requireContext().packageName, null))
                    )
                }
        } else {
            dialogo.setMessage(R.string.permiso_camara_mensaje)
                .setPositiveButton(R.string.permiso_conceder) { _, _ -> pedirPermisoCamara.launch(Manifest.permission.CAMERA) }
        }
        mostrarDialogo(dialogo)
    }

    private fun confirmarEliminarFoto() {
        mostrarDialogo(
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.pedido_eliminar_foto_titulo)
                .setMessage(R.string.pedido_eliminar_foto_mensaje)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.eliminar) { _, _ -> vm.eliminarFoto() }
        )
    }

    private fun mostrarFoto(foto: PedidoViewModel.FotoInfo?) {
        b.bloqueConFoto.isVisible = foto != null
        b.bloqueSinFoto.isVisible = foto == null && !vm.procesandoFoto.value
        if (foto != null) {
            b.detalleFoto.text = getString(
                R.string.pedido_foto_detalle, foto.ancho.toString(), foto.alto.toString(), foto.kilobytes.toString()
            )
            b.campoComensales.error = null
            // La vista previa se decodifica reducida y fuera del hilo principal.
            viewLifecycleOwner.lifecycleScope.launch {
                val miniatura = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeFile(foto.ruta, BitmapFactory.Options().apply { inSampleSize = 2 })
                }
                _b?.vistaFoto?.setImageBitmap(miniatura)
                _b?.bloqueConFoto?.alpha = 0f
                _b?.bloqueConFoto?.animate()?.alpha(1f)?.setDuration(220L)?.start()
            }
        } else {
            b.vistaFoto.setImageDrawable(null)
        }
        actualizarChecks()
    }

    private fun mostrarProcesandoFoto(procesando: Boolean) {
        b.bloqueProcesandoFoto.isVisible = procesando
        if (procesando) {
            b.bloqueSinFoto.isVisible = false
        } else {
            b.bloqueSinFoto.isVisible = vm.foto.value == null
        }
        b.botonGenerar.isEnabled = !procesando && !vm.enviando
    }

    // ---------- Envío ----------

    private fun mostrarEnvio(envio: PedidoViewModel.Envio) {
        val enviando = envio is PedidoViewModel.Envio.Enviando
        b.botonGenerar.isEnabled = !enviando && !vm.procesandoFoto.value
        if (enviando && !b.capaProceso.isVisible) {
            b.capaProceso.alpha = 0f
            b.capaProceso.isVisible = true
            b.capaProceso.animate().alpha(1f).setDuration(200L).start()
            b.logoProceso.animate().cancel()
            pulsarLogo()
        } else if (!enviando && b.capaProceso.isVisible) {
            b.capaProceso.animate().alpha(0f).setDuration(200L).withEndAction {
                _b?.capaProceso?.isVisible = false
            }.start()
            b.logoProceso.animate().cancel()
        }
        sensores?.sacudidaHabilitada = !enviando

        if (envio is PedidoViewModel.Envio.Error) {
            val causa = envio.error.mensaje(requireContext()).trimEnd().let { if (it.endsWith(".")) it else "$it." }
            b.textoErrorEnvio.text = causa + " " + getString(R.string.pedido_error_conservado)
            if (!b.bannerErrorEnvio.isVisible) {
                b.bannerErrorEnvio.isVisible = true
                b.bannerErrorEnvio.alpha = 0f
                b.bannerErrorEnvio.animate().alpha(1f).setDuration(200L).start()
            }
            b.botonGenerar.setText(R.string.reintentar)
            b.botonGenerar.setIconResource(R.drawable.ic_refresh)
        } else {
            b.bannerErrorEnvio.isVisible = false
            b.botonGenerar.setText(R.string.pedido_generar)
            b.botonGenerar.setIconResource(R.drawable.ic_receipt)
        }
    }

    /** Pulso discreto del logotipo mientras el servidor procesa. */
    private fun pulsarLogo() {
        val logo = _b?.logoProceso ?: return
        if (!vm.enviando) return
        logo.animate().scaleX(0.9f).scaleY(0.9f).setDuration(700L).withEndAction {
            _b?.logoProceso?.animate()?.scaleX(1f)?.scaleY(1f)?.setDuration(700L)?.withEndAction { pulsarLogo() }?.start()
        }.start()
    }

    // ---------- Sensores ----------

    private fun prepararTarjetaSensores() {
        val s = sensores ?: return
        val t = b.tarjetaSensores
        if (!s.tieneAcelerometro) {
            t.filaAcelerometro.isVisible = false
            t.tituloAcelerometro.isVisible = false
            t.textoNivel.setText(R.string.sensores_sin_acelerometro)
            t.avisoSensores.isVisible = false
        }
        if (!s.tieneGiroscopio) {
            t.filaGiroscopio.isVisible = false
            t.tituloGiroscopio.text = getString(R.string.sensores_sin_giroscopio)
            t.textoEstabilidad.setText(R.string.sensores_sin_giroscopio)
            t.puntoEstabilidad.background.mutate().setTint(requireContext().getColor(R.color.gris_secundario))
        }
    }

    private fun mostrarSensores(l: MotionSensorMonitor.Lectura) {
        val t = _b?.tarjetaSensores ?: return
        t.nivel.actualizar(l.burbujaX, l.burbujaY, l.nivelado, l.tieneAcelerometro)
        if (l.tieneAcelerometro) {
            t.ax.text = valor("X", l.ax)
            t.ay.text = valor("Y", l.ay)
            t.az.text = valor("Z", l.az)
            t.textoNivel.setText(if (l.nivelado) R.string.sensores_nivelado else R.string.sensores_inclinado)
            t.puntoNivel.background.mutate().setTint(
                requireContext().getColor(if (l.nivelado) R.color.exito else R.color.advertencia)
            )
        }
        if (l.tieneGiroscopio) {
            t.gx.text = valor("X", l.gx)
            t.gy.text = valor("Y", l.gy)
            t.gz.text = valor("Z", l.gz)
            val estable = l.estable == true
            t.textoEstabilidad.setText(if (estable) R.string.sensores_estable else R.string.sensores_movimiento)
            t.puntoEstabilidad.background.mutate().setTint(
                requireContext().getColor(if (estable) R.color.exito else R.color.advertencia)
            )
        }
    }

    private fun valor(eje: String, v: Float) = String.format(Locale.US, "%s  %+.2f", eje, v)

    private fun alSacudir() {
        if (!isResumed || isHidden || vm.enviando || vm.procesandoFoto.value) return
        if (dialogoAbierto?.isShowing == true) return
        mostrarDialogo(
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.pedido_limpiar_titulo)
                .setMessage(R.string.pedido_limpiar_mensaje)
                .setIcon(R.drawable.ic_sensors)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.limpiar) { _, _ ->
                    vm.limpiarTodo()
                    b.root.snackbar(getString(R.string.pedido_limpiado))
                }
        )
    }

    /** Mientras haya un diálogo abierto, la sacudida no se vuelve a detectar. */
    private fun mostrarDialogo(builder: MaterialAlertDialogBuilder) {
        dialogoAbierto?.dismiss()
        sensores?.sacudidaHabilitada = false
        dialogoAbierto = builder.setOnDismissListener {
            dialogoAbierto = null
            sensores?.sacudidaHabilitada = !vm.enviando
        }.show()
    }

    // ---------- Ciclo de vida de los sensores ----------

    override fun onResume() {
        super.onResume()
        if (!isHidden) sensores?.iniciar()
    }

    override fun onPause() {
        sensores?.detener()
        super.onPause()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) sensores?.detener() else if (isResumed) sensores?.iniciar()
    }

    override fun onDestroyView() {
        sensores?.detener()
        sensores = null
        dialogoAbierto?.dismiss()
        dialogoAbierto = null
        super.onDestroyView()
        _b = null
    }
}
