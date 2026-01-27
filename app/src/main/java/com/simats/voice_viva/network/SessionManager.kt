package com.simats.voice_viva.network

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("viva_prefs", Context.MODE_PRIVATE)

    companion object {
        const val USER_REG_ID = "user_reg_id"
        const val USER_NAME = "user_name"
    }

    fun saveRegId(regId: String) {
        prefs.edit().putString(USER_REG_ID, regId).apply()
    }

    fun getRegId(): String? {
        return prefs.getString(USER_REG_ID, null)
    }

    fun saveUserName(name: String) {
        prefs.edit().putString(USER_NAME, name).apply()
    }

    fun getUserName(): String? {
        return prefs.getString(USER_NAME, null)
    }

    fun logout() {
        prefs.edit().clear().apply()
    }
}
