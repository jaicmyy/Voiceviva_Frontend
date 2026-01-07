package com.simats.voice_viva

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.LayoutInflater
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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.navigation.NavigationView
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.File
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import com.simats.voice_viva.network.RetrofitClient
import com.simats.voice_viva.network.models.Subject
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout

class DashboardActivity : AppCompatActivity() {

    private val allSubjects = mutableListOf<com.simats.voice_viva.network.models.Subject>()
    private var selectedPdfName: String? = null
    private var selectedPdfUri: Uri? = null
    private var editingIndex: Int = -1

    private val pickPdfLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data: Intent? = result.data
            selectedPdfUri = data?.data
            selectedPdfUri?.let {
                selectedPdfName = getFileName(it)
                findViewById<TextView>(R.id.tv_upload_status).text = selectedPdfName
                findViewById<ImageView>(R.id.iv_upload_icon).setImageResource(R.drawable.ic_check)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        val drawerLayout = findViewById<DrawerLayout>(R.id.drawer_layout)
        val spinnerFilter = findViewById<Spinner>(R.id.spinner_filter)
        val btnBack = findViewById<ImageView>(R.id.btn_back)
        
        val dashboardContent = findViewById<View>(R.id.dashboard_content)
        val addSubjectForm = findViewById<View>(R.id.add_subject_form)
        val btnAddSubject = findViewById<MaterialButton>(R.id.btn_add_subject)
        val btnAddBack = findViewById<ImageView>(R.id.btn_add_back)
        val btnMenu = findViewById<ImageView>(R.id.btn_menu)
        val tvTopTitle = findViewById<TextView>(R.id.tv_top_title)
        val tvFormTitle = findViewById<TextView>(R.id.tv_form_title)

        val etSubjectName = findViewById<EditText>(R.id.et_subject_name)
        val etSubjectCode = findViewById<EditText>(R.id.et_subject_code)
        val layoutUpload = findViewById<LinearLayout>(R.id.layout_upload_pdf)

        // Navigation Drawer Logic
        btnMenu.setOnClickListener { drawerLayout.openDrawer(GravityCompat.START) }
        findViewById<ImageView>(R.id.btn_nav_back).setOnClickListener { drawerLayout.closeDrawer(GravityCompat.START) }
        
        findViewById<LinearLayout>(R.id.nav_logout).setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }

