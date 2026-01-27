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
                } else {
                    val code = response.code()
                    Toast.makeText(this@ReportsActivity, "Server Error $code", Toast.LENGTH_SHORT).show()
                }
            }
            override fun onFailure(call: Call<List<ReportResponse>>, t: Throwable) {
                Toast.makeText(this@ReportsActivity, "Error: ${t.message}", Toast.LENGTH_LONG).show()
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
            row.findViewById<TextView>(R.id.tv_report_score).text = report.score.toInt().toString()
            row.findViewById<TextView>(R.id.tv_report_date).text = report.createdAt.split(" ")[0]

            row.findViewById<Button>(R.id.btn_view_report).setOnClickListener { showDetailDialog(report) }
            row.findViewById<Button>(R.id.btn_download_row).setOnClickListener { 
                downloadReport(report.id, "Report_${report.registrationNumber}_${report.subjectName}.pdf")
            }

            container.addView(row)
        }
    }

    private fun showDetailDialog(report: ReportResponse) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_viva_report, null)
        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Translucent_NoTitleBar).setView(dialogView).create()
        
        dialogView.findViewById<TextView>(R.id.tv_dialog_reg).text = report.registrationNumber
        
        // Detailed Scores
        dialogView.findViewById<TextView>(R.id.tv_dialog_marks).text = report.score.toInt().toString()
        dialogView.findViewById<TextView>(R.id.tv_dialog_q).text = report.totalQuestions.toString()
        dialogView.findViewById<TextView>(R.id.tv_dialog_total).text = report.maxScore.toInt().toString()
        dialogView.findViewById<TextView>(R.id.tv_dialog_percent).text = "${report.percentage}%"
        
        dialogView.findViewById<ImageView>(R.id.btn_close_dialog).setOnClickListener { dialog.dismiss() }
        dialogView.findViewById<Button>(R.id.btn_close_report).setOnClickListener { dialog.dismiss() }
        
        dialog.show()
    }

    private fun downloadReport(sessionId: Int, fileName: String) {
        Toast.makeText(this, "Downloading $fileName...", Toast.LENGTH_SHORT).show()

        RetrofitClient.getService(this).downloadReport(sessionId).enqueue(object : Callback<okhttp3.ResponseBody> {
            override fun onResponse(call: Call<okhttp3.ResponseBody>, response: Response<okhttp3.ResponseBody>) {
                if (response.isSuccessful) {
                    response.body()?.let { body ->
                        val savedUri = saveFileToDownloads(body, fileName)
                        if (savedUri != null) {
                            Toast.makeText(this@ReportsActivity, "Saved: $fileName", Toast.LENGTH_LONG).show()
                            // Auto-open the file
                            openFile(savedUri)
                        } else {
                            // If MediaStore failed (e.g. filename collision), try a fallback name
                            Toast.makeText(this@ReportsActivity, "Failed to save. Retrying...", Toast.LENGTH_SHORT).show()
                            val fallbackName = "Report_${sessionId}_${System.currentTimeMillis()}.pdf"
                            val retryUri = saveFileToDownloads(body, fallbackName)
                             if (retryUri != null) {
                                openFile(retryUri)
                            } else {
                                Toast.makeText(this@ReportsActivity, "Could not save file.", Toast.LENGTH_LONG).show()
                            }
                        }
                    } ?: run {
                        Toast.makeText(this@ReportsActivity, "Server returned empty file", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(this@ReportsActivity, "Download Failed. Server Code: ${response.code()}", Toast.LENGTH_LONG).show()
                }
            }
            override fun onFailure(call: Call<okhttp3.ResponseBody>, t: Throwable) {
                Toast.makeText(this@ReportsActivity, "Network Error: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun saveFileToDownloads(body: okhttp3.ResponseBody, fileName: String): android.net.Uri? {
        val resolver = contentResolver
        val contentValues = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
            put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)

        return if (uri != null) {
            try {
                resolver.openOutputStream(uri)?.use { outputStream ->
                    body.byteStream().use { inputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }
                
                contentValues.clear()
                contentValues.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
                
                uri
            } catch (e: java.io.IOException) {
                e.printStackTrace()
                resolver.delete(uri, null, null)
                null
            }
        } else {
            null
        }
    }

    private fun openFile(uri: android.net.Uri) {
        try {
            val intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(uri, "application/pdf")
            intent.flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NO_HISTORY
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "No PDF Viewer found on device", Toast.LENGTH_LONG).show()
        }
    }
}
