package com.simats.voice_viva

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class AdminProfileActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_profile)

        val sessionManager = com.simats.voice_viva.network.SessionManager(this)
        val adminName = sessionManager.getUserName() ?: "Admin"
        val adminId = sessionManager.getRegId() ?: "admin"

        findViewById<android.widget.TextView>(R.id.tv_admin_name).text = adminName
        findViewById<android.widget.TextView>(R.id.tv_admin_id).text = "Admin ID: $adminId"
        findViewById<EditText>(R.id.et_admin_name_display).setText(adminName)

        val etCurrent = findViewById<EditText>(R.id.et_current_pass)
        val etNew = findViewById<EditText>(R.id.et_new_pass)
        val etConfirm = findViewById<EditText>(R.id.et_confirm_pass)
        val btnSave = findViewById<Button>(R.id.btn_save_password)

        findViewById<ImageView>(R.id.btn_back_profile).setOnClickListener { finish() }

        btnSave.setOnClickListener {
            val current = etCurrent.text.toString()
            val new = etNew.text.toString()
            val confirm = etConfirm.text.toString()

            if (current.isEmpty() || new.isEmpty() || confirm.isEmpty()) {
                Toast.makeText(this, "All fields are required", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            if (new != confirm) {
                Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val request = com.simats.voice_viva.network.models.ChangePasswordRequest(current, new, confirm)
            // Use getService(this) to ensure we send cookies/session
            com.simats.voice_viva.network.RetrofitClient.getService(this).changePassword(request)
                .enqueue(object : retrofit2.Callback<com.simats.voice_viva.network.models.MessageResponse> {
                    override fun onResponse(
                        call: retrofit2.Call<com.simats.voice_viva.network.models.MessageResponse>,
                        response: retrofit2.Response<com.simats.voice_viva.network.models.MessageResponse>
                    ) {
                        if (response.isSuccessful) {
                            Toast.makeText(
                                this@AdminProfileActivity,
                                "Password Changed Successfully",
                                Toast.LENGTH_SHORT
                            ).show()
                            
                            // Optional: Logout user to force re-login with new password
                            // com.simats.voice_viva.network.SessionManager(this@AdminProfileActivity).logout()
                            
                            finish()
                        } else {
                            val errorMsg = try {
                                val errorBody = response.errorBody()?.string()
                                val jsonObject = org.json.JSONObject(errorBody ?: "")
                                jsonObject.optString("error", "Failed to change password")
                            } catch (e: Exception) {
                                "Error: ${response.code()}"
                            }
                            Toast.makeText(this@AdminProfileActivity, errorMsg, Toast.LENGTH_SHORT).show()
                        }
                    }

                    override fun onFailure(
                        call: retrofit2.Call<com.simats.voice_viva.network.models.MessageResponse>,
                        t: Throwable
                    ) {
                        Toast.makeText(
                            this@AdminProfileActivity,
                            "Network Error: ${t.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                })
        }
    }
}