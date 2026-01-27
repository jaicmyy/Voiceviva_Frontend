package com.simats.voice_viva.network.models

import com.google.gson.annotations.SerializedName

data class ChangePasswordRequest(
    @SerializedName("current") val current: String,
    @SerializedName("new") val new: String,
    @SerializedName("confirm") val confirm: String
)