        findViewById<LinearLayout>(R.id.nav_subjects).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            goBackToDashboard()
        }

        // Sidebar Navigation
        findViewById<LinearLayout>(R.id.nav_student_assignment).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToAssignment()
        }
        findViewById<LinearLayout>(R.id.nav_viva_configuration).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToVivaConfig()
        }
        findViewById<LinearLayout>(R.id.nav_reports).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToReports()
        }
        findViewById<LinearLayout>(R.id.nav_admin_profile).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToProfile()
        }

        // Bottom Navigation
        findViewById<LinearLayout>(R.id.bottom_nav_subjects).setOnClickListener { goBackToDashboard() }
        findViewById<LinearLayout>(R.id.bottom_nav_assignment).setOnClickListener { navigateToAssignment() }
        findViewById<LinearLayout>(R.id.bottom_nav_config).setOnClickListener { navigateToVivaConfig() }
        findViewById<LinearLayout>(R.id.bottom_nav_reports).setOnClickListener { navigateToReports() }

        // Setup Filter
        val filterOptions = mutableListOf("Filter by Subject", "Data Structures", "Database Management", "Operating Systems")
        val filterAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, filterOptions)
        filterAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerFilter.adapter = filterAdapter

        spinnerFilter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selected = filterOptions[position]
                if (selected == "Filter by Subject") {
                    updateList(allSubjects)
                    btnBack.visibility = View.GONE
                } else {
                    val filtered = allSubjects.filter { it.name == selected }
                    updateList(filtered)
                    btnBack.visibility = View.VISIBLE
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        btnBack.setOnClickListener { spinnerFilter.setSelection(0) }

        // Add Subject Navigation
        btnAddSubject.setOnClickListener {
            editingIndex = -1
            tvFormTitle.text = "Add Subject"
            tvTopTitle.text = "Add Subject"
            dashboardContent.visibility = View.GONE
            btnAddSubject.visibility = View.GONE
            addSubjectForm.visibility = View.VISIBLE
            btnMenu.visibility = View.GONE
            btnAddBack.visibility = View.VISIBLE
            etSubjectName.text.clear()
            etSubjectCode.text.clear()
            selectedPdfName = null
            selectedPdfUri = null
            findViewById<TextView>(R.id.tv_upload_status).text = getString(R.string.click_to_upload)
            findViewById<ImageView>(R.id.iv_upload_icon).setImageResource(R.drawable.ic_upload)
        }

        layoutUpload.setOnClickListener {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "application/pdf"
                addCategory(Intent.CATEGORY_OPENABLE)
            }
            pickPdfLauncher.launch(intent)
        }

        btnAddBack.setOnClickListener { goBackToDashboard() }
        findViewById<Button>(R.id.btn_cancel).setOnClickListener { goBackToDashboard() }
        
        findViewById<Button>(R.id.btn_save).setOnClickListener {
            val name = etSubjectName.text.toString().trim()
            val code = etSubjectCode.text.toString().trim()

            if (name.isEmpty() || code.isEmpty() || selectedPdfName == null) {
                Toast.makeText(this, "All fields are mandatory", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Prepare Request Body
            val namePart = name.toRequestBody("text/plain".toMediaTypeOrNull())
            val codePart = code.toRequestBody("text/plain".toMediaTypeOrNull())
            
            val file = getFileFromUri(selectedPdfUri!!)
            if (file != null) {
                val reqFile = file.asRequestBody("application/pdf".toMediaTypeOrNull())
                val body = MultipartBody.Part.createFormData("syllabus", file.name, reqFile)

                RetrofitClient.apiService.addSubject(namePart, codePart, body).enqueue(object : Callback<Subject> {
                    override fun onResponse(call: Call<Subject>, response: Response<Subject>) {
                        if (response.isSuccessful) {
                            Toast.makeText(this@DashboardActivity, "Subject Added!", Toast.LENGTH_SHORT).show()
                            fetchSubjects()
                            goBackToDashboard()
                        } else {
                            Toast.makeText(this@DashboardActivity, "Failed: ${response.message()}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    override fun onFailure(call: Call<Subject>, t: Throwable) {
                        Toast.makeText(this@DashboardActivity, "Error: ${t.message}", Toast.LENGTH_SHORT).show()
                    }
                })
            } else {
                 Toast.makeText(this, "File error", Toast.LENGTH_SHORT).show()
            }
        }
        fetchSubjects()
    }

    private fun navigateToAssignment() {
        val intent = Intent(this, StudentAssignmentActivity::class.java)
        intent.putStringArrayListExtra("subjects", ArrayList(allSubjects.map { it.name }))
        startActivity(intent)
    }

    private fun navigateToVivaConfig() {
        val intent = Intent(this, VivaConfigurationActivity::class.java)
        intent.putStringArrayListExtra("subjects", ArrayList(allSubjects.map { it.name }))
        startActivity(intent)
    }

    private fun navigateToReports() {
        val intent = Intent(this, ReportsActivity::class.java)
        intent.putStringArrayListExtra("subjects", ArrayList(allSubjects.map { it.name }))
        startActivity(intent)
    }

    private fun navigateToProfile() {
        startActivity(Intent(this, AdminProfileActivity::class.java))
    }

    private fun goBackToDashboard() {
        findViewById<View>(R.id.dashboard_content).visibility = View.VISIBLE
        findViewById<View>(R.id.btn_add_subject).visibility = View.VISIBLE
        findViewById<View>(R.id.add_subject_form).visibility = View.GONE
        findViewById<View>(R.id.btn_menu).visibility = View.VISIBLE
        findViewById<View>(R.id.btn_add_back).visibility = View.GONE
        findViewById<TextView>(R.id.tv_top_title).text = getString(R.string.admin_dashboard)
    }

    private fun getFileName(uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) result = cursor.getString(index)
                }
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) result = result?.substring(cut + 1)
        }
        return result
    }

    private fun getFileFromUri(uri: Uri): File? {
        val contentResolver = applicationContext.contentResolver
        val tempFile = File(applicationContext.cacheDir, getFileName(uri) ?: "temp.pdf")
        try {
            contentResolver.openInputStream(uri)?.use { inputStream ->
                tempFile.outputStream().use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            return tempFile
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    private fun fetchSubjects() {
        RetrofitClient.apiService.getSubjects().enqueue(object : Callback<List<Subject>> {
            override fun onResponse(call: Call<List<Subject>>, response: Response<List<Subject>>) {
                if (response.isSuccessful) {
                    allSubjects.clear()
                    response.body()?.let { allSubjects.addAll(it) }
                    updateList(allSubjects)
                }
            }
            override fun onFailure(call: Call<List<Subject>>, t: Throwable) {
                Toast.makeText(this@DashboardActivity, "Failed to load subjects", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun updateList(subjects: List<Subject>) {
        val container = findViewById<LinearLayout>(R.id.subjects_container)
        container.removeAllViews()
        subjects.reversed().forEach { subject ->
            val actualIndex = allSubjects.indexOf(subject)
            val row = LayoutInflater.from(this).inflate(R.layout.item_subject_row, container, false)
            row.findViewById<TextView>(R.id.tv_row_name).text = subject.name
            row.findViewById<TextView>(R.id.tv_row_code).text = subject.code
            row.findViewById<TextView>(R.id.tv_row_pdf).text = subject.syllabusFile
            
            // View PDF Action
            row.findViewById<ImageView>(R.id.iv_view_row).setOnClickListener {
                if (!subject.syllabusFile.isNullOrEmpty()) {
                    val pdfUrl = "${RetrofitClient.BASE_URL}uploads/syllabus_pdfs/${subject.syllabusFile}"
                    val intent = Intent(Intent.ACTION_VIEW)
                    intent.data = Uri.parse(pdfUrl)
                    try {
                        startActivity(intent)
                    } catch (e: Exception) {
                        Toast.makeText(this, "No Browser/PDF Viewer found", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            row.findViewById<ImageView>(R.id.iv_edit_row).visibility = View.GONE 

            row.findViewById<ImageView>(R.id.iv_delete_row).setOnClickListener {
                val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_delete_confirmation, null)
                val dialog = AlertDialog.Builder(this, android.R.style.Theme_Translucent_NoTitleBar).setView(dialogView).create()
                dialogView.findViewById<TextView>(R.id.tv_delete_message).text = "Are you sure you want to delete \"${subject.name}\"? This action cannot be undone."
                dialogView.findViewById<Button>(R.id.btn_cancel_delete).setOnClickListener { dialog.dismiss() }
                dialogView.findViewById<Button>(R.id.btn_confirm_delete).setOnClickListener {
                    RetrofitClient.apiService.deleteSubject(subject.id.toInt()).enqueue(object : Callback<Void> {
                         override fun onResponse(call: Call<Void>, response: Response<Void>) {
                             if (response.isSuccessful) {
                                 Toast.makeText(this@DashboardActivity, "Deleted", Toast.LENGTH_SHORT).show()
                                 fetchSubjects()
                                 dialog.dismiss()
                             }
                         }
                         override fun onFailure(call: Call<Void>, t: Throwable) {
                              Toast.makeText(this@DashboardActivity, "Error deleting", Toast.LENGTH_SHORT).show()
                         }
                    })
                }
                dialog.show()
            }
            container.addView(row)
        }
    }
}