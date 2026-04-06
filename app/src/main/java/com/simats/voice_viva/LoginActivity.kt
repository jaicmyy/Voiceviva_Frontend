package com.simats.voice_viva

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.simats.voice_viva.network.RetrofitClient
import com.simats.voice_viva.network.SessionManager
import com.simats.voice_viva.network.models.LoginRequest
import com.simats.voice_viva.network.models.LoginResponse
import org.json.JSONObject
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class LoginActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // GLOBAL CRASH CATCHER
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                Toast.makeText(applicationContext, "CRASH: ${throwable.message}", Toast.LENGTH_LONG).show()
                throwable.printStackTrace()
            }
        }

        setContentView(R.layout.activity_login)

        val etAdminId = findViewById<EditText>(R.id.et_admin_id)
        val etPassword = findViewById<EditText>(R.id.et_password)
        val btnLogin = findViewById<Button>(R.id.btn_login)

        btnLogin.setOnClickListener {
            val regNo = etAdminId.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (regNo.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please enter credentials", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Perform Backend Login
            val loginRequest = LoginRequest(regNo, password)
            RetrofitClient.getService(this@LoginActivity).login(loginRequest).enqueue(object : Callback<LoginResponse> {
                override fun onResponse(call: Call<LoginResponse>, response: Response<LoginResponse>) {
                    try {
                        if (response.isSuccessful) {
                            val loginResponse = response.body()
                            val role = loginResponse?.role ?: ""

                            val sessionManager = SessionManager(this@LoginActivity)
                            sessionManager.saveRegId(loginResponse?.registrationNumber ?: regNo)
                            sessionManager.saveUserName(loginResponse?.name ?: regNo)

                            if (role == "admin") {
                                Toast.makeText(this@LoginActivity, "Admin Login Successful", Toast.LENGTH_SHORT).show()
                                startActivity(Intent(this@LoginActivity, DashboardActivity::class.java))
                                finish()
                            } else {
                                Toast.makeText(this@LoginActivity, "Student Login Successful", Toast.LENGTH_SHORT).show()
                                val intent = Intent(this@LoginActivity, StudentDashboardActivity::class.java)
                                intent.putExtra("REG_ID", regNo)
                                startActivity(intent)
                                finish()
                            }
                        } else {
                            // Extract error message from server response body
                            val errorMsg = try {
                                val errorBody = response.errorBody()?.string()
                                val jsonObject = JSONObject(errorBody ?: "")
                                jsonObject.optString("error", jsonObject.optString("message", "Invalid credentials"))
                            } catch (e: Exception) {
                                "Login Failed: ${response.code()}"
                            }
                            Toast.makeText(this@LoginActivity, errorMsg, Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        Toast.makeText(this@LoginActivity, "App Error: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }

                override fun onFailure(call: Call<LoginResponse>, t: Throwable) {
                    Toast.makeText(this@LoginActivity, "Network Connection Error: ${t.message}", Toast.LENGTH_LONG).show()
                }
            })
        }
    }
}