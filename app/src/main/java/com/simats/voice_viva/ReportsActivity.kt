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
import com.simats.voice_viva.network.RetrofitClient
import com.simats.voice_viva.network.models.ReportResponse
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class ReportsActivity : AppCompatActivity() {

    private val allReports = mutableListOf<ReportResponse>()
    private var subjectsList = ArrayList<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reports)

        subjectsList = intent.getStringArrayListExtra("subjects") ?: arrayListOf()

        setupFilters()
        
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

        fetchReports()
    }

    private fun fetchReports() {
        RetrofitClient.getService(this).getReports().enqueue(object : Callback<List<ReportResponse>> {
            override fun onResponse(call: Call<List<ReportResponse>>, response: Response<List<ReportResponse>>) {
                if (response.isSuccessful) {
                    allReports.clear()
                    response.body()?.let { 
                        allReports.addAll(it)
                        updateFilterOptions()
                    }
                    applyFilters()
                }
            }
            override fun onFailure(call: Call<List<ReportResponse>>, t: Throwable) {
                Toast.makeText(this@ReportsActivity, "Failed to load reports", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun updateFilterOptions() {
        val spinnerSub = findViewById<Spinner>(R.id.spinner_report_subject)
        val spinnerStu = findViewById<Spinner>(R.id.spinner_report_student)

        val subOptions = mutableListOf("All Subjects")
        subOptions.addAll(allReports.map { it.subjectName }.distinct().sorted())
        val subAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, subOptions)
        subAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerSub.adapter = subAdapter

        val stuOptions = mutableListOf("All Students")
        stuOptions.addAll(allReports.map { it.registrationNumber }.distinct().sorted())
        val stuAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, stuOptions)
        stuAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerStu.adapter = stuAdapter
    }

    private fun setupFilters() {
        val spinnerSub = findViewById<Spinner>(R.id.spinner_report_subject)
        val spinnerStu = findViewById<Spinner>(R.id.spinner_report_student)

        val filterListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p0: AdapterView<*>?, p1: View?, p2: Int, p3: Long) {
                applyFilters()
            }
            override fun onNothingSelected(p0: AdapterView<*>?) {}
        }
        spinnerSub.onItemSelectedListener = filterListener
        spinnerStu.onItemSelectedListener = filterListener
    }

    private fun applyFilters() {
        val spinnerSub = findViewById<Spinner>(R.id.spinner_report_subject)
        val spinnerStu = findViewById<Spinner>(R.id.spinner_report_student)
        
        val subject = spinnerSub.selectedItem?.toString() ?: "All Subjects"
        val student = spinnerStu.selectedItem?.toString() ?: "All Students"

        var filtered = allReports.toList()
        if (subject != "All Subjects") filtered = filtered.filter { it.subjectName == subject }
        if (student != "All Students") filtered = filtered.filter { it.registrationNumber == student }
        updateList(filtered)
    }

    private fun updateList(list: List<ReportResponse>) {
        val container = findViewById<LinearLayout>(R.id.reports_list_container)
        container.removeAllViews()

        list.forEach { report ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_report_row, container, false)
            row.findViewById<TextView>(R.id.tv_report_reg).text = report.registrationNumber
            row.findViewById<TextView>(R.id.tv_report_subject).text = report.subjectName
            row.findViewById<TextView>(R.id.tv_report_score).text = report.score.toString()
            row.findViewById<TextView>(R.id.tv_report_date).text = report.createdAt.split(" ")[0]

            row.findViewById<Button>(R.id.btn_view_report).setOnClickListener { showDetailDialog(report) }
            row.findViewById<Button>(R.id.btn_download_row).setOnClickListener { 
                Toast.makeText(this, "Downloading report for ${report.registrationNumber}...", Toast.LENGTH_SHORT).show()
                // Implementation for PDF download can be added here
            }

            container.addView(row)
        }
    }

    private fun showDetailDialog(report: ReportResponse) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_viva_report, null)
        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Translucent_NoTitleBar).setView(dialogView).create()
        
        dialogView.findViewById<TextView>(R.id.tv_dialog_reg).text = report.registrationNumber
        dialogView.findViewById<TextView>(R.id.tv_dialog_marks).text = report.score.toString()
        dialogView.findViewById<TextView>(R.id.tv_dialog_percent).text = "${report.score}%" // Placeholder calculation
        
        dialogView.findViewById<ImageView>(R.id.btn_close_dialog).setOnClickListener { dialog.dismiss() }
        dialogView.findViewById<Button>(R.id.btn_close_report).setOnClickListener { dialog.dismiss() }
        
        dialog.show()
    }
}
