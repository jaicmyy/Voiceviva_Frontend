package com.simats.voice_viva

import android.app.Activity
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
import org.json.JSONObject

class DashboardActivity : AppCompatActivity() {

    private val allSubjects = mutableListOf<Subject>()
    private var selectedPdfUri: Uri? = null
    private var editingSubjectId: String? = null

    private val pickPdfLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data: Intent? = result.data
            selectedPdfUri = data?.data
            selectedPdfUri?.let {
                val fullName = getFileName(it) ?: "Syllabus"
                val nameWithoutExt = fullName.substringBeforeLast('.')
                findViewById<TextView>(R.id.tv_upload_status).text = fullName
                findViewById<ImageView>(R.id.iv_upload_icon).setImageResource(R.drawable.ic_check)
                
                val etName = findViewById<EditText>(R.id.et_subject_name)
                if (etName.text.toString().trim().isEmpty()) {
                    etName.setText(nameWithoutExt)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_dashboard)
        } catch (e: Exception) {
            e.printStackTrace()
             Toast.makeText(this, "Layout Error: ${e.message}", Toast.LENGTH_LONG).show()
             return
        }

        val drawerLayout = findViewById<DrawerLayout>(R.id.drawer_layout)
        val dashboardContent = findViewById<View>(R.id.dashboard_content)
        val addSubjectForm = findViewById<View>(R.id.add_subject_form)
        val btnAddSubject = findViewById<MaterialButton>(R.id.btn_add_subject)
        val btnAddBack = findViewById<ImageView>(R.id.btn_add_back)
        val btnMenu = findViewById<ImageView>(R.id.btn_menu)
        val tvTopTitle = findViewById<TextView>(R.id.tv_top_title)

        val etSubjectName = findViewById<EditText>(R.id.et_subject_name)
        val etSubjectCode = findViewById<EditText>(R.id.et_subject_code)
        val layoutUpload = findViewById<LinearLayout>(R.id.layout_upload_pdf)

        // Sidebar / Drawer Controls
        btnMenu.setOnClickListener { drawerLayout.openDrawer(GravityCompat.START) }
        findViewById<ImageView>(R.id.btn_nav_back).setOnClickListener { drawerLayout.closeDrawer(GravityCompat.START) }

