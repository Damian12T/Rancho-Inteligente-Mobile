package com.toscano.rancho.network

import com.toscano.rancho.models.CategoriaItem
import com.toscano.rancho.models.GenerarListaResponse
import com.toscano.rancho.models.LoginRequest
import com.toscano.rancho.models.LoginResponse
import com.toscano.rancho.models.MenuHistorico
import com.toscano.rancho.models.ProductoCatalogo
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

/** Endpoints publicados en https://backend-rancho.onrender.com/docs */
interface RanchoApiService {

    /** Ruta absoluta: se resuelve contra la raíz del servidor, no contra /api/v1/. */
    @GET("/health")
    suspend fun getHealth(): Response<ResponseBody>

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @GET("catalogo/categorias")
    suspend fun getCategorias(): Response<List<CategoriaItem>>

    @GET("catalogo")
    suspend fun getCatalogo(
        @Query("categoria") categoria: String? = null,
        @Query("q") query: String? = null
    ): Response<List<ProductoCatalogo>>

    @GET("menus")
    suspend fun getMenus(): Response<List<MenuHistorico>>

    /**
     * El campo "lunch" del contrato es opcional (valor por defecto ""), por eso no se envía.
     * Los campos de texto nulos tampoco se envían.
     */
    @Multipart
    @POST("rancho/generar-lista")
    suspend fun generarLista(
        @Part fotoConfronta: MultipartBody.Part?,
        @Part("desayuno") desayuno: RequestBody,
        @Part("almuerzo") almuerzo: RequestBody,
        @Part("merienda") merienda: RequestBody,
        @Part("comensales_manual") comensalesManual: RequestBody?
    ): Response<GenerarListaResponse>
}
