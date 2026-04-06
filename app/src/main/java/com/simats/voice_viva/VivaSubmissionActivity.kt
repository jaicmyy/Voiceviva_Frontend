package com.simats.voice_viva

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

import com.simats.voice_viva.network.SessionManager

class VivaSubmissionActivity : AppCompatActivity() {

    private lateinit var tvNotice: TextView
    private lateinit var btnSubmit: Button
    private var countDownTimer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_viva_submission)

        val btnReturn = findViewById<Button>(R.id.btn_return_dashboard)
        val btnBack = findViewById<ImageView>(R.id.btn_back_submission)

        btnBack.setOnClickListener { goToHome() }
        
        btnReturn.setOnClickListener {
            goToHome()
        }
    }

    private fun goToHome() {
        // SAFE LOGOUT
        try {
            com.simats.voice_viva.network.SessionManager(this@VivaSubmissionActivity).logout()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        val intent = Intent(this, HomeActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        countDownTimer?.cancel()
        super.onDestroy()
    }
}
