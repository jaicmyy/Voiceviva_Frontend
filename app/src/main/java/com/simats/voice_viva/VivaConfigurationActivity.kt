package com.simats.voice_viva

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.simats.voice_viva.network.RetrofitClient
import com.simats.voice_viva.network.models.Subject
import com.simats.voice_viva.network.models.VivaConfigRequest
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class VivaConfigurationActivity : AppCompatActivity() {

    private lateinit var etTotalMarks: EditText
    private lateinit var etVivaDuration: EditText
    
    private lateinit var etEasyMarks: EditText
    private lateinit var etMediumMarks: EditText
    private lateinit var etHardMarks: EditText
    
    private lateinit var etEasyQ: EditText
    private lateinit var etMediumQ: EditText
    private lateinit var etHardQ: EditText
    
    private lateinit var tvDistError: TextView
    
    private lateinit var etSumQ: EditText
    private lateinit var etSumMarks: EditText
    private lateinit var etSumDur: EditText
    
    private lateinit var tvSuccessMsg: TextView
    private var subjectsList = mutableListOf<Subject>()
    private var selectedSubjectId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_viva_configuration)

        val spinnerSubject = findViewById<Spinner>(R.id.spinner_config_subject)
        
        etTotalMarks = findViewById(R.id.et_total_marks)
        etVivaDuration = findViewById(R.id.et_viva_duration)
        
        etEasyMarks = findViewById(R.id.et_easy_marks)
        etMediumMarks = findViewById(R.id.et_medium_marks)
        etHardMarks = findViewById(R.id.et_hard_marks)
        
        etEasyQ = findViewById(R.id.et_easy_q_count)
        etMediumQ = findViewById(R.id.et_medium_q_count)
        etHardQ = findViewById(R.id.et_hard_q_count)
        
        tvDistError = findViewById(R.id.tv_distribution_error)
        
        etSumQ = findViewById(R.id.et_sum_q)
        etSumMarks = findViewById(R.id.et_sum_marks)
        etSumDur = findViewById(R.id.et_sum_dur)
        
        tvSuccessMsg = findViewById(R.id.tv_success_msg)

        fetchSubjects(spinnerSubject)

        // Calculation Logic
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { calculateStats() }
        }

        etTotalMarks.addTextChangedListener(watcher)
        etEasyMarks.addTextChangedListener(watcher)
        etMediumMarks.addTextChangedListener(watcher)
        etHardMarks.addTextChangedListener(watcher)
        
        etVivaDuration.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { etSumDur.setText(s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        findViewById<Button>(R.id.btn_save_config).setOnClickListener { saveConfig() }
        findViewById<ImageView>(R.id.btn_back_config).setOnClickListener { finish() }

        // --- Bottom Navigation Logic ---
        findViewById<LinearLayout>(R.id.bottom_nav_subjects).setOnClickListener {
            val intent = Intent(this, DashboardActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT }
            val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
            startActivity(intent, options.toBundle())
            finish()
        }
        findViewById<LinearLayout>(R.id.bottom_nav_assignment).setOnClickListener {
            val intent = Intent(this, StudentAssignmentActivity::class.java).apply {
                putStringArrayListExtra("subjects", ArrayList(subjectsList.map { it.name }))
            }
            val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
            startActivity(intent, options.toBundle())
            finish()
        }
        findViewById<LinearLayout>(R.id.bottom_nav_reports).setOnClickListener {
            val intent = Intent(this, ReportsActivity::class.java).apply {
                putStringArrayListExtra("subjects", ArrayList(subjectsList.map { it.name }))
            }
            val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
            startActivity(intent, options.toBundle())
            finish()
        }
    }

    private fun fetchSubjects(spinner: Spinner) {
        RetrofitClient.getService(this).getSubjects().enqueue(object : Callback<List<Subject>> {
            override fun onResponse(call: Call<List<Subject>>, response: Response<List<Subject>>) {
                if (response.isSuccessful) {
                    subjectsList.clear()
                    response.body()?.let { list ->
                        subjectsList.addAll(list)
                        val names = list.map { it.name }
                        val adapter = ArrayAdapter(this@VivaConfigurationActivity, android.R.layout.simple_spinner_item, names)
                        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                        spinner.adapter = adapter
                        
                        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                            override fun onItemSelected(p0: AdapterView<*>?, p1: View?, pos: Int, p3: Long) {
                                selectedSubjectId = subjectsList[pos].id
                            }
                            override fun onNothingSelected(p0: AdapterView<*>?) {}
                        }
                    }
                }
            }
            override fun onFailure(call: Call<List<Subject>>, t: Throwable) {}
        })
    }

    private fun calculateStats() {
        val total = etTotalMarks.text.toString().toIntOrNull() ?: 0
        val easy = etEasyMarks.text.toString().toIntOrNull() ?: 0
        val med = etMediumMarks.text.toString().toIntOrNull() ?: 0
        val hard = etHardMarks.text.toString().toIntOrNull() ?: 0
        
        // Calculate questions
        val eQ = easy / 2
        val mQ = med / 5
        val hQ = hard / 10
        
        etEasyQ.setText(eQ.toString())
        etMediumQ.setText(mQ.toString())
        etHardQ.setText(hQ.toString())
        
        val sumMarks = easy + med + hard
        val sumQ = eQ + mQ + hQ
        
        etSumMarks.setText(sumMarks.toString())
        etSumQ.setText(sumQ.toString())
        
        if (sumMarks != total) {
            tvDistError.visibility = View.VISIBLE
            tvDistError.text = "Error: Distribution ($sumMarks) does not match Total ($total)"
        } else {
            tvDistError.visibility = View.GONE
        }
    }

    private fun saveConfig() {
        val subId = selectedSubjectId ?: return
        val duration = etVivaDuration.text.toString().toIntOrNull() ?: 10
        val total = etTotalMarks.text.toString().toIntOrNull() ?: 0
        
        val easy = etEasyMarks.text.toString().toIntOrNull() ?: 0
        val med = etMediumMarks.text.toString().toIntOrNull() ?: 0
        val hard = etHardMarks.text.toString().toIntOrNull() ?: 0
        
        if (easy + med + hard != total) {
            Toast.makeText(this, "Marks distribution mismatch!", Toast.LENGTH_SHORT).show()
            return
        }

        val request = VivaConfigRequest(subId, duration, total, easy, med, hard)
        RetrofitClient.getService(this).saveVivaConfig(request).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                if (response.isSuccessful) {
                    tvSuccessMsg.visibility = View.VISIBLE
                    window.decorView.postDelayed({ tvSuccessMsg.visibility = View.GONE }, 3000)
                } else {
                    Toast.makeText(this@VivaConfigurationActivity, "Failed: ${response.errorBody()?.string()}", Toast.LENGTH_LONG).show()
                }
            }
            override fun onFailure(call: Call<Void>, t: Throwable) {
                Toast.makeText(this@VivaConfigurationActivity, "Error: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }
}
