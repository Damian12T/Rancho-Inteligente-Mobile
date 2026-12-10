package com.toscano.rancho.models

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    val username: String,
    val password: String
)

data class LoginResponse(
    @SerializedName("access_token") val accessToken: String?,
    @SerializedName("token_type") val tokenType: String?,
    @SerializedName("user") val user: UserInfo?
)

data class UserInfo(
    @SerializedName("username") val username: String?,
    @SerializedName("nombre") val nombre: String?,
    @SerializedName("rol") val rol: String?
)