        // --- Sidebar Menu Navigation ---
        findViewById<LinearLayout>(R.id.nav_subjects).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            goBackToDashboard()
        }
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
            startActivity(Intent(this, AdminProfileActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_logout).setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
        }

        // --- Bottom Navigation ---
        findViewById<LinearLayout>(R.id.bottom_nav_subjects).setOnClickListener { goBackToDashboard() }
        findViewById<LinearLayout>(R.id.bottom_nav_assignment).setOnClickListener { navigateToAssignment() }
        findViewById<LinearLayout>(R.id.bottom_nav_config).setOnClickListener { navigateToVivaConfig() }
        findViewById<LinearLayout>(R.id.bottom_nav_reports).setOnClickListener { navigateToReports() }

        // --- Form Controls ---
        btnAddSubject.setOnClickListener {
            editingSubjectId = null
            selectedPdfUri = null
            etSubjectName.setText("")
            etSubjectCode.setText("")
            findViewById<TextView>(R.id.tv_upload_status).text = "Click to upload syllabus"
            findViewById<ImageView>(R.id.iv_upload_icon).setImageResource(R.drawable.ic_upload)
            
            tvTopTitle.text = "Add Subject"
            dashboardContent.visibility = View.GONE
            btnAddSubject.visibility = View.GONE
            addSubjectForm.visibility = View.VISIBLE
            btnMenu.visibility = View.GONE
            btnAddBack.visibility = View.VISIBLE
        }

        layoutUpload.setOnClickListener {
            pickPdfLauncher.launch(Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "application/pdf"
                addCategory(Intent.CATEGORY_OPENABLE)
            })
        }

        btnAddBack.setOnClickListener { goBackToDashboard() }
        findViewById<Button>(R.id.btn_cancel).setOnClickListener { goBackToDashboard() }
        
        findViewById<Button>(R.id.btn_save).setOnClickListener {
            val name = etSubjectName.text.toString().trim()
            val code = etSubjectCode.text.toString().trim()
            if (name.isEmpty() || code.isEmpty() || selectedPdfUri == null) {
                Toast.makeText(this, "Fields mandatory", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            saveSubject(name, code)
        }
        val etSearchFilter = findViewById<EditText>(R.id.et_search_filter)
        etSearchFilter.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s.toString().trim().lowercase()
                val filteredList = if (query.isEmpty()) allSubjects else allSubjects.filter { 
                    it.name.lowercase().contains(query) || 
                    it.code.lowercase().contains(query) ||
                    (it.syllabusFile?.lowercase()?.contains(query) == true)
                }
                updateList(filteredList)
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        // Handle Back Press
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val addSubjectForm = findViewById<View>(R.id.add_subject_form)
                if (addSubjectForm.visibility == View.VISIBLE) {
                    goBackToDashboard()
                } else {
                    android.app.AlertDialog.Builder(this@DashboardActivity)
                        .setTitle("Exit")
                        .setMessage("Are you sure you want to leave?")
                        .setPositiveButton("Yes") { _, _ ->
                            finish() // Finishes this activity, returning to the previous one (Get Started)
                        }
                        .setNegativeButton("No", null)
                        .show()
                }
            }
        })

        fetchSubjects()
    }

    private fun saveSubject(name: String, code: String) {
        val namePart = name.toRequestBody("text/plain".toMediaTypeOrNull())
        val codePart = code.toRequestBody("text/plain".toMediaTypeOrNull())
        
        val filePart = selectedPdfUri?.let { uri ->
            getFileFromUri(uri)?.let { file ->
                MultipartBody.Part.createFormData("syllabus", file.name, file.asRequestBody("application/pdf".toMediaTypeOrNull()))
            }
        }

        val call = if (editingSubjectId != null) {
            RetrofitClient.getService(this).editSubject(editingSubjectId!!, namePart, codePart, filePart)
        } else {
            if (filePart == null) {
                Toast.makeText(this, "Select PDF", Toast.LENGTH_SHORT).show()
                return
            }
            RetrofitClient.getService(this).addSubject(namePart, codePart, filePart)
        }

        // Optimistic UI: Hide dialog and show Toast immediately
        Toast.makeText(this, "Submission received! Processing PDF in background...", Toast.LENGTH_LONG).show()
        goBackToDashboard()

        call.enqueue(object : Callback<Subject> {
            override fun onResponse(call: Call<Subject>, response: Response<Subject>) {
                if (response.isSuccessful) {
                    Toast.makeText(this@DashboardActivity, "Successfully processed: $name", Toast.LENGTH_SHORT).show()
                    fetchSubjects() // Refresh the list once processing is actually done
                } else {
                    val errorMsg = try {
                        val json = JSONObject(response.errorBody()?.string() ?: "{}")
                        json.optString("error", "Failed to process $name")
                    } catch (e: Exception) { "Failed to process $name" }
                    Toast.makeText(this@DashboardActivity, errorMsg, Toast.LENGTH_LONG).show()
                }
            }
            override fun onFailure(call: Call<Subject>, t: Throwable) {
                Toast.makeText(this@DashboardActivity, "Failed to process $name: ${t.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun navigateToAssignment() {
        val intent = Intent(this, StudentAssignmentActivity::class.java)
        intent.putStringArrayListExtra("subjects", ArrayList(allSubjects.map { it.name }))
        val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
        startActivity(intent, options.toBundle())
    }

    private fun navigateToVivaConfig() {
        val intent = Intent(this, VivaConfigurationActivity::class.java)
        intent.putStringArrayListExtra("subjects", ArrayList(allSubjects.map { it.name }))
        val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
        startActivity(intent, options.toBundle())
    }

    private fun navigateToReports() {
        val intent = Intent(this, ReportsActivity::class.java)
        intent.putStringArrayListExtra("subjects", ArrayList(allSubjects.map { it.name }))
        val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
        startActivity(intent, options.toBundle())
    }

    private fun goBackToDashboard() {
        editingSubjectId = null
        selectedPdfUri = null
        findViewById<EditText>(R.id.et_subject_name).setText("")
        findViewById<EditText>(R.id.et_subject_code).setText("")
        findViewById<TextView>(R.id.tv_upload_status).text = "Click to upload syllabus"
        findViewById<ImageView>(R.id.iv_upload_icon).setImageResource(R.drawable.ic_upload)
        
        findViewById<View>(R.id.dashboard_content).visibility = View.VISIBLE
        findViewById<View>(R.id.btn_add_subject).visibility = View.VISIBLE
        findViewById<View>(R.id.add_subject_form).visibility = View.GONE
        findViewById<View>(R.id.btn_menu).visibility = View.VISIBLE
        findViewById<View>(R.id.btn_add_back).visibility = View.GONE
        findViewById<TextView>(R.id.tv_top_title).text = "Admin Dashboard"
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
        return result ?: uri.path?.substringAfterLast('/')
    }

    private fun getFileFromUri(uri: Uri): File? {
        return try {
            val file = File(cacheDir, getFileName(uri) ?: "temp.pdf")
            contentResolver.openInputStream(uri)?.use { it.copyTo(file.outputStream()) }
            file
        } catch (e: Exception) { null }
    }

    private fun fetchSubjects() {
        RetrofitClient.getService(this).getSubjects().enqueue(object : Callback<List<Subject>> {
            override fun onResponse(call: Call<List<Subject>>, response: Response<List<Subject>>) {
                if (response.isSuccessful) {
                    allSubjects.clear()
                    response.body()?.let { allSubjects.addAll(it) }
                    updateList(allSubjects)
                }
            }
            override fun onFailure(call: Call<List<Subject>>, t: Throwable) {}
        })
    }

    private fun updateList(subjects: List<Subject>) {
        val container = findViewById<LinearLayout>(R.id.subjects_container)
        container.removeAllViews()
        subjects.reversed().forEach { subject ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_subject_row, container, false)
            row.findViewById<TextView>(R.id.tv_row_name).text = subject.name
            row.findViewById<TextView>(R.id.tv_row_code).text = subject.code
            row.findViewById<TextView>(R.id.tv_row_pdf).text = subject.syllabusFile
            
            row.findViewById<ImageView>(R.id.iv_edit_row).setOnClickListener {
                editingSubjectId = subject.id
                findViewById<TextView>(R.id.tv_top_title).text = "Edit Subject"
                findViewById<EditText>(R.id.et_subject_name).setText(subject.name)
                findViewById<EditText>(R.id.et_subject_code).setText(subject.code)
                findViewById<TextView>(R.id.tv_upload_status).text = subject.syllabusFile ?: "Click to upload syllabus"
                
                findViewById<View>(R.id.dashboard_content).visibility = View.GONE
                findViewById<View>(R.id.btn_add_subject).visibility = View.GONE
                findViewById<View>(R.id.add_subject_form).visibility = View.VISIBLE
                findViewById<View>(R.id.btn_menu).visibility = View.GONE
                findViewById<View>(R.id.btn_add_back).visibility = View.VISIBLE
            }

            row.findViewById<ImageView>(R.id.iv_view_row).setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("${RetrofitClient.BASE_URL}uploads/syllabus_pdfs/${subject.syllabusFile}")))
            }
            row.findViewById<ImageView>(R.id.iv_delete_row).setOnClickListener {
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Delete Subject")
                    .setMessage("Are you sure you want to delete this subject?")
                    .setPositiveButton("Delete") { _, _ ->
                        RetrofitClient.getService(this).deleteSubject(subject.id).enqueue(object : Callback<Void> {
                            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                                if (response.isSuccessful) {
                                    Toast.makeText(this@DashboardActivity, "Subject deleted", Toast.LENGTH_SHORT).show()
                                    fetchSubjects()
                                }
                            }
                            override fun onFailure(call: Call<Void>, t: Throwable) {
                                Toast.makeText(this@DashboardActivity, "Delete failed: ${t.message}", Toast.LENGTH_SHORT).show()
                            }
                        })
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
            container.addView(row)
        }
    }
}
