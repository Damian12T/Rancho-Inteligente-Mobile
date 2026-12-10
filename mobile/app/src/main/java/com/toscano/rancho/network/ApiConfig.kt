package com.toscano.rancho.network

/** Configuración centralizada del servidor. Cambiar la URL aquí basta para apuntar a otro backend. */
object ApiConfig {
    const val BASE_URL = "https://backend-rancho.onrender.com/api/v1/"

    /** Prefijo de las rutas de la API; el endpoint /health vive en la raíz del servidor. */
    const val API_PREFIX = "/api/v1/"

    /** Render puede tardar en despertar (cold start) y el análisis con IA es lento. */
    const val TIMEOUT_SEGUNDOS = 60L
}
