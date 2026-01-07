package com.simats.voice_viva

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class ReportsActivity : AppCompatActivity() {

    data class Report(val reg: String, val subject: String, val score: Int, val date: String)

    private val allReports = listOf(
        Report("CS2021001", "Data Structures", 85, "2024-12-20"),
        Report("CS2021002", "Database Management", 78, "2024-12-21"),
        Report("CS2021003", "Operating Systems", 92, "2024-12-22")
    )

    private var subjectsList = ArrayList<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reports)

        subjectsList = intent.getStringArrayListExtra("subjects") ?: arrayListOf("Data Structures", "Database Management", "Operating Systems")

        val spinnerSub = findViewById<Spinner>(R.id.spinner_report_subject)
        val spinnerStu = findViewById<Spinner>(R.id.spinner_report_student)
        
        val subOptions = mutableListOf("All Subjects")
        subOptions.addAll(subjectsList)
        
        val subAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, subOptions)
        subAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerSub.adapter = subAdapter

        val stuOptions = mutableListOf("All Students")
        stuOptions.addAll(allReports.map { it.reg }.distinct())
        val stuAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, stuOptions)
        stuAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerStu.adapter = stuAdapter

        val filterListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p0: AdapterView<*>?, p1: View?, p2: Int, p3: Long) {
                applyFilters(spinnerSub.selectedItem.toString(), spinnerStu.selectedItem.toString())
            }
            override fun onNothingSelected(p0: AdapterView<*>?) {}
        }

        spinnerSub.onItemSelectedListener = filterListener
        spinnerStu.onItemSelectedListener = filterListener

        findViewById<ImageView>(R.id.btn_back_reports).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_download_all).setOnClickListener { Toast.makeText(this, "Downloading all reports...", Toast.LENGTH_SHORT).show() }

        // Bottom Navigation Logic
        findViewById<LinearLayout>(R.id.bottom_nav_subjects).setOnClickListener {
            val intent = Intent(this, DashboardActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            startActivity(intent)
            finish()
        }

        findViewById<LinearLayout>(R.id.bottom_nav_assignment).setOnClickListener {
            val intent = Intent(this, StudentAssignmentActivity::class.java)
            intent.putStringArrayListExtra("subjects", subjectsList)
            startActivity(intent)
            finish()
        }

        findViewById<LinearLayout>(R.id.bottom_nav_config).setOnClickListener {
            val intent = Intent(this, VivaConfigurationActivity::class.java)
            intent.putStringArrayListExtra("subjects", subjectsList)
            startActivity(intent)
            finish()
        }

        applyFilters("All Subjects", "All Students")
    }

    private fun applyFilters(subject: String, student: String) {
        var filtered = allReports
        if (subject != "All Subjects") filtered = filtered.filter { it.subject == subject }
        if (student != "All Students") filtered = filtered.filter { it.reg == student }
        updateList(filtered)
    }

    private fun updateList(list: List<Report>) {
        val container = findViewById<LinearLayout>(R.id.reports_list_container)
        container.removeAllViews()

        list.forEach { report ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_report_row, container, false)
            row.findViewById<TextView>(R.id.tv_report_reg).text = report.reg
            row.findViewById<TextView>(R.id.tv_report_subject).text = report.subject
            row.findViewById<TextView>(R.id.tv_report_score).text = report.score.toString()
            row.findViewById<TextView>(R.id.tv_report_date).text = report.date

            row.findViewById<Button>(R.id.btn_view_report).setOnClickListener { showDetailDialog(report) }
            row.findViewById<Button>(R.id.btn_download_row).setOnClickListener { Toast.makeText(this, "Downloading report for ${report.reg}...", Toast.LENGTH_SHORT).show() }

            container.addView(row)
        }
    }

    private fun showDetailDialog(report: Report) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_viva_report, null)
        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Translucent_NoTitleBar).setView(dialogView).create()
        
        dialogView.findViewById<TextView>(R.id.tv_dialog_reg).text = report.reg
        dialogView.findViewById<TextView>(R.id.tv_dialog_marks).text = report.score.toString()
        dialogView.findViewById<TextView>(R.id.tv_dialog_percent).text = "${report.score}%"
        
        dialogView.findViewById<ImageView>(R.id.btn_close_dialog).setOnClickListener { dialog.dismiss() }
        dialogView.findViewById<Button>(R.id.btn_close_report).setOnClickListener { dialog.dismiss() }
        
        dialog.show()
    }
}