package com.toscano.rancho

import android.app.Application
import com.toscano.rancho.camera.ImageProcessor
import com.toscano.rancho.session.SessionManager

class RanchoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SessionManager.init(this)
        // Fotografías temporales de sesiones anteriores que no llegaron a enviarse.
        ImageProcessor.limpiarTemporalesAntiguos(this)
    }
}
