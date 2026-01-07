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
import androidx.appcompat.app.AppCompatActivity

class VivaConfigurationActivity : AppCompatActivity() {

    private lateinit var etMarksPerQ: EditText
    private lateinit var etNumQuestions: EditText
    private lateinit var etTotalMarks: EditText
    private lateinit var etSumQ: EditText
    private lateinit var etSumMarks: EditText
    private lateinit var etSumDur: EditText
    private lateinit var etVivaDuration: EditText
    private lateinit var tvLevelTitle: TextView
    private lateinit var layoutLevelSettings: LinearLayout
    private lateinit var tvSuccessMsg: TextView
    private var subjectsList = ArrayList<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_viva_configuration)

        subjectsList = intent.getStringArrayListExtra("subjects") ?: arrayListOf("Data Structures", "Database Management", "Operating Systems")
        
        val spinnerSubject = findViewById<Spinner>(R.id.spinner_config_subject)
        val spinnerDifficulty = findViewById<Spinner>(R.id.spinner_difficulty)
        
        etTotalMarks = findViewById(R.id.et_total_marks)
        etVivaDuration = findViewById(R.id.et_viva_duration)
        etMarksPerQ = findViewById(R.id.et_marks_per_q)
        etNumQuestions = findViewById(R.id.et_num_questions)
        
        etSumQ = findViewById(R.id.et_sum_q)
        etSumMarks = findViewById(R.id.et_sum_marks)
        etSumDur = findViewById(R.id.et_sum_dur)
        
        tvLevelTitle = findViewById(R.id.tv_level_title)
        layoutLevelSettings = findViewById(R.id.layout_level_settings)
        tvSuccessMsg = findViewById(R.id.tv_success_msg)

        // Setup Subject Spinner
        val subAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, subjectsList)
        subAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerSubject.adapter = subAdapter

        // Setup Difficulty Spinner
        val difficulties = listOf("Select difficulty level", "Easy", "Medium", "Hard")
        val diffAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, difficulties)
        diffAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerDifficulty.adapter = diffAdapter

        spinnerDifficulty.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position == 0) {
                    layoutLevelSettings.visibility = View.GONE
                } else {
                    layoutLevelSettings.visibility = View.VISIBLE
                    tvLevelTitle.text = "${difficulties[position]} Level Configuration"
                    when (position) {
                        1 -> etMarksPerQ.setText("4") // Easy
                        2 -> etMarksPerQ.setText("10") // Medium
                        3 -> etMarksPerQ.setText("20") // Hard
                    }
                    calculateQuestions()
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Calculation Logic
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                calculateQuestions()
            }
        }

        etTotalMarks.addTextChangedListener(watcher)
        etMarksPerQ.addTextChangedListener(watcher)
        etVivaDuration.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { etSumDur.setText(s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        findViewById<Button>(R.id.btn_save_config).setOnClickListener {
            tvSuccessMsg.visibility = View.VISIBLE
            window.decorView.postDelayed({ tvSuccessMsg.visibility = View.GONE }, 3000)
        }

        findViewById<ImageView>(R.id.btn_back_config).setOnClickListener { finish() }
        
        // Bottom Navigation Logic - Fixed IDs
        findViewById<LinearLayout>(R.id.bottom_nav_subjects)?.setOnClickListener {
            val intent = Intent(this, DashboardActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            startActivity(intent)
            finish()
        }

        findViewById<LinearLayout>(R.id.bottom_nav_assignment)?.setOnClickListener {
            val intent = Intent(this, StudentAssignmentActivity::class.java)
            intent.putStringArrayListExtra("subjects", subjectsList)
            startActivity(intent)
            finish()
        }

        findViewById<LinearLayout>(R.id.bottom_nav_config)?.setOnClickListener {
            // Already here
        }

        findViewById<LinearLayout>(R.id.bottom_nav_reports)?.setOnClickListener {
            val intent = Intent(this, ReportsActivity::class.java)
            intent.putStringArrayListExtra("subjects", subjectsList)
            startActivity(intent)
            finish()
        }
    }

    private fun calculateQuestions() {
        val totalText = etTotalMarks.text.toString()
        val marksPerText = etMarksPerQ.text.toString()
        
        if (totalText.isNotEmpty() && marksPerText.isNotEmpty()) {
            val total = totalText.toIntOrNull() ?: 0
            val marksPer = marksPerText.toIntOrNull() ?: 1
            if (marksPer > 0) {
                val num = total / marksPer
                etNumQuestions.setText(num.toString())
                etSumQ.setText(num.toString())
                etSumMarks.setText(total.toString())
            }
        }
    }
}