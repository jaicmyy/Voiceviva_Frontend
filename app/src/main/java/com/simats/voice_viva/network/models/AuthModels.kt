package com.simats.voice_viva.network.models

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    @SerializedName("registration_number") val registrationNumber: String,
    @SerializedName("password") val password: String
)

data class LoginResponse(
    @SerializedName("message") val message: String?,
    @SerializedName("error") val error: String?,
    @SerializedName("role") val role: String?,
    @SerializedName("name") val name: String?,
    @SerializedName("registration_number") val registrationNumber: String?
)
