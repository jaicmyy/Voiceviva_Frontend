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
            } else if (new != confirm) {
                Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Password Changed Successfully", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }
}