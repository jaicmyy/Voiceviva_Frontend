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
    private var selectedSubjectId: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_dashboard)

        val regId = intent.getStringExtra("REG_ID") ?: ""
        val tvWelcome = findViewById<TextView>(R.id.tv_welcome)
        val tvSubjectName = findViewById<TextView>(R.id.tv_subject_name)

        tvWelcome.text = "Welcome Student"
        if (regId.isNotEmpty()) {
            tvWelcome.text = "Welcome, $regId"
        }

        findViewById<ImageView>(R.id.btn_back).setOnClickListener {
            finish()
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
                // The file list shows VivaExaminationActivity exists. Let's assume flow is Dashboard -> VivaQuestionsActivity based on previous context.
                // Wait, line 49 says VivaExaminationActivity. Let me check that file first before changing the target.
                // Actually, the user's issue is about the viva page. 
                // If I change it to pass EXTRA, I should pass it to whatever is being started.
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
        RetrofitClient.getService(this).getAssignedSubject().enqueue(object : Callback<List<AssignedSubjectResponse>> {
            override fun onResponse(call: Call<List<AssignedSubjectResponse>>, response: Response<List<AssignedSubjectResponse>>) {
                if (response.isSuccessful) {
                    val subjects = response.body() ?: emptyList()
                    assignedSubjects.clear()
                    assignedSubjects.addAll(subjects)

                    if (subjects.isNotEmpty()) {
                        tvWelcome.text = "Welcome, ${subjects[0].registrationNumber}"
                        // For now, we'll auto-select the first one if only one.
                        // If multiple, we might want a real list, but the current layout is single-card.
                        // I'll update the text and set the ID.
                        updateSelectedSubject(0, tvSubjectName)
                        
                        if (subjects.size > 1) {
                            Toast.makeText(this@StudentDashboardActivity, "Multiple subjects assigned. Showing first one.", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        tvSubjectName.text = "No subject assigned"
                        selectedSubjectId = null
                    }
                } else {
                    tvSubjectName.text = "Error fetching subjects"
                }
            }
            override fun onFailure(call: Call<List<AssignedSubjectResponse>>, t: Throwable) {
                tvSubjectName.text = "Network Error"
            }
        })
    }

    private fun updateSelectedSubject(index: Int, tvSubjectName: TextView) {
        if (index in assignedSubjects.indices) {
            val sub = assignedSubjects[index]
            tvSubjectName.text = sub.subjectName
            selectedSubjectId = sub.subjectId
        }
    }
}