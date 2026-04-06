package com.simats.voice_viva

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity

class VivaExaminationActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_viva_examination)

        findViewById<ImageView>(R.id.btn_back_exam).setOnClickListener {
            finish()
        }

        findViewById<Button>(R.id.btn_proceed_viva).setOnClickListener {
            val intent = Intent(this, MicrophoneAccessActivity::class.java)
            intent.putExtra("SUBJECT_ID", getIntent().getStringExtra("SUBJECT_ID"))
            intent.putExtra("SUBJECT_NAME", getIntent().getStringExtra("SUBJECT_NAME"))
            startActivity(intent)
            finish()
        }
    }
}