package com.simats.voice_viva

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.simats.voice_viva.network.RetrofitClient
import com.simats.voice_viva.network.models.AssignedSubjectResponse
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class StudentDashboardActivity : AppCompatActivity() {
    
    private var assignedSubjects = mutableListOf<AssignedSubjectResponse>()
    private var selectedSubjectId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_student_dashboard)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Layout Error: ${e.message}", Toast.LENGTH_LONG).show()
            return
        }

        val regId = intent.getStringExtra("REG_ID") ?: ""
        val tvWelcome = findViewById<TextView>(R.id.tv_welcome)
        val tvSubjectName = findViewById<TextView>(R.id.tv_subject_name)

        tvWelcome.text = "Welcome Student"
        if (regId.isNotEmpty()) {
            tvWelcome.text = "Welcome, $regId"
        }

        findViewById<ImageView>(R.id.btn_menu)?.setOnClickListener {
            // Menu clicked placeholder
            Toast.makeText(this, "Menu clicked", Toast.LENGTH_SHORT).show()
        }

        findViewById<LinearLayout>(R.id.btn_logout).setOnClickListener {
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        findViewById<Button>(R.id.btn_start_viva).setOnClickListener {
            if (selectedSubjectId != null) {
                val intent = Intent(this, VivaExaminationActivity::class.java)
                intent.putExtra("SUBJECT_ID", selectedSubjectId)
                intent.putExtra("SUBJECT_NAME", findViewById<TextView>(R.id.tv_subject_name).text.toString())
                startActivity(intent)
            } else {
                Toast.makeText(this, "Please select a subject first", Toast.LENGTH_SHORT).show()
            }
        }

        fetchAssignedSubjects(tvWelcome, tvSubjectName)
    }

    private fun fetchAssignedSubjects(tvWelcome: TextView, tvSubjectName: TextView) {
        try {
            RetrofitClient.getService(this).getAssignedSubject().enqueue(object : Callback<AssignedSubjectResponse> {
                override fun onResponse(call: Call<AssignedSubjectResponse>, response: Response<AssignedSubjectResponse>) {
                    try {
                        if (response.isSuccessful && response.body() != null) {
                            val sub = response.body()!!
                            assignedSubjects.clear()
                            assignedSubjects.add(sub)

                            runOnUiThread {
                                val regNum = sub.registrationNumber ?: "Student"
                                tvWelcome.text = "Welcome, $regNum"
                                
                                val subName = sub.subjectName ?: "Unknown Subject"
                                tvSubjectName.text = subName
                                selectedSubjectId = sub.subjectId
                            }
                        } else {
                            runOnUiThread {
                                tvSubjectName.text = "No subject assigned"
                                selectedSubjectId = null
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        runOnUiThread {
                             tvSubjectName.text = "Error: ${e.message}"
                        }
                    }
                }
                override fun onFailure(call: Call<AssignedSubjectResponse>, t: Throwable) {
                    runOnUiThread {
                        tvSubjectName.text = "Network Error: ${t.message}"
                        Toast.makeText(this@StudentDashboardActivity, "Failed to load subjects", Toast.LENGTH_SHORT).show()
                    }
                }
            })
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "API Init Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateSelectedSubject(index: Int, tvSubjectName: TextView) {
        if (index in assignedSubjects.indices) {
            val sub = assignedSubjects[index]
            tvSubjectName.text = sub.subjectName
            selectedSubjectId = sub.subjectId
        }
    }
}