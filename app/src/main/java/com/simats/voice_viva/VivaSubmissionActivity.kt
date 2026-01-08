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

class VivaSubmissionActivity : AppCompatActivity() {

    private lateinit var tvNotice: TextView
    private lateinit var btnSubmit: Button
    private var countDownTimer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_viva_submission)

        tvNotice = findViewById(R.id.tv_submit_timer_notice)
        btnSubmit = findViewById(R.id.btn_confirm_submit)
        val btnReview = findViewById<Button>(R.id.btn_review_questions)
        val btnBack = findViewById<ImageView>(R.id.btn_back_submission)

        // Initially disable submit if there's a required wait time (as per image)
        // For demonstration, let's set a 5-minute timer or use remaining time if passed
        startSubmitTimer(21 * 60 + 35) // 21:35 from the image

        btnBack.setOnClickListener { finish() }
        btnReview.setOnClickListener { finish() }

        btnSubmit.setOnClickListener {
            Toast.makeText(this, "Viva Submitted Successfully!", Toast.LENGTH_LONG).show()
            val intent = Intent(this, StudentDashboardActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }
    }

    private fun startSubmitTimer(seconds: Int) {
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(seconds * 1000L, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val mins = (millisUntilFinished / 1000) / 60
                val secs = (millisUntilFinished / 1000) % 60
                val timeStr = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
                tvNotice.text = "Submit button will be enabled in\n$timeStr\nYou can review your answers using the\nquestion palette while waiting"
                btnSubmit.isEnabled = false
                btnSubmit.alpha = 0.5f
            }

            override fun onFinish() {
                tvNotice.text = "You can now submit your viva examination"
                btnSubmit.isEnabled = true
                btnSubmit.alpha = 1.0f
            }
        }.start()
    }

    override fun onDestroy() {
        countDownTimer?.cancel()
        super.onDestroy()
    }
}
