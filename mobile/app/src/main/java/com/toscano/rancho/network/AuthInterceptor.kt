package com.toscano.rancho.network

import com.toscano.rancho.session.SessionManager
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Agrega "Authorization: Bearer <token>" solo a las rutas protegidas del backend autorizado
 * (/api/v1/... excepto el login). /health y otros hosts nunca reciben el token.
 */
class AuthInterceptor : Interceptor {

    private val hostAutorizado = ApiConfig.BASE_URL.toHttpUrl().host

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        val esProtegida = url.host == hostAutorizado &&
            url.encodedPath.startsWith(ApiConfig.API_PREFIX) &&
            !url.encodedPath.endsWith("/auth/login")

        if (!esProtegida) return chain.proceed(request)

        val token = SessionManager.obtenerToken()
        val autenticada = if (token != null) {
            request.newBuilder().header("Authorization", "Bearer $token").build()
        } else {
            request
        }

        val response = chain.proceed(autenticada)
        if (response.code == 401) {
            SessionManager.notificarExpiracion()
        }
        return response
    }
}
