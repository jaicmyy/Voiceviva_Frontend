package com.simats.voice_viva

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MicrophoneAccessActivity : AppCompatActivity() {
    
    private val RECORD_AUDIO_REQUEST_CODE = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_microphone_access)

        findViewById<ImageView>(R.id.btn_back_access).setOnClickListener {
            finish()
        }

        findViewById<Button>(R.id.btn_grant_access).setOnClickListener {
            checkAndRequestPermission()
        }
    }

    private fun checkAndRequestPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), RECORD_AUDIO_REQUEST_CODE)
        } else {
            navigateToNext()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == RECORD_AUDIO_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                navigateToNext()
            } else {
                Toast.makeText(this, "Microphone permission is required for Viva", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun navigateToNext() {
        val intent = Intent(this, MicGrantedActivity::class.java)
        intent.putExtra("SUBJECT_ID", getIntent().getIntExtra("SUBJECT_ID", -1))
        intent.putExtra("SUBJECT_NAME", getIntent().getStringExtra("SUBJECT_NAME"))
        startActivity(intent)
        finish()
    }
}
