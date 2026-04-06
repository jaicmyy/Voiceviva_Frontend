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

    private lateinit var adapter: ReportAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reports)

        subjectsList = intent.getStringArrayListExtra("subjects") ?: arrayListOf()

        // Init RecyclerView
        val recyclerView = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rv_reports_list)
        recyclerView.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)
        
        adapter = ReportAdapter(arrayListOf(), 
            onViewClick = { report -> showDetailDialog(report) },
            onDownloadClick = { report -> 
                downloadReport(report.id, "Report_${report.registrationNumber}_${report.subjectName}.pdf") 
            }
        )
        recyclerView.adapter = adapter

        setupFilters()
        
        findViewById<ImageView>(R.id.btn_back_reports).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_download_all).setOnClickListener { 
            downloadAllReports() 
        }

        // Bottom Navigation Logic
        findViewById<LinearLayout>(R.id.bottom_nav_subjects).setOnClickListener {
            val intent = Intent(this, DashboardActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
            startActivity(intent, options.toBundle())
            finish()
        }

        findViewById<LinearLayout>(R.id.bottom_nav_assignment).setOnClickListener {
            val intent = Intent(this, StudentAssignmentActivity::class.java)
            intent.putStringArrayListExtra("subjects", subjectsList)
            val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
            startActivity(intent, options.toBundle())
            finish()
        }

        findViewById<LinearLayout>(R.id.bottom_nav_config).setOnClickListener {
            val intent = Intent(this, VivaConfigurationActivity::class.java)
            intent.putStringArrayListExtra("subjects", subjectsList)
            val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
            startActivity(intent, options.toBundle())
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
        if (::adapter.isInitialized) {
            adapter.updateData(list)
        }
    }

    private fun showDetailDialog(report: ReportResponse) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_viva_report, null)
        val dialog = AlertDialog.Builder(this).setView(dialogView).create()
        
        dialogView.findViewById<TextView>(R.id.tv_dialog_reg).text = report.registrationNumber
        dialogView.findViewById<TextView>(R.id.tv_dialog_subject).text = report.subjectName
        
        val createdDate = report.createdAt ?: "N/A"
        dialogView.findViewById<TextView>(R.id.tv_dialog_date).text = if (createdDate.contains(" ")) createdDate.split(" ")[0] else createdDate
        
        // Detailed Scores
        dialogView.findViewById<TextView>(R.id.tv_dialog_marks).text = report.score.toInt().toString()
        dialogView.findViewById<TextView>(R.id.tv_dialog_q).text = report.totalQuestions.toString()
        dialogView.findViewById<TextView>(R.id.tv_dialog_total).text = report.maxScore.toInt().toString()
        dialogView.findViewById<TextView>(R.id.tv_dialog_percent).text = String.format(java.util.Locale.getDefault(), "%.2f%%", report.percentage)
        
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        
        dialogView.findViewById<ImageView>(R.id.btn_close_dialog).setOnClickListener { dialog.dismiss() }
        dialogView.findViewById<Button>(R.id.btn_close_report).setOnClickListener { dialog.dismiss() }
        
        dialog.show()
    }

    private fun downloadReport(reportId: Int, fileName: String) {
        Toast.makeText(this, "Downloading $fileName...", Toast.LENGTH_SHORT).show()

        RetrofitClient.getService(this).downloadReportById(reportId).enqueue(object : Callback<okhttp3.ResponseBody> {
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
                            val fallbackName = "Report_${reportId}_${System.currentTimeMillis()}.pdf"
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

    private fun downloadAllReports() {
        Toast.makeText(this, "Preparing all reports...", Toast.LENGTH_SHORT).show()

        RetrofitClient.getService(this).downloadAllReports().enqueue(object : Callback<okhttp3.ResponseBody> {
            override fun onResponse(call: Call<okhttp3.ResponseBody>, response: Response<okhttp3.ResponseBody>) {
                if (response.isSuccessful) {
                    response.body()?.let { body ->
                        val fileName = "all_viva_reports_${System.currentTimeMillis()}.zip"
                        val savedUri = saveFileToDownloads(body, fileName)
                        if (savedUri != null) {
                            Toast.makeText(this@ReportsActivity, "All reports downloaded: $fileName", Toast.LENGTH_LONG).show()
                            // Optionally open the ZIP file
                            try {
                                val intent = Intent(Intent.ACTION_VIEW)
                                intent.setDataAndType(savedUri, "application/zip")
                                intent.flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NO_HISTORY
                                startActivity(intent)
                            } catch (e: Exception) {
                                // No ZIP viewer, that's okay
                            }
                        } else {
                            Toast.makeText(this@ReportsActivity, "Failed to save ZIP file", Toast.LENGTH_LONG).show()
                        }
                    } ?: run {
                        Toast.makeText(this@ReportsActivity, "Server returned empty file", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    val errorMsg = if (response.code() == 404) {
                        "No reports available to download"
                    } else {
                        "Download Failed. Server Code: ${response.code()}"
                    }
                    Toast.makeText(this@ReportsActivity, errorMsg, Toast.LENGTH_LONG).show()
                }
            }
            override fun onFailure(call: Call<okhttp3.ResponseBody>, t: Throwable) {
                Toast.makeText(this@ReportsActivity, "Network Error: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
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
